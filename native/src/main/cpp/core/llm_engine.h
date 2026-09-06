#ifndef INFERCORE_LLM_ENGINE_H
#define INFERCORE_LLM_ENGINE_H

#include "backend_status.h"
#include "chat_templates.h"
#include "decode_profile.h"
#include "engine_config.h"
#include "kv_cache.h"
#include "llama.h"
#include "llama_raii.h"
#include "model_family.h"
#include "mtmd-helper.h"
#include "mtmd.h"
#include "sampling.h"
#include "stream_router.h"
#include "threadpools.h"
#include "tools.h"

#include <atomic>
#include <cstdint>
#include <functional>
#include <memory>
#include <mutex>
#include <optional>
#include <string>
#include <vector>

/*
 * The conventions for this codebase follow nlohmann/json:
 * everything is snake_case except for template parameters.
 */

enum class engine_state {
    UNINITIALIZED = 0,
    LOADING = 1,
    PREFILLING = 2,
    READY = 3,
    DECODING = 4,
    CANCELLED = 5,
    ERROR = 6,
};

struct stream_sink {
    std::function<void(const std::string&)> content = [](const std::string&) {};
    std::function<void(const std::string&)> reasoning = [](const std::string&) {};
    std::function<void(const tool_call_native&)> tool_call = [](const tool_call_native&) {};
};

class llm_engine {
  public:
    llm_engine(engine_config& cfg);

    ~llm_engine();

    backend_status load_model();

    backend_status chat(const std::string& input, const stream_sink& sink,
                        const std::vector<uint8_t>& image_bytes = {});

    backend_status submit_tool_result(const tool_result_native& result, const stream_sink& sink);

    backend_status prefill_draft(const std::string& input);

    void request_cancel() noexcept;

    backend_status reset_chat();

    /*
     * Can't come up with a good name
     * Whenever the mode swtiches from CHAT to TOOL_CALL the session is saved to a bin file
     * */
    backend_status save_snapshot(const std::string& path);

    backend_status load_snapshot(const std::string& path);

    engine_state state() const noexcept { return state_.load(std::memory_order_relaxed); }

    bool supports_vision() const noexcept { return static_cast<bool>(mtmd_ctx_); }

  private:
    using mtmd_context_ptr = std::unique_ptr<mtmd_context, c_deleter<mtmd_free>>;
    mutable std::mutex engine_mutex_;
    std::atomic<engine_state> state_{engine_state::UNINITIALIZED};

    engine_config cfg_;

    llama_model_ptr model_;
    llama_context_ptr ctx_;
    common_sampler_ptr sampler_;
    chat_templates chat_templates_;
    tool_session tools_;

    decode_profile profile_;
    thread_pools_mgr thread_pools_;
    kv_cache kv_;
    mtmd_context_ptr mtmd_ctx_;

    const model_family* family_ = nullptr;

    /*
     * Draft Prefilling is an optimization that i decided to implement in order to speed up the prompt processing time
     * */
    std::optional<kv_cache::transaction> draft_txn_;
    std::string draft_input_;
    std::vector<llama_token> draft_tokens_;

    std::vector<llama_token> tokenize(const std::string& text, bool add_special) const;

    backend_status prefill_system_prompt_locked();

    backend_status prefill_draft_locked(const std::string& input);

    backend_status chat_with_image_locked(const std::string& input, const std::vector<uint8_t>& image_bytes,
                                          const stream_sink& sink);

    backend_status decode_loop_locked(kv_cache::transaction& txn, const stream_sink& sink);

    void discard_draft_locked();
};

#endif // INFERCORE_LLM_ENGINE_H
