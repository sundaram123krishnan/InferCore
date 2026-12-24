#include "llm_engine.h"
#include "stream_router.h"
#include "utils/engine_state_utils.h"
#include "utils/file_utils.h"
#include "utils/token_utils.h"
#include <android/log.h>
#include <android/trace.h>
#include <chrono>
#include <filesystem>
#include <sys/system_properties.h>
#include <vector>

namespace {
// so ATrace_endSection() still fires on early returns
struct trace_section {
    explicit trace_section(const char* name) { ATrace_beginSection(name); }
    ~trace_section() { ATrace_endSection(); }
    trace_section(const trace_section&) = delete;
    trace_section& operator=(const trace_section&) = delete;
};

// ftrace drops events under sustained load on some devices, log directly too
constexpr const char* kTimingLogTag = "InferCoreTiming";
using mono_clock_t = std::chrono::steady_clock;
double elapsed_ms(mono_clock_t::time_point start) {
    return std::chrono::duration<double, std::milli>(mono_clock_t::now() - start).count();
}
} // namespace

llm_engine::llm_engine(engine_config& cfg) : cfg_(cfg) {}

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

backend_status llm_engine::prefill_draft_locked(const std::string& input) {
    if (!input.empty() && input == draft_input_) {
        return backend_status::OK;
    }
    if (input.empty()) {
        discard_draft_locked();
        return backend_status::OK;
    }
    const std::string formatted = chat_templates_.format_user_turn(cfg_.ctx_config.system_prompt, input, "system");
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
                if (auto s = kv_.append(suffix, true); s != backend_status::OK) {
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

backend_status llm_engine::prefill_draft(const std::string& input) {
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
    model_ = llama_model_ptr{llama_model_load_from_file(cfg_.model_config.model_path.c_str(), mparams)};
    if (!model_) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_MODEL_LOAD_FAILED;
    }

    const bool with_vision = !cfg_.model_config.projector_path.empty();
    if (auto s = thread_pools_.init(cfg_.ctx_config.n_threads, with_vision); s != backend_status::OK) {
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

    auto sparams = to_sampler_params(cfg_.ctx_config);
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

    if (!cfg_.model_config.projector_path.empty()) {
        mtmd_context_params mtmd_params = mtmd_context_params_default();
        mtmd_params.use_gpu = false;
        // mtmd has its own thread pool separate from llama's, so it needs the vision count too
        const int vision_threads = thread_pools_.vision_thread_count();
        mtmd_params.n_threads = vision_threads > 0 ? vision_threads : cfg_.ctx_config.n_threads;
        mtmd_params.image_max_tokens = 256; // backstop in case an image skips ImageDownscaler
        mtmd_ctx_.reset(mtmd_init_from_file(cfg_.model_config.projector_path.c_str(), model_.get(), mtmd_params));
        if (!mtmd_ctx_) {
            state_.store(engine_state::ERROR);
            return backend_status::ERROR_VISION_NOT_SUPPORTED;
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

std::vector<llama_token> llm_engine::tokenize(const std::string& text, const bool add_special) const {
    if (!model_ || text.empty()) {
        return {};
    }

    const llama_vocab* vocab = llama_model_get_vocab(model_.get());
    std::vector<llama_token> tokens(text.size() + 2);

    int n = llama_tokenize(vocab, text.data(), static_cast<int>(text.size()), tokens.data(),
                           static_cast<int>(tokens.size()), add_special, true);

    // if the allocated buffer is too small, we would resize it with the correct size
    if (n < 0) {
        tokens.resize(static_cast<size_t>(-n));
        n = llama_tokenize(vocab, text.data(), static_cast<int>(text.size()), tokens.data(),
                           static_cast<int>(tokens.size()), add_special, true);
    }
    if (n <= 0) {
        return {};
    }
    tokens.resize(static_cast<size_t>(n));
    return tokens;
}

backend_status llm_engine::chat(const std::string& input, const stream_sink& sink,
                                const std::vector<uint8_t>& image_bytes) {
    if (state_.load() != engine_state::READY) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }

    std::lock_guard<std::mutex> lock(engine_mutex_);

    if (!image_bytes.empty()) {
        if (!mtmd_ctx_) {
            return backend_status::ERROR_VISION_NOT_SUPPORTED;
        }
        state_.store(engine_state::PREFILLING);
        thread_pools_.attach_vision(ctx_.get());
        return chat_with_image_locked(input, image_bytes, sink);
    }

    state_.store(engine_state::PREFILLING);

    thread_pools_.attach_generation(ctx_.get());

    if (auto s = prefill_draft_locked(input); s != backend_status::OK) {
        const bool cancelled = state_.load() == engine_state::CANCELLED;
        return cancelled ? backend_status::ERROR_CANCELLED : s;
    }

    if (!draft_txn_) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_CONTEXT_OVERFLOW;
    }

    std::optional<kv_cache::transaction> txn;
    txn.emplace(std::move(*draft_txn_));
    discard_draft_locked();

    if (tools_.active()) {
        tools_.begin_turn(kv_.current_pos());
    }

    return decode_loop_locked(*txn, sink);
}

backend_status llm_engine::chat_with_image_locked(const std::string& input, const std::vector<uint8_t>& image_bytes,
                                                  const stream_sink& sink) {
    trace_section image_turn_section("infercore_image_turn");
    const auto t_turn_start = mono_clock_t::now();
    discard_draft_locked();

    const std::string marked_input = std::string(mtmd_get_marker(mtmd_ctx_.get())) + "\n" + input;
    const std::string formatted =
        chat_templates_.format_user_turn(cfg_.ctx_config.system_prompt, marked_input, "system");
    if (formatted.empty()) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_PREFILL_FAILED;
    }

    const mtmd_helper_bitmap_wrapper bmp_wrapper = mtmd_helper_bitmap_init_from_buf(
        mtmd_ctx_.get(), image_bytes.data(), image_bytes.size(), /*placeholder=*/false, mtmd_helper_init_opt_default());
    std::unique_ptr<mtmd_bitmap, c_deleter<mtmd_bitmap_free>> bitmap_guard(bmp_wrapper.bitmap);
    if (!bitmap_guard) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_IMAGE_LOAD_FAILED;
    }

    std::unique_ptr<mtmd_input_chunks, c_deleter<mtmd_input_chunks_free>> chunks_guard(mtmd_input_chunks_init());

    const mtmd_input_text text{formatted.c_str(), formatted.size(), /*add_special=*/true, /*parse_special=*/true};
    const mtmd_bitmap* bitmaps[] = {bitmap_guard.get()};
    if (mtmd_tokenize(mtmd_ctx_.get(), chunks_guard.get(), &text, bitmaps, 1) != 0) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_IMAGE_LOAD_FAILED;
    }

    const size_t n_tokens = mtmd_helper_get_n_tokens(chunks_guard.get());
    if (!kv_.can_fit(static_cast<int>(n_tokens))) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_CONTEXT_OVERFLOW;
    }

    std::optional<kv_cache::transaction> txn;
    txn.emplace(kv_.begin_transaction());

    llama_pos new_n_past = 0;
    int32_t eval_ret = 0;
    const double setup_ms = elapsed_ms(t_turn_start);
    {
        trace_section vision_encode_section("infercore_vision_encode");
        const auto t_encode_start = mono_clock_t::now();
        eval_ret = mtmd_helper_eval_chunks(mtmd_ctx_.get(), ctx_.get(), chunks_guard.get(), kv_.current_pos(),
                                           /*seq_id=*/0, cfg_.ctx_config.batch_size,
                                           /*logits_last=*/true, &new_n_past);
        __android_log_print(ANDROID_LOG_INFO, kTimingLogTag,
                            "vision encode+prefill: %.0fms (n_tokens=%zu, setup=%.0fms, ret=%d)",
                            elapsed_ms(t_encode_start), n_tokens, setup_ms, eval_ret);
    }
    if (eval_ret != 0) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_IMAGE_LOAD_FAILED;
    }
    kv_.set_pos(static_cast<int>(new_n_past));

    thread_pools_.attach_generation(ctx_.get()); // back to the small pool for decode

    if (tools_.active()) {
        tools_.begin_turn(kv_.current_pos());
    }

    return decode_loop_locked(*txn, sink);
}

