#include "llm_engine.h"
#include "utils/file_utils.h"

#include <filesystem>
#include <vector>


llm_engine::llm_engine(engine_config &cfg) : cfg_(cfg) {}

llm_engine::~llm_engine() = default;

backend_status llm_engine::load_model() {
    std::lock_guard<std::mutex> lock(engine_mutex_);

    state_.store(engine_state::LOADING);

    if (!std::filesystem::exists(cfg_.model_config.model_path)) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_FILE_NOT_FOUND;
    }

    if (!has_extension(cfg_.model_config.model_path, ".gguf")) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_INVALID_MODEL_FORMAT;
    }

    try {
        ggml_backend_load_all();
    } catch (...) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_BACKEND_INIT_FAILED;
    }

    const auto mparams = to_llama_model_params(cfg_.model_config);
    model_ = llama_model_ptr{
            llama_model_load_from_file(cfg_.model_config.model_path.c_str(), mparams)
    };
    if (!model_) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_MODEL_LOAD_FAILED;
    }

    if (auto s = thread_pools_.init(cfg_.ctx_config.n_threads); s != backend_status::OK) {
        state_.store(engine_state::ERROR);
        return s;
    }

    const auto cparams = to_llama_context_params(cfg_.ctx_config);
    ctx_ = llama_context_ptr{llama_init_from_model(model_.get(), cparams)};
    if (!ctx_) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_CONTEXT_CREATION_FAILED;
    }
    thread_pools_.attach_generation(ctx_.get());

    auto sparams = to_sampler_params(cfg_.ctx_config, cfg_.mode);
    sampler_ = common_sampler_ptr{common_sampler_init(model_.get(), sparams)};
    if (!sampler_) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_SAMPLER_NOT_INITIALIZED;
    }

    if (!chat_templates_.init(model_.get())) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_CONTEXT_CREATION_FAILED;
    }

    if (auto s = kv_.init(ctx_.get(), cfg_.ctx_config.batch_size); s != backend_status::OK) {
        state_.store(engine_state::ERROR);
        return s;
    }

    state_.store(engine_state::PREFILLING);
    if (auto s = prefill_system_prompt_locked(); s != backend_status::OK) {
        state_.store(engine_state::ERROR);
        return s;
    }

    state_.store(engine_state::READY);
    return backend_status::OK;
}

std::vector<llama_token>
llm_engine::tokenize(const std::string &text, const bool add_special) const {
    if (!model_ || text.empty()) {
        return {};
    }

    const llama_vocab *vocab = llama_model_get_vocab(model_.get());
    std::vector<llama_token> tokens(text.size() + 2);

    int n = llama_tokenize(vocab, text.data(), static_cast<int>(text.size()),
                           tokens.data(), static_cast<int>(tokens.size()),
                           add_special, true);

    // if the allocated buffer is too small, we would resize it with the correct size
    if (n < 0) {
        tokens.resize(static_cast<size_t>(-n));
        n = llama_tokenize(vocab, text.data(), static_cast<int>(text.size()),
                           tokens.data(), static_cast<int>(tokens.size()),
                           add_special, true);
    }
    if (n <= 0) {
        return {};
    }
    tokens.resize(static_cast<size_t>(n));
    return tokens;
}

chat_result llm_engine::chat(const std::string &input,
                             std::function<void(const std::string &)> callback) {
    if (state_.load() != engine_state::READY) {
        return {backend_status::ERROR_NOT_INITIALIZED, {}};
    }

    std::lock_guard<std::mutex> lock(engine_mutex_);

    chat_stats stats{};
    const int64_t t_start_us = ggml_time_us();

    state_.store(engine_state::GENERATING);

    auto txn = kv_.begin_transaction();

    const std::string formatted = chat_templates_.format_user_turn(input);
    if (formatted.empty()) {
        state_.store(engine_state::READY);
        return {backend_status::ERROR_PREFILL_FAILED, stats};
    }

    const auto user_tokens = tokenize(formatted, false);
    if (user_tokens.empty()) {
        state_.store(engine_state::READY);
        return {backend_status::ERROR_PREFILL_FAILED, stats};
    }

    if (!kv_.can_fit(static_cast<int>(user_tokens.size()))) {
        state_.store(engine_state::READY);
        return {backend_status::ERROR_CONTEXT_OVERFLOW, stats};
    }
    thread_pools_.attach_generation(ctx_.get());

    const auto prefill_status = kv_.append(user_tokens, true);
    if (prefill_status != backend_status::OK) {
        state_.store(engine_state::READY);
        return {prefill_status, stats};
    }
    const int64_t t_gen_start_us = ggml_time_us();

    const llama_vocab *vocab = llama_model_get_vocab(model_.get());
    const int cfg_max_gen = cfg_.ctx_config.max_gen_tokens > 0 ? cfg_.ctx_config.max_gen_tokens
                                                               : kv_.context_budget();
    const int budget = std::min(cfg_max_gen, kv_.context_budget());

    int64_t t_first_token_us = 0;

    for (int i = 0; i < budget; ++i) {
        if (state_.load() == engine_state::CANCELLED) {
            state_.store(engine_state::READY);
            return {backend_status::ERROR_CANCELLED, stats};
        }

        const llama_token tok = common_sampler_sample(sampler_.get(), ctx_.get(), -1);
        common_sampler_accept(sampler_.get(), tok, /*accept_grammar=*/true);

        if (llama_vocab_is_eog(vocab, tok)) {
            break;
        }

        const std::string piece = common_token_to_piece(ctx_.get(), tok, true);
        if (callback) {
            callback(piece);
        }
        if (t_first_token_us == 0) {
            t_first_token_us = ggml_time_us();
        }

        if (auto s = kv_.append({tok}, true); s != backend_status::OK) {
            state_.store(engine_state::READY);
            return {s, stats};
        }

        ++stats.tokens_generated;
    }

    txn.commit();

    const int64_t t_end_us = ggml_time_us();

    const int64_t gen_duration_us = t_end_us - t_gen_start_us;
    if (stats.tokens_generated > 0 && gen_duration_us > 0) {
        stats.tokens_per_second =
                static_cast<double>(stats.tokens_generated) /
                (static_cast<double>(gen_duration_us) / 1e6);
    }

    stats.wall_time_us = t_end_us - t_start_us;
    stats.time_to_first_token_us = t_first_token_us > 0 ? (t_first_token_us - t_start_us)
                                                        : 0;

    state_.store(engine_state::READY);
    return {backend_status::OK, stats};
}

backend_status llm_engine::prefill_system_prompt_locked() {
    if (cfg_.ctx_config.system_prompt.empty()) {
        return backend_status::OK;
    }

    thread_pools_.attach_prefill(ctx_.get());

    const std::string role = cfg_.mode == inference_mode::TOOL_CALLING ? "developer" : "system";
    const std::string formatted = chat_templates_.format_system_prompt(
            cfg_.ctx_config.system_prompt, role);

    if (formatted.empty()) {
        thread_pools_.attach_generation(ctx_.get());
        return backend_status::OK;
    }

    const auto tokens = tokenize(formatted, true);
    if (tokens.empty()) {
        thread_pools_.attach_generation(ctx_.get());
        return backend_status::ERROR_SYSTEM_PREFILL_FAILED;
    }

    const auto append_status = kv_.append(tokens, false);
    thread_pools_.attach_generation(ctx_.get());
    if (append_status != backend_status::OK) {
        return backend_status::ERROR_SYSTEM_PREFILL_FAILED;
    }

    return backend_status::OK;
}
