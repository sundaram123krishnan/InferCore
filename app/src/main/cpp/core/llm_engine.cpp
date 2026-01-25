#include "llm_engine.h"
#include <filesystem>
#include <chrono>
#include <iomanip>
#include <sstream>
#include <iterator>

LlmEngine::LlmEngine() = default;

LlmEngine::~LlmEngine() {
    UnloadModel();
}

BackendStatus
LlmEngine::LoadModel(const LlmModelConfig &model_config, const LlmCtxConfig &ctx_config) {
    if (!std::filesystem::is_regular_file(model_config.model_path)) {
        return BackendStatus::ERROR_FILE_NOT_FOUND;
    }

    llama_backend_init();

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = model_config.use_gpu ? 99 : 0;
    mparams.use_mmap = model_config.use_mmap;
    mparams.use_mlock = model_config.mlock;

    model_ = llama_model_load_from_file(model_config.model_path.c_str(), mparams);
    if (!model_) return BackendStatus::ERROR_MODEL_LOAD_FAILED;

    tokenizer_ = new infercore::Tokenizer(model_);
    session_ = new infercore::LlmSession();
    sampler_ = new infercore::Sampler(0.7f, 42);

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = ctx_config.n_ctx;
    cparams.n_batch = ctx_config.batch_size;
    cparams.n_threads = ctx_config.n_threads;
    cparams.flash_attn_type = ctx_config.flash_attn;

    ctx_ = llama_init_from_model(model_, cparams);
    if (!ctx_) {
        UnloadModel();
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }

    return BackendStatus::OK;
}

void LlmEngine::UnloadModel() {
    delete tokenizer_;
    tokenizer_ = nullptr;
    delete session_;
    session_ = nullptr;
    delete sampler_;
    sampler_ = nullptr;

    if (ctx_) {
        llama_free(ctx_);
        ctx_ = nullptr;
    }
    if (model_) {
        llama_model_free(model_);
        model_ = nullptr;
    }

    llama_backend_free();
}

bool LlmEngine::IsLoaded() const {
    return ctx_ != nullptr && model_ != nullptr;
}

void LlmEngine::Generate(
        const std::string &prompt,
        const LlmCtxConfig &ctx_config,
        std::function<void(const std::string &)> onTokenCallback
) {
    std::vector<llama_token> tokens;

    auto it = token_cache_.find(prompt);
    if (it != token_cache_.end()) {
        tokens = it->second;
    } else {
        tokens = tokenizer_->Encode(prompt);
        token_cache_.emplace(prompt, tokens);
    }

    if (tokens.empty()) return;

    const int n_ctx = llama_n_ctx(ctx_);
    if ((int) tokens.size() >= n_ctx) {
        onTokenCallback("[Error: Prompt exceeds context window]");
        return;
    }

    std::vector<llama_token> new_tokens = session_->ProcessDiff(ctx_, tokens);

    const int prefill_batch_size = std::min(ctx_config.batch_size, n_ctx);
    llama_batch batch = llama_batch_init(prefill_batch_size, 0, 1);
    if (!batch.token) {
        onTokenCallback("[Error: Batch allocation failed]");
        return;
    }

    if (!new_tokens.empty()) {
        int processed = 0;
        while (processed < (int) new_tokens.size()) {
            int n = std::min(prefill_batch_size, (int) new_tokens.size() - processed);
            batch.n_tokens = n;

            for (int i = 0; i < n; ++i) {
                batch.token[i] = new_tokens[processed + i];
                batch.pos[i] = session_->GetPastCount() + processed + i;
                batch.n_seq_id[i] = 1;
                batch.seq_id[i][0] = 0;
                // process logits only for the last token
                batch.logits[i] = (processed + i == (int) new_tokens.size() - 1) ? 1 : 0;
            }

            if (llama_decode(ctx_, batch) != 0) {
                llama_batch_free(batch);
                onTokenCallback("[Error: Prefill decode failed]");
                return;
            }
            processed += n;
        }
        session_->Append(new_tokens);
    } else {
        batch.n_tokens = 1;
        batch.token[0] = tokens.back();
        batch.pos[0] = session_->GetPastCount() - 1;
        batch.n_seq_id[0] = 1;
        batch.seq_id[0][0] = 0;
        batch.logits[0] = 1;

        if (llama_decode(ctx_, batch) != 0) {
            llama_batch_free(batch);
            onTokenCallback("[Error: KV refresh failed]");
            return;
        }
    }

    const int max_gen = 200; // TODO: should be populated from user settings?
    int generated = 0;
    auto start_gen_time = std::chrono::high_resolution_clock::now();

    llama_token id = sampler_->Select(ctx_, -1);

    while (generated < max_gen) {
        if (id < 0) break;

        sampler_->Accept(id);

        std::string piece = tokenizer_->Decode(id);
        if (tokenizer_->IsStopToken(id, piece)) break;

        onTokenCallback(piece);

        session_->Append(id);
        generated++;

        if (session_->GetPastCount() >= n_ctx - 1) break;

        batch.n_tokens = 1;
        batch.token[0] = id;
        batch.pos[0] = session_->GetPastCount() - 1;
        batch.n_seq_id[0] = 1;
        batch.seq_id[0][0] = 0;
        batch.logits[0] = 1;

        if (llama_decode(ctx_, batch) != 0) {
            onTokenCallback("[Error: Generation decode failed]");
            break;
        }

        id = sampler_->Select(ctx_, -1);
    }

    llama_batch_free(batch);
    auto end_gen_time = std::chrono::high_resolution_clock::now();
    auto gen_duration = std::chrono::duration_cast<std::chrono::milliseconds>(
            end_gen_time - start_gen_time);

    if (gen_duration.count() > 0 && generated > 0) {
        double tokens_per_sec = (generated * 1000.0) / gen_duration.count();
        std::ostringstream stats;
        stats << "\n\n[Stats: " << generated << " tokens in "
              << gen_duration.count() << "ms | "
              << std::fixed << std::setprecision(2) << tokens_per_sec << " t/s]";
        onTokenCallback(stats.str());
    }
}


std::string LlmEngine::ApplyChatTemplate(
        const std::vector<std::pair<std::string, std::string>> &messages) const {
    if (!model_) return "";

    char model_template[2048];
    int32_t res_tmpl = llama_model_meta_val_str(model_, "tokenizer.chat_template", model_template,
                                                sizeof(model_template));

    const char *tmpl = (res_tmpl > 0) ? model_template : nullptr;

    std::vector<llama_chat_message> chat;
    for (const auto &msg: messages) {
        chat.push_back({msg.first.c_str(), msg.second.c_str()});
    }

    int32_t n_chars = llama_chat_apply_template(tmpl, chat.data(), chat.size(), true,
                                                nullptr,
                                                0
    );

    if (n_chars <= 0) return "";

    std::vector<char> buf(n_chars + 1);
    int32_t actual_chars = llama_chat_apply_template(tmpl, chat.data(), chat.size(), true,
                                                     buf.data(),
                                                     buf.size()
    );

    return (actual_chars > 0) ? std::string(buf.data(), actual_chars) : "";
}