backend_status llm_engine::decode_loop_locked(kv_cache::transaction& txn, const stream_sink& sink) {
    state_.store(engine_state::DECODING);
    trace_section decode_loop_section("infercore_decode_loop");
    const auto t_decode_start = mono_clock_t::now();

    const llama_vocab* vocab = llama_model_get_vocab(model_.get());
    const int cfg_max_gen = cfg_.ctx_config.max_gen_tokens > 0 ? cfg_.ctx_config.max_gen_tokens : kv_.context_budget();
    const int budget = std::min(cfg_max_gen, kv_.context_budget());

    const bool commit_on_exit = !(family_ && family_->supports_kv_rollback);

    stream_router stream(profile_.segments, profile_.initial_sink);
    std::string acc;
    const auto dispatch = [&](const routed& part) {
        if (part.text.empty()) {
            return;
        }
        switch (part.sink) {
        case segment_sink::reasoning:
            sink.reasoning(part.text);
            break;
        case segment_sink::content:
            sink.content(part.text);
            break;
        case segment_sink::tool_call:
            break;
        }
    };

    int generated = 0;
    for (int i = 0; i < budget; ++i) {
        generated = i + 1;
        if (state_.load() == engine_state::CANCELLED) {
            if (commit_on_exit)
                txn.commit();
            state_.store(engine_state::READY);
            return backend_status::ERROR_CANCELLED;
        }

        const llama_token tok = common_sampler_sample(sampler_.get(), ctx_.get(), -1);
        common_sampler_accept(sampler_.get(), tok, true);

        const bool preserved = profile_.preserved_ids.count(tok) > 0;
        const std::string piece = common_token_to_piece(ctx_.get(), tok, preserved);
        acc += piece;

        const bool is_eog = llama_vocab_is_eog(vocab, tok);
        const bool out_of_turn = !is_eog && !preserved && llama_vocab_is_control(vocab, tok);
        if (is_eog || profile_.stop_ids.count(tok) || out_of_turn) {
            break;
        }

        for (const routed& part : stream.feed(piece)) {
            dispatch(part);
        }
        if (stream.halted()) {
            break;
        }

        if (auto s = kv_.append({tok}, true); s != backend_status::OK) {
            const bool cancelled = state_.load() == engine_state::CANCELLED;
            if (commit_on_exit)
                txn.commit();
            state_.store(engine_state::READY);
            return cancelled ? backend_status::ERROR_CANCELLED : s;
        }
    }

    txn.commit();

    for (const routed& part : stream.finish()) {
        dispatch(part);
    }

    std::vector<tool_call_native> calls;
    if (tools_.active()) {
        const tool_parse_result parsed = tools_.parse(acc, false);
        calls = parsed.calls;
    }
    if (!calls.empty()) {
        tools_.mark_tool_invoked();
        for (const auto& c : calls) {
            sink.tool_call(c);
        }
    } else if (tools_.tool_invoked() && family_ && family_->supports_kv_rollback) {
        (void) kv_.truncate_to(tools_.turn_anchor_pos());
    }

    const double decode_ms = elapsed_ms(t_decode_start);
    __android_log_print(ANDROID_LOG_INFO, kTimingLogTag, "token generation: %.0fms for %d tokens (%.1f tok/s)",
                        decode_ms, generated, generated > 0 ? (generated * 1000.0 / decode_ms) : 0.0);

    state_.store(engine_state::READY);
    return backend_status::OK;
}

