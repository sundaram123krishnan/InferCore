#include "threadpools.h"
#include "android_cpu_affinity.h"

#include <algorithm>
#include <thread>

backend_status thread_pools_mgr::init(const int requested_threads, const bool with_vision) {
    std::vector<int> ordered_cores = android_cpu_affinity::detect_cores_by_max_frequency();
    if (ordered_cores.empty()) {
        ordered_cores.push_back(0);
    }

    const int n_gen = resolve_threads(requested_threads);
    const int n_prefill = std::max(1, n_gen / 2);
    std::vector<int> gen_cores = android_cpu_affinity::pick_top_cores(ordered_cores, n_gen);
    std::vector<int> prefill_cores = android_cpu_affinity::pick_top_cores(ordered_cores, n_prefill);

    pools_.generation_pool.generation_threads = n_gen;
    pools_.generation_pool.generation_thread_pool = make_pool(n_gen, gen_cores, false, kGenerationPollLevel);

    pools_.prefill_pool.prefill_threads = n_prefill;
    pools_.prefill_pool.prefill_thread_pool = make_pool(n_prefill, prefill_cores, true, kPrefillPollLevel);

    if (!pools_.generation_pool.generation_thread_pool || !pools_.prefill_pool.prefill_thread_pool) {
        return backend_status::ERROR_THREADPOOLS_CREATION_FAILED;
    }

    if (with_vision) {
        const int n_vision = resolve_threads(0); // always all cores, independent of requested_threads
        std::vector<int> vision_cores = android_cpu_affinity::pick_top_cores(ordered_cores, n_vision);
        pools_.vision_pool.vision_threads = n_vision;
        pools_.vision_pool.vision_thread_pool = make_pool(n_vision, vision_cores, true, kPrefillPollLevel);
        if (!pools_.vision_pool.vision_thread_pool) {
            return backend_status::ERROR_THREADPOOLS_CREATION_FAILED;
        }
    }

    return backend_status::OK;
}

void thread_pools_mgr::attach_generation(llama_context* ctx) {
    apply(ctx, pools_.generation_pool.generation_thread_pool.get(), pools_.generation_pool.generation_threads);
}

void thread_pools_mgr::attach_prefill(llama_context* ctx) {
    if (!pools_.prefill_pool.prefill_thread_pool) {
        attach_generation(ctx);
        return;
    }
    apply(ctx, pools_.prefill_pool.prefill_thread_pool.get(), pools_.prefill_pool.prefill_threads);
}

void thread_pools_mgr::attach_vision(llama_context* ctx) {
    if (!pools_.vision_pool.vision_thread_pool) {
        attach_generation(ctx);
        return;
    }
    apply(ctx, pools_.vision_pool.vision_thread_pool.get(), pools_.vision_pool.vision_threads);
}

void thread_pools_mgr::apply(llama_context* ctx, ggml_threadpool_t batch_pool, const int n_threads) {
    if (!pools_.generation_pool.generation_thread_pool) {
        return;
    }
    // default pool is generation pool
    auto* gen_pool = pools_.generation_pool.generation_thread_pool.get();
    llama_attach_threadpool(ctx, gen_pool, batch_pool);
    llama_set_n_threads(ctx, n_threads, n_threads);
}

int thread_pools_mgr::resolve_threads(const int requested) {
    int n = requested;
    if (n <= 0) {
        const auto hw = std::thread::hardware_concurrency();
        n = hw > 0 ? static_cast<int>(hw) : kDefaultGenerationThreadCount;
    }
    n = std::max(1, n);
    n = std::min(n, GGML_MAX_N_THREADS);
    n = std::min(n, kGenerationThreadCap);
    return n;
}

ggml_threadpool_ptr thread_pools_mgr::make_pool(const int n_threads, const std::vector<int>& cores, const bool strict,
                                                const uint32_t poll) {
    ggml_threadpool_params tpp = ggml_threadpool_params_default(n_threads);
    tpp.n_threads = n_threads;
    tpp.strict_cpu = strict;
    tpp.poll = poll;
    android_cpu_affinity::fill_ggml_cpu_mask(cores, tpp.cpumask, GGML_MAX_N_THREADS);
    return ggml_threadpool_ptr{ggml_threadpool_new(&tpp)};
}
