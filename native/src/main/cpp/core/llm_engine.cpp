#include "llm_engine.h"
#include "prompt_templates.h"
#include <algorithm>
#include <cstring>
#include <filesystem>
#include "ggml.h"

namespace {
    constexpr int kOverflowHeadroom = 8;
} // namespace

LlmEngine::LlmEngine() = default;

LlmEngine::~LlmEngine() { UnloadModel(); }

BackendStatus LlmEngine::LoadModel(const LlmModelConfig &mc, const LlmCtxConfig &cc) {
    UnloadModel();
    if (!std::filesystem::exists(mc.model_path)) return BackendStatus::ERROR_FILE_NOT_FOUND;

    try {
        ggml_backend_load_all();
    } catch (...) {}

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = mc.use_gpu ? 999 : 0;
    mparams.use_mmap = mc.use_mmap;
    mparams.use_mlock = mc.use_mlock;

    model_ = llama_model_load_from_file(mc.model_path.c_str(), mparams);
    if (!model_) {
        UnloadModel();
        return BackendStatus::ERROR_MODEL_LOAD_FAILED;
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = cc.n_ctx;
    cparams.n_batch = cc.batch_size;
    cparams.flash_attn_type = cc.flash_type;
    cparams.op_offload = true;
    cparams.offload_kqv = true;

    ctx_ = llama_init_from_model(model_, cparams);
    if (!ctx_) {
        UnloadModel();
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }

    batch_capacity_ = std::max(1, cc.batch_size);
    batch_ = llama_batch_init(batch_capacity_, 0, 1);
    const std::string chat_template_override =
            cc.inference_mode == InferenceMode::TOOL_CALLING
            ? prompt_templates::FunctionGemmaToolCallingTemplate()
            : "";
    chat_templates_ = common_chat_templates_init(model_, chat_template_override);

    common_params_sampling sparams;
    const bool is_tool_calling = cc.inference_mode == InferenceMode::TOOL_CALLING;
    sparams.temp = is_tool_calling ? 0.0f : cc.temperature;
    sparams.top_k = is_tool_calling ? 1 : cc.top_k;
    sparams.top_p = is_tool_calling ? 1.0f : cc.top_p;
    sparams.min_p = is_tool_calling ? 0.0f : cc.min_p;
    sparams.seed = cc.seed;
    sparams.penalty_last_n = 0;
    sparams.penalty_repeat = 1.0f;
    sparams.no_perf = true;
    sparams.samplers = {
            COMMON_SAMPLER_TYPE_TOP_K,
            COMMON_SAMPLER_TYPE_TOP_P,
            COMMON_SAMPLER_TYPE_MIN_P,
            COMMON_SAMPLER_TYPE_TEMPERATURE,
    };

    sampler_.reset(common_sampler_init(model_, sparams));
    inference_mode_ = cc.inference_mode;

    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        const struct llama_vocab *vocab = llama_model_get_vocab(model_);
        const llama_token eot = llama_vocab_eot(vocab);
        if (eot != LLAMA_TOKEN_NULL) {
            llama_vocab_add_eog_token(vocab, eot);
        }
        // Register FunctionGemma terminators as EOG so generation stops cleanly at tool boundaries.
        llama_vocab_add_eog_token_by_text(vocab, "<end_of_turn>");
        llama_vocab_add_eog_token_by_text(vocab, "<end_function_call>");
        llama_vocab_add_eog_token_by_text(vocab, "<start_function_response>");
        llama_vocab_add_eog_token_by_text(vocab, "<end_function_response>");
    }

    if (!cc.system_prompt.empty()) {
        system_prompt_ = cc.system_prompt;
    } else if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        system_prompt_ = prompt_templates::FunctionGemmaDeveloperPrompt();
    } else {
        system_prompt_ = prompt_templates::DefaultSystemPrompt();
    }
    max_gen_tokens_ = cc.max_gen_tokens;

    ResetChat();
    return BackendStatus::OK;
}

