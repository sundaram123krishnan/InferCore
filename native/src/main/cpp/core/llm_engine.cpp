#include "llm_engine.h"
#include "prompt_templates.h"
#include <algorithm>
#include <array>
#include <cstdio>
#include <filesystem>
#include "ggml.h"

namespace {
    constexpr int kOverflowHeadroom = 8;
    constexpr std::array<const char *, 4> kFunctionGemmaStopTokens = {
            "<end_of_turn>",
            "<end_function_call>",
            "<start_function_response>",
            "<end_function_response>",
    };

    bool kv_seq_rm(struct llama_context *ctx, llama_seq_id seq_id, llama_pos p0, llama_pos p1) {
        if (!ctx) {
            return false;
        }

        llama_memory_t mem = llama_get_memory(ctx);
        if (!mem) {
            return false;
        }

        return llama_memory_seq_rm(mem, seq_id, p0, p1);
    }
}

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
    cparams.n_threads = std::max(1, cc.n_threads);
    cparams.n_threads_batch = std::max(1, cc.n_threads);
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
    if (!batch_.token) {
        UnloadModel();
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }

    inference_mode_ = cc.inference_mode;
    max_gen_tokens_ = cc.max_gen_tokens;
    chat_system_prompt_ = cc.system_prompt.empty()
                          ? prompt_templates::DefaultSystemPrompt()
                          : cc.system_prompt;
    tool_system_prompt_ = cc.system_prompt.empty()
                          ? prompt_templates::FunctionGemmaDeveloperPrompt()
                          : cc.system_prompt;
    system_prompt_ = inference_mode_ == InferenceMode::TOOL_CALLING
                     ? tool_system_prompt_
                     : chat_system_prompt_;

    const std::string chat_template_override =
            inference_mode_ == InferenceMode::TOOL_CALLING
            ? prompt_templates::FunctionGemmaToolCallingTemplate()
            : "";
    chat_templates_ = common_chat_templates_init(model_, chat_template_override);
    if (!chat_templates_) {
        UnloadModel();
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }

    common_params_sampling sparams;
    const bool is_tool_calling = inference_mode_ == InferenceMode::TOOL_CALLING;
    // Google recommends some specific settings for functionGemma for better accuracy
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
    if (!sampler_) {
        UnloadModel();
        return BackendStatus::ERROR_SAMPLER_NOT_INITIALIZED;
    }

    RefreshCustomStopIds();

    ResetChat();

    if (!PrefillSystemPrompt()) {
        UnloadModel();
        return BackendStatus::ERROR_SYSTEM_PREFILL_FAILED;
    }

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
    custom_stop_ids_.clear();
    system_prompt_.clear();
    chat_system_prompt_.clear();
    tool_system_prompt_.clear();
    utf8_cache_.clear();
    inference_mode_ = InferenceMode::CHAT;
    n_past_ = 0;
    system_prompt_tokens_ = 0;
    system_prefilled_ = false;
    max_gen_tokens_ = 0;
    utf8_expected_continuations_ = 0;

    llama_backend_free();
}

