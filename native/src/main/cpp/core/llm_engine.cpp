#include "llm_engine.h"
#include "utils/engine_state_utils.h"
#include "utils/file_utils.h"
#include "utils/token_utils.h"
#include <filesystem>
#include <vector>


llm_engine::llm_engine(engine_config &cfg) : cfg_(cfg) {}

llm_engine::~llm_engine() = default;

void llm_engine::discard_draft_locked() {
    if (draft_txn_ && family_ && !family_->supports_kv_rollback) {
        draft_txn_->commit();
    }
    draft_txn_.reset();
    draft_input_.clear();
    draft_tokens_.clear();
}

void llm_engine::request_cancel() noexcept {
    const engine_state expected = state_.load(std::memory_order_relaxed);
    switch (expected) {
        case engine_state::PREFILLING:
        case engine_state::DECODING:
            (void) utils::try_cancel_from(state_, expected);
            break;
        default:
            break;
    }
}

backend_status llm_engine::prefill_draft_locked(const std::string &input) {
    if (!input.empty() && input == draft_input_) {
        return backend_status::OK;
    }
    if (input.empty()) {
        return backend_status::OK;
    }
    const std::string formatted = chat_templates_.format_user_turn(
            cfg_.ctx_config.system_prompt, input, "system");
    if (formatted.empty()) {
        discard_draft_locked();
        return backend_status::OK;
    }
    auto tokens = tokenize(formatted, true);
    if (tokens.empty()) {
        discard_draft_locked();
        return backend_status::OK;
    }
    if (draft_txn_) {
        const int lcp = utils::common_prefix_length(draft_tokens_, tokens);
        int kept_len = lcp;
        if (lcp == static_cast<int>(tokens.size()) && lcp > 0) {
            kept_len = lcp - 1;
        }

        if (kept_len < static_cast<int>(draft_tokens_.size())) {
            if (draft_txn_->truncate_after(kept_len) != backend_status::OK) {
                discard_draft_locked();
            }
        }

        if (draft_txn_) {
            std::vector<llama_token> suffix(tokens.begin() + kept_len, tokens.end());
            if (!kv_.can_fit(static_cast<int>(suffix.size()))) {
                discard_draft_locked();
                return backend_status::OK;
            }
            if (!suffix.empty()) {
                if (auto s = kv_.append(suffix, true);
                        s != backend_status::OK) {
                    discard_draft_locked();
                    return s;
                }
            }
            draft_input_ = input;
            draft_tokens_ = std::move(tokens);
            return backend_status::OK;
        }
    }

    if (!kv_.can_fit(static_cast<int>(tokens.size()))) {
        return backend_status::OK;
    }
    draft_txn_.emplace(kv_.begin_transaction());
    if (auto s = kv_.append(tokens, true); s != backend_status::OK) {
        discard_draft_locked();
        return s;
    }
    draft_input_ = input;
    draft_tokens_ = std::move(tokens);
    return backend_status::OK;
}