void LlmEngine::UnloadModel() {
    sampler_.reset();
    chat_templates_.reset();

    if (ctx_) {
        llama_free(ctx_);
        ctx_ = nullptr;
    }
    if (model_) {
        llama_model_free(model_);
        model_ = nullptr;
    }
    if (batch_.token) {
        llama_batch_free(batch_);
        batch_.token = nullptr;
    }

    chat_msgs_.clear();
    prompt_tokens_.clear();
    utf8_cache_.clear();
    inference_mode_ = InferenceMode::CHAT;
    n_past_ = 0;
    system_prompt_tokens_ = 0;
    system_prefilled_ = false;

    llama_backend_free();
}

void LlmEngine::ResetChat() {
    chat_msgs_.clear();
    prompt_tokens_.clear();
    utf8_cache_.clear();
    n_past_ = 0;
    system_prompt_tokens_ = 0;
    system_prefilled_ = false;
    cancel_requested_.store(false);

    if (sampler_) {
        common_sampler_reset(sampler_.get());
    }

    if (ctx_) {
        llama_memory_t mem = llama_get_memory(ctx_);
        if (mem) llama_memory_clear(mem, false);
    }
}

// this whole setup is to avoid memory for tool calling and clear the kv cache while preserving the system prompt
void LlmEngine::RewindToSystemPrompt() {
    if (!ctx_ || !system_prefilled_ || system_prompt_tokens_ <= 0) {
        ResetChat();
        return;
    }

    llama_memory_t mem = llama_get_memory(ctx_);
    if (mem) {
        llama_memory_seq_rm(mem, 0, system_prompt_tokens_, -1);
    }

    n_past_ = system_prompt_tokens_;

    if (!chat_msgs_.empty()) {
        common_chat_msg system_msg = chat_msgs_.front();
        chat_msgs_.clear();
        chat_msgs_.push_back(system_msg);
    }

    if (prompt_tokens_.size() > static_cast<size_t>(system_prompt_tokens_)) {
        prompt_tokens_.resize(system_prompt_tokens_);
    }

    utf8_cache_.clear();
    cancel_requested_.store(false);

    if (sampler_) {
        common_sampler_reset(sampler_.get());
    }
}

std::vector<llama_token>
LlmEngine::Tokenize(const std::string &text, bool add_special, bool parse_special) const {
    if (!ctx_ || text.empty()) return {};
    return common_tokenize(ctx_, text, add_special, parse_special);
}

std::string LlmEngine::FormatMessageChunk(const std::string &role, const std::string &content,
                                          bool add_assistant) const {
    if (chat_templates_ == nullptr) {
        return role + ": " + content + (add_assistant ? "\nassistant: " : "\n");
    }

    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        common_chat_templates_inputs inputs;
        inputs.use_jinja = true;
        inputs.messages = {{"user", content}};
        inputs.add_generation_prompt = true;
        return common_chat_templates_apply(chat_templates_.get(), inputs).prompt;
    }

    common_chat_msg msg;
    msg.role = role;
    msg.content = content;

    common_chat_templates_inputs inputs;
    inputs.use_jinja = true;
    inputs.messages = chat_msgs_;

    std::string formatted_past;
    if (!chat_msgs_.empty()) {
        inputs.add_generation_prompt = false;
        formatted_past = common_chat_templates_apply(chat_templates_.get(), inputs).prompt;
    }

    std::string out;
    if (add_assistant && !formatted_past.empty() && formatted_past.back() == '\n') {
        out.push_back('\n');
    }

    inputs.messages.push_back(msg);
    inputs.add_generation_prompt = add_assistant;
    const std::string formatted_new = common_chat_templates_apply(chat_templates_.get(),
                                                                  inputs).prompt;

    if (formatted_new.size() >= formatted_past.size()) {
        out += formatted_new.substr(formatted_past.size());
    } else {
        out += formatted_new;
    }
    return out;
}

const char *LlmEngine::GetSystemRole() const {
    return inference_mode_ == InferenceMode::TOOL_CALLING ? "developer" : "system";
}