void LlmEngine::ResetChat() {
    chat_msgs_.clear();
    prompt_tokens_.clear();
    ResetUtf8Accumulator();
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

    if (!kv_seq_rm(ctx_, 0, system_prompt_tokens_, -1)) {
        ResetChat();
        return;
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
    ResetUtf8Accumulator();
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
    const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
    if (n_ctx <= 0) return false;
    const int limit = n_ctx - kOverflowHeadroom;
    if (limit <= 0) return false;

    if (incoming_tokens >= limit) {
        return false;
    }

    if (n_past_ + incoming_tokens < limit) {
        return true;
    }

    if (!system_prefilled_ || system_prompt_tokens_ <= 0) {
        return false;
    }

    if (inference_mode_ == InferenceMode::TOOL_CALLING) {
        RewindToSystemPrompt();
        if (!system_prefilled_) {
            return false;
        }
        return n_past_ + incoming_tokens < limit;
    }

    if (chat_msgs_.size() <= 1) {
        RewindToSystemPrompt();
        if (!system_prefilled_) {
            return false;
        }
        return n_past_ + incoming_tokens < limit;
    }

    std::vector<common_chat_msg> history(chat_msgs_.begin() + 1, chat_msgs_.end());
    size_t drop_count = 0;

    while (drop_count <= history.size()) {
        RewindToSystemPrompt();
        if (!system_prefilled_) {
            return false;
        }

        bool overflow = false;
        const bool use_chat_template = chat_templates_ != nullptr;
        for (size_t i = drop_count; i < history.size(); ++i) {
            const common_chat_msg &msg = history[i];
            const std::string formatted = FormatMessageChunk(msg.role, msg.content, false);
            const std::vector<llama_token> msg_tokens = Tokenize(formatted, use_chat_template,
                                                                 use_chat_template);
            if (msg_tokens.empty()) {
                chat_msgs_.push_back(msg);
                continue;
            }

            if (n_past_ + static_cast<int>(msg_tokens.size()) + incoming_tokens >= limit) {
                overflow = true;
                break;
            }

            if (!DecodeTokensInBatches(msg_tokens, n_past_, false)) {
                return false;
            }

            chat_msgs_.push_back(msg);
        }

        if (!overflow && n_past_ + incoming_tokens < limit) {
            return true;
        }

        ++drop_count;
    }

    RewindToSystemPrompt();
    return n_past_ + incoming_tokens < limit;
}

bool LlmEngine::DecodeTokensInBatches(const std::vector<llama_token> &tokens, llama_pos start_pos,
                                      bool compute_last_logit) {
    if (!ctx_ || tokens.size() == 0) return true;

    for (int i = 0; i < (int)tokens.size(); i += batch_capacity_) {
        const int n_eval = std::min(batch_capacity_, (int)tokens.size() - i);

        batch_.n_tokens = n_eval;

        for (int j = 0; j < n_eval; j++) {
            const int idx = i + j;

            batch_.token[j]    = tokens[idx];
            batch_.pos[j]      = start_pos + idx;
            batch_.n_seq_id[j] = 1;
            batch_.seq_id[j][0]= 0;
            batch_.logits[j] = compute_last_logit && (idx == (int)tokens.size() - 1);
        }

        if (llama_decode(ctx_, batch_) != 0) {
            return false;
        }
    }

    prompt_tokens_.insert(prompt_tokens_.end(), tokens.begin(), tokens.end());
    n_past_ = start_pos + (int)tokens.size();
    return true;
}

void LlmEngine::RefreshCustomStopIds() {
    custom_stop_ids_.clear();
    if (!ctx_ || inference_mode_ != InferenceMode::TOOL_CALLING) {
        return;
    }

    custom_stop_ids_.reserve(kFunctionGemmaStopTokens.size());
    auto add_unique = [this](llama_token token) {
        if (token == LLAMA_TOKEN_NULL) {
            return;
        }

        if (!IsCustomStopToken(token)) {
            custom_stop_ids_.push_back(token);
        }
    };

    for (const char *stop_text: kFunctionGemmaStopTokens) {
        const std::vector<llama_token> tokens = Tokenize(stop_text, false, true);
        if (tokens.size() == 1) {
            add_unique(tokens[0]);
        }
    }
}

bool LlmEngine::IsCustomStopToken(const llama_token token) const {
    for (const llama_token stop_id: custom_stop_ids_) {
        if (stop_id == token) {
            return true;
        }
    }
    return false;
}

bool LlmEngine::IsStopToken(const struct llama_vocab *vocab, const llama_token token) const {
    return (vocab && llama_vocab_is_eog(vocab, token)) || IsCustomStopToken(token);
}

void LlmEngine::ResetUtf8Accumulator() {
    if (utf8_cache_.capacity() < 32) {
        utf8_cache_.reserve(32);
    }
    utf8_cache_.clear();
    utf8_expected_continuations_ = 0;
}

bool LlmEngine::ConsumeUtf8Bytes(const char *bytes, const size_t len) {
    if (!bytes || len == 0) {
        return true;
    }

    const auto *data = reinterpret_cast<const unsigned char *>(bytes);
    for (size_t i = 0; i < len; ++i) {
        const unsigned char b = data[i];
        if (utf8_expected_continuations_ > 0) {
            if ((b & 0xC0) != 0x80) {
                return false;
            }
            utf8_expected_continuations_--;
            continue;
        }

        if ((b & 0x80) == 0x00) {
            continue;
        }
        if ((b & 0xE0) == 0xC0) {
            utf8_expected_continuations_ = 1;
            continue;
        }
        if ((b & 0xF0) == 0xE0) {
            utf8_expected_continuations_ = 2;
            continue;
        }
        if ((b & 0xF8) == 0xF0) {
            utf8_expected_continuations_ = 3;
            continue;
        }

        return false;
    }

    return true;
}

void LlmEngine::AppendPieceAndEmitIfValid(const std::string &piece, std::string &response_text,
                                          const std::function<void(
                                                  const std::string &)> &callback) {
    if (piece.empty()) {
        return;
    }

    utf8_cache_.append(piece);
    if (!ConsumeUtf8Bytes(piece.data(), piece.size())) {
        ResetUtf8Accumulator();
        return;
    }

    if (utf8_expected_continuations_ == 0 && !utf8_cache_.empty()) {
        callback(utf8_cache_);
        response_text.append(utf8_cache_);
        utf8_cache_.clear();
    }
}

void LlmEngine::FlushUtf8Accumulator(std::string &response_text,
                                     const std::function<void(const std::string &)> &callback) {
    if (!utf8_cache_.empty() && utf8_expected_continuations_ == 0) {
        callback(utf8_cache_);
        response_text.append(utf8_cache_);
    }
    ResetUtf8Accumulator();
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
    ResetUtf8Accumulator();
    int generated_tokens = 0;
    const int64_t t_start_us = ggml_time_us();
    const struct llama_vocab *vocab = llama_model_get_vocab(model_);
    const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
    const int context_budget = std::max(0, n_ctx - kOverflowHeadroom - n_past_);
    const int generation_budget = max_gen_tokens_ > 0 ? std::min(max_gen_tokens_, context_budget)
                                                      : context_budget;
    if (generation_budget <= 0) {
        return BackendStatus::ERROR_CONTEXT_OVERFLOW;
    }
    response_text.reserve(static_cast<size_t>(std::max(64, generation_budget * 4)));
    prompt_tokens_.reserve(prompt_tokens_.size() + static_cast<size_t>(generation_budget));

    for (int i = 0; i < generation_budget; i++) {
        if (cancel_requested_.load()) {
            return BackendStatus::ERROR_CANCELLED;
        }

        const llama_token token = common_sampler_sample(sampler_.get(), ctx_, -1);
        common_sampler_accept(sampler_.get(), token, true);

        if (IsStopToken(vocab, token)) {
            if (inference_mode_ == InferenceMode::TOOL_CALLING) {
                const std::string stop_piece = common_token_to_piece(ctx_, token, true);
                AppendPieceAndEmitIfValid(stop_piece, response_text, callback);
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
        AppendPieceAndEmitIfValid(piece, response_text, callback);
    }

    FlushUtf8Accumulator(response_text, callback);

    chat_msgs_.push_back({"assistant", std::move(response_text)});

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