backend_status llm_engine::prefill_draft(const std::string &input) {
    if (state_.load() != engine_state::READY) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    if (!cfg_.ctx_config.enable_draft_prefill || !(family_ && family_->supports_kv_rollback)) {
        return backend_status::OK;
    }
    std::unique_lock<std::mutex> lock(engine_mutex_, std::try_to_lock);
    if (!lock.owns_lock()) {
        return backend_status::ERROR_BUSY;
    }
    return prefill_draft_locked(input);
}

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

    auto cparams = to_llama_context_params(cfg_.ctx_config);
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

    family_ = &resolve_family(model_.get());

    if (!chat_templates_.init(model_.get(), family_->chat_template_override)) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_CONTEXT_CREATION_FAILED;
    }

    extra_stops_.clear();
    for (auto stop: family_->extra_stop_literals) {
        const auto toks = tokenize(std::string(stop), false);
        if (toks.size() == 1) {
            extra_stops_.insert(toks[0]);
        }
    }

    if (auto s = kv_.init(ctx_.get(), cfg_.ctx_config.batch_size); s != backend_status::OK) {
        state_.store(engine_state::ERROR);
        return s;
    }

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
    const int entry_state = static_cast<int>(state_.load());

    if (state_.load() != engine_state::READY) {
        return {backend_status::ERROR_NOT_INITIALIZED, {}};
    }

    std::lock_guard<std::mutex> lock(engine_mutex_);

    chat_stats stats{};
    const int64_t t_start_us = ggml_time_us();

    state_.store(engine_state::PREFILLING);

    thread_pools_.attach_generation(ctx_.get());

    if (auto s = prefill_draft_locked(input); s != backend_status::OK) {
        const bool cancelled = state_.load() == engine_state::CANCELLED;
        const auto status = cancelled ? backend_status::ERROR_CANCELLED : s;
        state_.store(engine_state::READY);
        return {status, stats};
    }

    if (!draft_txn_) {
        state_.store(engine_state::READY);
        return {backend_status::ERROR_CONTEXT_OVERFLOW, stats};
    }

    std::optional<kv_cache::transaction> txn;
    txn.emplace(std::move(*draft_txn_));
    discard_draft_locked();

    state_.store(engine_state::DECODING);

    const int64_t t_gen_start_us = ggml_time_us();

    const llama_vocab *vocab = llama_model_get_vocab(model_.get());
    const int cfg_max_gen = cfg_.ctx_config.max_gen_tokens > 0 ? cfg_.ctx_config.max_gen_tokens
                                                               : kv_.context_budget();
    const int budget = std::min(cfg_max_gen, kv_.context_budget());

    int64_t t_first_token_us = 0;

    // No partial KV rollback for hybrid models and disable draft prefilling as well, as if
    const bool commit_on_exit = !(family_ && family_->supports_kv_rollback);

    for (int i = 0; i < budget; ++i) {
        if (state_.load() == engine_state::CANCELLED) {
            if (commit_on_exit) txn->commit();
            state_.store(engine_state::READY);
            return {backend_status::ERROR_CANCELLED, stats};
        }

        const llama_token tok = common_sampler_sample(sampler_.get(), ctx_.get(), -1);
        common_sampler_accept(sampler_.get(), tok, true);

        if (llama_vocab_is_eog(vocab, tok) || extra_stops_.count(tok)) {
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
            const bool cancelled = state_.load() == engine_state::CANCELLED;
            const auto status = cancelled ? backend_status::ERROR_CANCELLED : s;
            if (commit_on_exit) txn->commit();
            state_.store(engine_state::READY);
            return {status, stats};
        }

        ++stats.tokens_generated;
    }

    txn->commit();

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

    const std::string formatted = chat_templates_.format_system_prompt(
            cfg_.ctx_config.system_prompt, "system");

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

backend_status llm_engine::save_snapshot(const std::string &path) {
    if (state_.load() != engine_state::READY) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    std::lock_guard<std::mutex> lock(engine_mutex_);
    if (!ctx_) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    const size_t bytes = llama_state_seq_save_file(ctx_.get(), path.c_str(), 0,
                                                   nullptr, 0);
    return bytes == 0 ? backend_status::ERROR_SAVE_SESSION_FAILED : backend_status::OK;
}

backend_status llm_engine::load_snapshot(const std::string &path) {
    if (state_.load() != engine_state::READY) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    std::lock_guard<std::mutex> lock(engine_mutex_);
    if (!ctx_) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    if (!std::filesystem::exists(path)) {
        return backend_status::ERROR_FILE_NOT_FOUND;
    }
    size_t n_out = 0;
    const size_t bytes = llama_state_seq_load_file(ctx_.get(), path.c_str(), 0, nullptr, 0, &n_out);
    if (bytes == 0) {
        return backend_status::ERROR_LOAD_SESSION_FAILED;
    }
    llama_memory_t mem = llama_get_memory(ctx_.get());
    const llama_pos pos_max = mem ? llama_memory_seq_pos_max(mem, 0) : -1;
    kv_.set_pos(pos_max < 0 ? 0 : static_cast<int>(pos_max) + 1);
    discard_draft_locked();
    return backend_status::OK;
}