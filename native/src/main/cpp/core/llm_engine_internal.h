#ifndef INFERCORE_LLM_ENGINE_INTERNAL_H
#define INFERCORE_LLM_ENGINE_INTERNAL_H

#include "llm_engine.h"
#include "ggml.h"
#include "llama.cpp/ggml/include/ggml-cpu.h"
#include <array>
#include <cstddef>
#include <cstdint>
#include <vector>

namespace llm_engine_internal {
    inline constexpr int kOverflowHeadroom = 8;
    inline constexpr int kDefaultGenerationThreadCount = 4;
    inline constexpr int kDefaultPrefillThreadCount = 2;
    inline constexpr int kGenerationThreadCap = 8;
    inline constexpr uint32_t kGenerationPollLevel = 50;
    inline constexpr uint32_t kPrefillPollLevel = 10;
    inline constexpr int kPromptChunkSmallMaxTokens = 12;
    inline constexpr int kPromptChunkMediumMaxTokens = 96;
    inline constexpr int kPromptChunkLargeMaxTokens = 192;
    inline constexpr int kPromptChunkSmall = 1;
    inline constexpr int kPromptChunkMedium = 8;
    inline constexpr int kPromptChunkLarge = 12;
    inline constexpr int kPromptChunkXLarge = 16;
    inline constexpr int64_t kDraftPrefillDebounceUs = 180000; // 180ms debounce
    inline constexpr std::array<const char *, 4> kFunctionGemmaStopTokens = {
            "<end_of_turn>",
            "<end_function_call>",
            "<start_function_response>",
            "<end_function_response>",
    };

    [[nodiscard]] bool KvSeqRemove(struct llama_context *ctx, llama_seq_id seq_id, llama_pos p0,
                                   llama_pos p1);
    [[nodiscard]] bool IsValidStateTransition(EngineState from, EngineState to);
    [[nodiscard]] int ResolveBatchSize(int requested_batch_size);
    [[nodiscard]] int ResolveUBatchSize(int batch_size, int requested_ubatch_size);
    [[nodiscard]] int ResolveGenerationThreadCount(int requested_threads);
    [[nodiscard]] int ResolvePrefillThreadCount(int generation_threads);
    [[nodiscard]] int ResolveInteractivePromptChunkSize(int token_count, int max_chunk_size);
    [[nodiscard]] std::vector<int> SelectTopCores(const std::vector<int> &ordered_cores,
                                                  int max_count);
    [[nodiscard]] ggml_threadpool_t CreateThreadpoolForCores(int n_threads,
                                                             const std::vector<int> &core_ids,
                                                             bool strict_cpu,
                                                             uint32_t poll_level);
    void ReserveForAppend(std::string &target, size_t append_len, size_t floor_capacity);
}

#endif
