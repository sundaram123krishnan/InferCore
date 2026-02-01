#include "llm_engine.h"
#include <filesystem>
#include <algorithm>
#include <cstring>
#include "chat.h"
#include "ggml.h"

namespace {
    constexpr int kOverflowHeadroom = 8;
}


LlmEngine::LlmEngine() = default;

LlmEngine::~LlmEngine() { UnloadModel(); }

BackendStatus LlmEngine::LoadModel(const LlmModelConfig &mc, const LlmCtxConfig &cc) {
    UnloadModel();
    if (!std::filesystem::exists(mc.model_path)) return BackendStatus::ERROR_FILE_NOT_FOUND;

    try {
        ggml_backend_load_all();
    } catch (...) {}

    ggml_backend_t nn_b = ggml_backend_init_by_name("NNAPI", nullptr);
    ggml_backend_t vk_b = mc.use_gpu ? ggml_backend_init_by_name("VULKAN", nullptr) : nullptr;

    backends.clear();
    if (nn_b) backends.push_back(nn_b);
    if (vk_b) backends.push_back(vk_b);

    if (!backends.empty()) {
        scheduler = ggml_backend_sched_new(backends.data(), nullptr, (int) backends.size(),
                                           GGML_DEFAULT_GRAPH_SIZE,
                                           true,
                                           true
        );
    }

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = (mc.use_gpu || nn_b) ? 999 : 0;
    mparams.use_mmap = mc.use_mmap;
    mparams.use_mlock = mc.use_mlock;

    model_ = llama_model_load_from_file(mc.model_path.c_str(), mparams);
    if (!model_) return BackendStatus::ERROR_MODEL_LOAD_FAILED;

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = cc.n_ctx;
    cparams.n_batch = cc.batch_size;

    ctx_ = llama_init_from_model(model_, cparams);
    if (!ctx_) return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;

    batch_capacity_ = std::max(1, cc.batch_size);
    batch_ = llama_batch_init(batch_capacity_, 0, 1);
    chat_templates_ = common_chat_templates_init(model_, "");

    common_params_sampling sparams;
    sparams.temp = cc.temperature;
    sparams.top_k = cc.top_k;
    sparams.top_p = cc.top_p;
    sparams.min_p = cc.min_p;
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
    system_prompt_ = cc.system_prompt;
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
    n_past_ = 0;
    system_prompt_tokens_ = 0;
    system_prefilled_ = false;

    if (scheduler) {
        ggml_backend_sched_free(scheduler);
        scheduler = nullptr;
    }

    for (auto backend: backends) {
        ggml_backend_free(backend);
    }
    backends.clear();
    llama_backend_free();
}

void LlmEngine::ResetChat() {
    chat_msgs_.clear();
    prompt_tokens_.clear();
    utf8_cache_.clear();
    n_past_ = 0;
    system_prompt_tokens_ = 0;
    system_prefilled_ = false;

    if (sampler_) {
        common_sampler_reset(sampler_.get());
    }

    if (ctx_) {
        llama_memory_t mem = llama_get_memory(ctx_);
        if (mem) llama_memory_clear(mem, false);
    }
}

std::vector<llama_token>
LlmEngine::Tokenize(const std::string &text, bool add_special, bool parse_special) const {
    if (!ctx_ || text.empty()) return {};
    return common_tokenize(ctx_, text, add_special, parse_special);
}

std::string LlmEngine::FormatMessageChunk(const std::string &role, const std::string &content,
                                          bool add_assistant) const {
    const bool use_chat_template = chat_templates_ != nullptr;
    if (use_chat_template) {
        common_chat_msg msg;
        msg.role = role;
        msg.content = content;
        return common_chat_format_single(chat_templates_.get(), chat_msgs_, msg, add_assistant,
                                         true /*use_jinja*/);
    }

    std::string chunk = role.empty() ? content : (role + ": " + content);
    if (!chunk.empty() && chunk.back() != '\n') {
        chunk.push_back('\n');
    }
    if (add_assistant) {
        chunk += "assistant: ";
    }
    return chunk;
}

