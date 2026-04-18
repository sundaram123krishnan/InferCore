#ifndef INFERCORE_LLM_ENGINE_H
#define INFERCORE_LLM_ENGINE_H

#include "backend_status.h"
#include "chat.h"
#include "llama.h"
#include "llama_raii.h"
#include "sampling.h"
#include <atomic>
#include <condition_variable>
#include <cstddef>
#include <cstdint>
#include <functional>
#include <memory>
#include <mutex>
#include <string>
#include <string_view>
#include <thread>
#include <unordered_set>
#include <vector>

/*
 * The conventions for this codebase is following nlohmann/json
 * A good rule of thumb: everything is snake_case, except template parameters.
 */
enum class inference_mode {
    CHAT,
    TOOL_CALLING
};


enum class engine_state {
    UNINITIALIZED = 0,
    LOADING = 1,
    PREFILLING = 2,
    READY = 3,
    GENERATING = 4,
    CANCELLED = 5,
    ERROR = 6,
};

struct llm_model_config {
    std::string model_path;
    bool use_mmap;
    bool use_mlock;
    bool check_tensors;
};

struct llm_ctx_config {
    int n_ctx;
    int batch_size;
    int ubatch_size;
    int n_threads;
    int seed;
    float temperature;
    int top_k;
    float top_p;
    float min_p;
    int max_gen_tokens;
    llama_flash_attn_type flash_type;
    std::string system_prompt;
    std::string system_session_cache_path;
    bool enable_draft_prefill;
};

struct chat_stats {
    int tokens_generated;
    double tokens_per_second;
    int64_t wall_time_us;
    int64_t time_to_first_token_us;
};

struct chat_result {
    backend_status status;
    chat_stats stats;
};

struct engine_config {
    inference_mode mode;
    llm_model_config model_config;
    llm_ctx_config ctx_config;
};


class llm_engine {
public:
    llm_engine(engine_config& cfg);

    ~llm_engine();

    backend_status load_model();

    chat_result chat(const std::string &input, std::function<void(const std::string &)> callback);

    backend_status prefill_draft(const std::string &input);

    void request_cancel() noexcept;

    backend_status reset_chat();

    backend_status save_snapshot(const std::string &path);

    backend_status load_snapshot(const std::string &path);

    inference_mode mode() const noexcept { return cfg_.mode; }

    engine_state state() const noexcept { return state_.load(std::memory_order_relaxed); }

private:
    engine_config cfg_;
    mutable std::mutex engine_mutex_;
    std::atomic<engine_state> state_{engine_state::UNINITIALIZED};

    llama_model_ptr model_;
    llama_context_ptr ctx_;
    common_sampler_ptr sampler_;
};

#endif