backend_status llm_engine::submit_tool_result(const tool_result_native& result, const stream_sink& sink) {
    if (state_.load() != engine_state::READY) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }

    std::lock_guard<std::mutex> lock(engine_mutex_);

    state_.store(engine_state::PREFILLING);
    thread_pools_.attach_generation(ctx_.get());

    const std::string formatted = chat_templates_.format_tool_turn(result.name, result.id, result.content);
    if (formatted.empty()) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_SYSTEM_PREFILL_FAILED;
    }

    const auto tokens = tokenize(formatted, true);
    if (tokens.empty()) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_SYSTEM_PREFILL_FAILED;
    }
    if (!kv_.can_fit(static_cast<int>(tokens.size()))) {
        state_.store(engine_state::READY);
        return backend_status::ERROR_CONTEXT_OVERFLOW;
    }

    std::optional<kv_cache::transaction> txn;
    txn.emplace(kv_.begin_transaction());
    if (auto s = kv_.append(tokens, true); s != backend_status::OK) {
        state_.store(engine_state::READY);
        return s;
    }

    return decode_loop_locked(*txn, sink);
}

backend_status llm_engine::prefill_system_prompt_locked() {
    // Debug-only switch used by the benchmark harness: `adb shell setprop debug.infercore.nothink 1`.
    // Unset (the default) leaves reasoning mode on, as before.
    {
        char value[PROP_VALUE_MAX] = {};
        const bool no_think = __system_property_get("debug.infercore.nothink", value) > 0 && value[0] == '1';
        chat_templates_.set_enable_thinking(!no_think);
    }
    chat_format_options capture;
    capture.add_generation_prompt = true;
    capture.tools_json = cfg_.ctx_config.tools_json;
    if (!cfg_.ctx_config.system_prompt.empty()) {
        capture.messages.push_back({"system", cfg_.ctx_config.system_prompt});
    } else {
        capture.messages.push_back({"user", "hi"});
    }

    const common_chat_params params = chat_templates_.apply(capture);
    tools_.configure(params);
    profile_ = decode_profile::build(params, tools_.triggers(), llama_model_get_vocab(model_.get()));

    if (cfg_.ctx_config.system_prompt.empty()) {
        return backend_status::OK;
    }

    thread_pools_.attach_prefill(ctx_.get());

    chat_format_options prefix;
    prefix.messages.push_back({"system", cfg_.ctx_config.system_prompt});
    if (tools_.active()) {
        prefix.tools_json = cfg_.ctx_config.tools_json;
    }
    const std::string formatted = chat_templates_.format(prefix);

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

backend_status llm_engine::save_snapshot(const std::string& path) {
    if (state_.load() != engine_state::READY) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    std::lock_guard<std::mutex> lock(engine_mutex_);
    if (!ctx_) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    const size_t bytes = llama_state_seq_save_file(ctx_.get(), path.c_str(), 0, nullptr, 0);
    return bytes == 0 ? backend_status::ERROR_SAVE_SESSION_FAILED : backend_status::OK;
}

backend_status llm_engine::load_snapshot(const std::string& path) {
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