bool LlmEngine::PrefillSystemPrompt() {
    if (system_prefilled_) return true;
    if (system_prompt_.empty()) {
        system_prefilled_ = true;
        system_prompt_tokens_ = n_past_;
        return true;
    }

    std::string formatted;
    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        common_chat_templates_inputs inputs;
        inputs.use_jinja = true;
        inputs.messages = {{GetSystemRole(), system_prompt_}};
        inputs.tools = prompt_templates::ToolCallingTools();
        inputs.add_generation_prompt = false;
        formatted = common_chat_templates_apply(chat_templates_.get(), inputs).prompt;
    } else {
        formatted = FormatMessageChunk(GetSystemRole(), system_prompt_, false);
    }

    if (formatted.empty()) {
        system_prefilled_ = true;
        system_prompt_tokens_ = n_past_;
        return true;
    }

    const bool use_chat_template = chat_templates_ != nullptr;
    const std::vector<llama_token> tokens = Tokenize(formatted, use_chat_template,
                                                     use_chat_template);
    if (!EnsureContextCapacity(static_cast<int>(tokens.size()))) return false;
    if (!DecodeTokensInBatches(tokens, n_past_, false)) return false;

    chat_msgs_.push_back({GetSystemRole(), system_prompt_});

    system_prompt_tokens_ = n_past_;
    system_prefilled_ = true;
    return true;
}

bool LlmEngine::EnsureContextCapacity(int incoming_tokens) {
    if (!ctx_) return false;
    const unsigned int n_ctx = llama_n_ctx(ctx_);
    if (n_ctx <= 0) return false;

    if (n_past_ + incoming_tokens < n_ctx - kOverflowHeadroom) {
        return true;
    }

    llama_memory_t mem = llama_get_memory(ctx_);
    if (!mem) return false;

    while (n_past_ + incoming_tokens >= n_ctx - kOverflowHeadroom) {
        if (system_prompt_tokens_ <= 0 || n_past_ <= system_prompt_tokens_) {
            llama_memory_clear(mem, false);
            chat_msgs_.clear();
            prompt_tokens_.clear();
            n_past_ = 0;
            system_prompt_tokens_ = 0;
            system_prefilled_ = false;
            return true;
        }

        // Keep message history and KV strictly aligned by dropping everything after system prefill.
        llama_memory_seq_rm(mem, 0, system_prompt_tokens_, -1);
        n_past_ = system_prompt_tokens_;

        if (prompt_tokens_.size() > static_cast<size_t>(system_prompt_tokens_)) {
            prompt_tokens_.resize(system_prompt_tokens_);
        }

        if (!chat_msgs_.empty()) {
            common_chat_msg system_msg = chat_msgs_.front();
            chat_msgs_.clear();
            chat_msgs_.push_back(system_msg);
        }

        if (n_past_ + incoming_tokens >= n_ctx - kOverflowHeadroom) {
            llama_memory_clear(mem, false);
            chat_msgs_.clear();
            prompt_tokens_.clear();
            n_past_ = 0;
            system_prompt_tokens_ = 0;
            system_prefilled_ = false;
            return true;
        }
    }

    return true;
}

bool LlmEngine::DecodeTokensInBatches(const std::vector<llama_token> &tokens, llama_pos start_pos,
                                      bool compute_last_logit) {
    if (!ctx_ || tokens.empty()) return true;

    for (int i = 0; i < static_cast<int>(tokens.size()); i += batch_capacity_) {
        const int n_eval = std::min(batch_capacity_, static_cast<int>(tokens.size()) - i);
        common_batch_clear(batch_);

        for (int j = 0; j < n_eval; j++) {
            const bool want_logits =
                    compute_last_logit && (i + j == static_cast<int>(tokens.size()) - 1);
            common_batch_add(batch_, tokens[i + j], start_pos + i + j, {0}, want_logits);
        }

        if (llama_decode(ctx_, batch_) != 0) {
            return false;
        }
    }

    prompt_tokens_.insert(prompt_tokens_.end(), tokens.begin(), tokens.end());
    n_past_ = start_pos + static_cast<int>(tokens.size());
    return true;
}

bool LlmEngine::IsValidUtf8(const char *string) {
    if (!string) return true;

    const auto *bytes = reinterpret_cast<const unsigned char *>(string);
    int num = 0;

    while (*bytes != 0x00) {
        if ((*bytes & 0x80) == 0x00) {
            num = 1;
        } else if ((*bytes & 0xE0) == 0xC0) {
            num = 2;
        } else if ((*bytes & 0xF0) == 0xE0) {
            num = 3;
        } else if ((*bytes & 0xF8) == 0xF0) {
            num = 4;
        } else {
            return false;
        }

        bytes += 1;
        for (int i = 1; i < num; ++i) {
            if ((*bytes & 0xC0) != 0x80) {
                return false;
            }
            bytes += 1;
        }
    }

    return true;
}