bool LlmEngine::PrefillSystemPrompt() {
    if (system_prefilled_) return true;
    if (system_prompt_.empty()) {
        system_prefilled_ = true;
        return true;
    }

    const std::string formatted = FormatMessageChunk("system", system_prompt_, false);
    if (formatted.empty()) {
        system_prefilled_ = true;
        return true;
    }

    const bool use_chat_template = chat_templates_ != nullptr;
    const auto tokens = Tokenize(formatted, use_chat_template, use_chat_template);
    if (!EnsureContextCapacity(static_cast<int>(tokens.size()))) return false;
    if (!DecodeTokensInBatches(tokens, n_past_, false)) return false;

    chat_msgs_.push_back({"system", system_prompt_});
    system_prompt_tokens_ = static_cast<int>(tokens.size());
    system_prefilled_ = true;
    return true;
}

bool LlmEngine::EnsureContextCapacity(int incoming_tokens) {
    if (!ctx_) return false;
    const int n_ctx = llama_n_ctx(ctx_);
    if (n_ctx <= 0) return false;

    if (n_past_ + incoming_tokens < n_ctx - kOverflowHeadroom) {
        return true;
    }

    llama_memory_t mem = llama_get_memory(ctx_);
    if (!mem) return false;

    while (n_past_ + incoming_tokens >= n_ctx - kOverflowHeadroom) {
        if (system_prompt_tokens_ <= 0 || n_past_ <= system_prompt_tokens_) {
            llama_memory_clear(mem, false);
            prompt_tokens_.clear();
            n_past_ = 0;
            system_prompt_tokens_ = 0;
            system_prefilled_ = false;
            return true;
        }

        const int n_discard = std::max(1, (n_past_ - system_prompt_tokens_) / 2);
        llama_memory_seq_rm(mem, 0, system_prompt_tokens_, system_prompt_tokens_ + n_discard);
        llama_memory_seq_add(mem, 0, system_prompt_tokens_ + n_discard, n_past_, -n_discard);

        if (prompt_tokens_.size() >= static_cast<size_t>(system_prompt_tokens_ + n_discard)) {
            prompt_tokens_.erase(prompt_tokens_.begin() + system_prompt_tokens_,
                                 prompt_tokens_.begin() + system_prompt_tokens_ + n_discard);
        }
        n_past_ -= n_discard;
    }

    return true;
}

// loop over the tokens, and make the last logit to true
bool LlmEngine::DecodeTokensInBatches(const std::vector<llama_token> &tokens, llama_pos start_pos,
                                      bool compute_last_logit) {
    if (!ctx_ || tokens.empty()) return true;

    // iterate over the batch capcity to avoid queue buffer timeouts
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

// copy-pasted from the example repo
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

void
LlmEngine::Chat(const std::string &user_input, std::function<void(const std::string &)> callback) {
    if (!ctx_) {
        callback("[Error: Not loaded]");
        return;
    }
    if (!PrefillSystemPrompt()) {
        callback("[Error: System prefill failed]");
        return;
    }

    const std::string formatted = FormatMessageChunk("user", user_input, true);
    const bool use_chat_template = chat_templates_ != nullptr;
    const auto tokens = Tokenize(formatted, use_chat_template, use_chat_template);

    if (tokens.empty()) {
        callback("[Error: Empty prompt after formatting]");
        return;
    }

    if (!EnsureContextCapacity(static_cast<int>(tokens.size()))) {
        callback("[Error: Context overflow]");
        return;
    }

    if (!DecodeTokensInBatches(tokens, n_past_, true)) {
        callback("[Error: Prefill failed]");
        return;
    }

    chat_msgs_.push_back({"user", user_input});
    if (sampler_) {
        common_sampler_reset(sampler_.get());
    }

    if (!sampler_) {
        callback("[Error: Sampler not initialized]");
        return;
    }

    std::string response_text;
    int generated_tokens = 0;
    const int64_t t_start_us = ggml_time_us();
    const auto *vocab = llama_model_get_vocab(model_);

    for (int i = 0; i < max_gen_tokens_; i++) {
        if (!EnsureContextCapacity(1)) break;

        const llama_token token = common_sampler_sample(sampler_.get(), ctx_, -1);
        common_sampler_accept(sampler_.get(), token, true);

        if (llama_vocab_is_eog(vocab, token)) break;

        common_batch_clear(batch_);
        common_batch_add(batch_, token, n_past_, {0}, true);
        if (llama_decode(ctx_, batch_) != 0) {
            break;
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
}

bool LlmEngine::IsLoaded() const { return ctx_ != nullptr; }