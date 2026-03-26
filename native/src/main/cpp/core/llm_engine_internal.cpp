#include "llm_engine_internal.h"
#include "android_cpu_affinity.h"
#include <algorithm>
#include <thread>

namespace llm_engine_internal {
    bool KvSeqRemove(struct llama_context *ctx, const llama_seq_id seq_id, const llama_pos p0,
                     const llama_pos p1) {
        if (!ctx) {
            return false;
        }

        llama_memory_t mem = llama_get_memory(ctx);
        if (!mem) {
            return false;
        }

        return llama_memory_seq_rm(mem, seq_id, p0, p1);
    }

    bool IsValidStateTransition(const EngineState from, const EngineState to) {
        // Row = source state, column = destination state.
        static constexpr bool kAllowed[5][5] = {
                /* from UNINITIALIZED */ {true, true, false, false, true},
                /* from LOADING       */ {true, true, true, true, true},
                /* from PREFILLING    */ {true, false, true, true, true},
                /* from READY         */ {true, true, false, true, true},
                /* from ERROR         */ {true, true, false, false, true},
        };

        const int from_index = static_cast<int>(from);
        const int to_index = static_cast<int>(to);
        if (from_index < 0 || from_index >= 5 || to_index < 0 || to_index >= 5) {
            return false;
        }

        return kAllowed[from_index][to_index];
    }

    int ResolveBatchSize(const int requested_batch_size) {
        return std::max(1, requested_batch_size);
    }

    int ResolveUBatchSize(const int batch_size, const int requested_ubatch_size) {
        const int candidate = requested_ubatch_size > 0 ? requested_ubatch_size : batch_size;
        return std::max(1, std::min(batch_size, candidate));
    }

    int ResolveGenerationThreadCount(const int requested_threads) {
        int resolved = requested_threads;

        if (resolved <= 0) {
            const auto hw = std::thread::hardware_concurrency();
            if (hw > 0) {
                resolved = static_cast<int>(hw);
            } else {
                resolved = kDefaultGenerationThreadCount;
            }
        }

        resolved = std::max(1, resolved);
        resolved = std::min(resolved, GGML_MAX_N_THREADS);
        resolved = std::min(resolved, kGenerationThreadCap);
        return resolved;
    }

    int ResolvePrefillThreadCount(const int generation_threads) {
        const int half = std::max(1, generation_threads / 2);
        return std::min(half, generation_threads);
    }

    int ResolveInteractivePromptChunkSize(const int token_count, const int max_chunk_size) {
        int target_chunk = kPromptChunkXLarge;
        if (token_count <= kPromptChunkSmallMaxTokens) {
            target_chunk = kPromptChunkSmall;
        } else if (token_count <= kPromptChunkMediumMaxTokens) {
            target_chunk = kPromptChunkMedium;
        } else if (token_count <= kPromptChunkLargeMaxTokens) {
            target_chunk = kPromptChunkLarge;
        }

        target_chunk = std::max(1, target_chunk);
        return std::max(1, std::min(max_chunk_size, target_chunk));
    }

    std::vector<int> SelectTopCores(const std::vector<int> &ordered_cores, const int max_count) {
        std::vector<int> selected = ordered_cores;
        if (max_count > 0 && selected.size() > static_cast<size_t>(max_count)) {
            selected.resize(static_cast<size_t>(max_count));
        }
        return selected;
    }

    ggml_threadpool_t CreateThreadpoolForCores(const int n_threads,
                                               const std::vector<int> &core_ids,
                                               const bool strict_cpu,
                                               const uint32_t poll_level) {
        struct ggml_threadpool_params tpp = ggml_threadpool_params_default(n_threads);
        tpp.n_threads = n_threads;
        tpp.strict_cpu = strict_cpu;
        tpp.poll = poll_level;
        android_cpu_affinity::FillGgmlCpuMask(core_ids, tpp.cpumask, GGML_MAX_N_THREADS);
        return ggml_threadpool_new(&tpp);
    }

    void ReserveForAppend(std::string &target, const size_t append_len,
                          const size_t floor_capacity) {
        if (append_len == 0) {
            return;
        }

        const size_t required_capacity = target.size() + append_len;
        if (target.capacity() >= required_capacity) {
            return;
        }

        const size_t grown_capacity =
                std::max(required_capacity, std::max(floor_capacity, target.capacity() * 2));
        target.reserve(grown_capacity);
    }

}