BackendStatus
LlmEngine::Chat(const std::string &user_input, std::function<void(const std::string &)> callback) {
    cancel_requested_.store(false);

    if (!ctx_) {
        return BackendStatus::ERROR_NOT_INITIALIZED;
    }

    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        RewindToSystemPrompt();
    }
    if (!PrefillSystemPrompt()) {
        return BackendStatus::ERROR_SYSTEM_PREFILL_FAILED;
    }

    const std::string formatted = FormatMessageChunk("user", user_input, true);
    const bool use_chat_template = chat_templates_ != nullptr;
    const std::vector<llama_token> tokens = Tokenize(formatted, use_chat_template,
                                                     use_chat_template);

    if (tokens.empty()) {
        return BackendStatus::ERROR_PREFILL_FAILED;
    }

    if (!EnsureContextCapacity(static_cast<int>(tokens.size()))) {
        return BackendStatus::ERROR_CONTEXT_OVERFLOW;
    }

    if (!DecodeTokensInBatches(tokens, n_past_, true)) {
        return BackendStatus::ERROR_PREFILL_FAILED;
    }

    chat_msgs_.push_back({"user", user_input});

    if (!sampler_) {
        return BackendStatus::ERROR_SAMPLER_NOT_INITIALIZED;
    }

    std::string response_text;
    int generated_tokens = 0;
    const int64_t t_start_us = ggml_time_us();
    const struct llama_vocab *vocab = llama_model_get_vocab(model_);
    const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
    const int generation_budget =
            std::max(0, std::min(max_gen_tokens_, n_ctx - kOverflowHeadroom - n_past_));
    if (max_gen_tokens_ > 0 && generation_budget <= 0) {
        return BackendStatus::ERROR_CONTEXT_OVERFLOW;
    }

    for (int i = 0; i < generation_budget; i++) {
        if (cancel_requested_.load()) {
            return BackendStatus::ERROR_CANCELLED;
        }

        const llama_token token = common_sampler_sample(sampler_.get(), ctx_, -1);
        common_sampler_accept(sampler_.get(), token, true);

        if (llama_vocab_is_eog(vocab, token)) {
            if (inference_mode_ == InferenceMode::TOOL_CALLING) {
                utf8_cache_ += common_token_to_piece(ctx_, token, true);
                if (IsValidUtf8(utf8_cache_.c_str())) {
                    callback(utf8_cache_);
                    response_text += utf8_cache_;
                    utf8_cache_.clear();
                }
            }
            break;
        }

        common_batch_clear(batch_);
        common_batch_add(batch_, token, n_past_, {0}, true);
        if (llama_decode(ctx_, batch_) != 0) {
            return BackendStatus::ERROR_GENERATION_FAILED;
        }

        prompt_tokens_.push_back(token);
        n_past_++;
        generated_tokens++;

        const std::string piece = common_token_to_piece(ctx_, token, true);
        utf8_cache_ += piece;
        if (IsValidUtf8(utf8_cache_.c_str())) {
            callback(utf8_cache_);
            response_text += utf8_cache_;
            utf8_cache_.clear();
        }
    }

    if (!utf8_cache_.empty() && IsValidUtf8(utf8_cache_.c_str())) {
        callback(utf8_cache_);
        response_text += utf8_cache_;
        utf8_cache_.clear();
    }

    chat_msgs_.push_back({"assistant", response_text});

    const int64_t t_end_us = ggml_time_us();
    const double elapsed_s = static_cast<double>(t_end_us - t_start_us) / 1e6;
    if (generated_tokens > 0 && elapsed_s > 0.0) {
        char perf_buf[128];
        const double tps = static_cast<double>(generated_tokens) / elapsed_s;
        std::snprintf(perf_buf, sizeof(perf_buf), "\n\n[perf] %.2f tok/s (gen %d in %.2fs)\n", tps,
                      generated_tokens, elapsed_s);
        callback(perf_buf);
    }

    return BackendStatus::OK;
}

bool LlmEngine::IsLoaded() const { return ctx_ != nullptr; }

void LlmEngine::RequestCancel() {
    cancel_requested_.store(true);
}
