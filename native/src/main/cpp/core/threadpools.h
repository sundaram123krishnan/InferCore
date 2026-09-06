#ifndef INFERCORE_THREADPOOLS_H
#define INFERCORE_THREADPOOLS_H

#include "backend_status.h"
#include "llama_raii.h"

#include <vector>

constexpr int kGenerationThreadCap = 8;
constexpr int kDefaultGenerationThreadCount = 4;
// TODO: Toggle the values of the poll level and see which works best for generation and prefiiling
constexpr uint32_t kGenerationPollLevel = 50;
constexpr uint32_t kPrefillPollLevel = 10;

struct generation_thread_pools {
    int generation_threads{0};
    ggml_threadpool_ptr generation_thread_pool;
};

struct prefill_thread_pools {
    int prefill_threads{0};
    ggml_threadpool_ptr prefill_thread_pool;
};

struct vision_thread_pools {
    int vision_threads{0};
    ggml_threadpool_ptr vision_thread_pool;
};

struct thread_pool_consumers {
    generation_thread_pools generation_pool;
    prefill_thread_pools prefill_pool;
    vision_thread_pools vision_pool;
};

class thread_pools_mgr {
  public:
    thread_pools_mgr() = default;
    backend_status init(int requested_threads, bool with_vision = false);
    void attach_generation(llama_context* ctx);
    void attach_prefill(llama_context* ctx);
    void attach_vision(llama_context* ctx); // all cores, image encode is compute-bound not memory-bound
    bool ready() const noexcept {
        return pools_.generation_pool.generation_thread_pool && pools_.prefill_pool.prefill_thread_pool;
    }

    int vision_thread_count() const noexcept { return pools_.vision_pool.vision_threads; }

  private:
    thread_pool_consumers pools_;
    void apply(llama_context* ctx, ggml_threadpool_t batch_pool, int n_threads);
    static int resolve_threads(int requested);
    static ggml_threadpool_ptr make_pool(int n_threads, const std::vector<int>& cores, bool strict, uint32_t poll);
};

#endif // INFERCORE_THREADPOOLS_H
