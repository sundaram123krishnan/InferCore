#ifndef INFERCORE_LLM_ENGINE_H
#define INFERCORE_LLM_ENGINE_H

#include "llama.h"
#include "backend_status.h"
#include "chat.h"
#include "sampling.h"
#include <string>
#include <string_view>
#include <vector>
#include <functional>
#include <atomic>
#include <cstddef>
#include <cstdint>
#include <condition_variable>
#include <memory>
#include <mutex>
#include <thread>
#include <unordered_set>

enum class InferenceMode {
    CHAT = 0,
    TOOL_CALLING = 1
};

enum class EngineState {
    UNINITIALIZED = 0,
    LOADING = 1,
    PREFILLING = 2,
    READY = 3,
    ERROR = 4
};

struct LlmModelConfig {
    std::string model_path;
    bool use_gpu = true;
    bool use_mmap = true;
    bool use_mlock = false;
    bool check_tensors = false;
    int op_offload_min_batch = 24;
};

struct LlmCtxConfig {
    int n_ctx = 1024;
    int n_threads = 4;
    int batch_size = 32;
    int ubatch_size = 16;
    bool use_quantized_kv_cache = true;
    enum llama_flash_attn_type flash_type = LLAMA_FLASH_ATTN_TYPE_ENABLED;
    int max_gen_tokens = 512;
    float temperature = 1.0f;
    int32_t top_k = 64;
    float top_p = 0.95f;
    float min_p = 0.05f;
    uint32_t seed = LLAMA_DEFAULT_SEED;
    InferenceMode inference_mode = InferenceMode::CHAT;
    std::string system_prompt;
};

class LlmEngine {
public:
    using StateListener = std::function<void(EngineState, BackendStatus)>;

    LlmEngine();

    ~LlmEngine();

    BackendStatus LoadModel(const LlmModelConfig &mc, const LlmCtxConfig &cc);

    BackendStatus PrefillSystemPrompt();

    BackendStatus LoadModelAsync(const LlmModelConfig &mc, const LlmCtxConfig &cc,
                                 StateListener listener = nullptr);

    void UnloadModel();

    [[nodiscard]] bool IsLoaded() const;

    [[nodiscard]] bool IsReady() const;

    [[nodiscard]] EngineState GetState() const;

    BackendStatus
    Chat(const std::string &user_input, std::function<void(const std::string &)> callback);

    BackendStatus PrefillDraft(const std::string &draft_input);

    void ResetChat();

    void RequestCancel();

private:
    llama_model *model_ = nullptr;
    llama_context *ctx_ = nullptr;
    common_sampler_ptr sampler_;
    common_chat_templates_ptr chat_templates_;
    llama_batch batch_ = {0};
    std::vector<common_chat_msg> chat_msgs_;
    std::vector<llama_token> prompt_tokens_;
    std::unordered_set<llama_token> custom_stop_ids_;
    std::vector<int> generation_core_ids_;
    std::vector<int> prefill_core_ids_;
    std::string system_prompt_;
    std::string chat_system_prompt_;
    std::string tool_system_prompt_;
    std::string utf8_cache_;
    InferenceMode inference_mode_ = InferenceMode::CHAT;

    bool system_prefilled_ = false;
    std::atomic<bool> cancel_requested_{false};
    ggml_threadpool_t threadpool_generation_ = nullptr;
    ggml_threadpool_t threadpool_prefill_ = nullptr;
    int n_past_ = 0;
    int batch_capacity_ = 0;
    int system_prompt_tokens_ = 0;
    int max_gen_tokens_ = 0;
    int utf8_expected_continuations_ = 0;
    int generation_thread_count_ = 4;
    int prefill_thread_count_ = 2;
    std::string runtime_diag_;
    bool runtime_diag_emitted_ = false;

    mutable std::mutex engine_mutex_;
    mutable std::mutex state_mutex_;
    std::condition_variable state_cv_;
    std::unique_ptr<std::thread> load_thread_;
    StateListener state_listener_;
    EngineState state_ = EngineState::UNINITIALIZED;
    BackendStatus last_status_ = BackendStatus::ERROR_NOT_INITIALIZED;
    std::string pending_user_input_;
    std::atomic<bool> is_ready_{false};
    std::atomic<bool> abort_work_{false};
    bool is_background_prefill_ = false;
    bool draft_active_ = false;
    int draft_start_n_past_ = 0;
    std::string draft_input_;
    std::string pending_draft_input_;
    std::vector<llama_token> draft_tokens_;
    int64_t next_draft_prefill_us_ = 0;

    void SetState(EngineState state, BackendStatus status);
    void AbortAndJoinLoadThread();
    void ReleaseResourcesLocked();
    void ResetChatLocked();
    BackendStatus InitializeModelAndContextLocked(const LlmModelConfig &mc,
                                                  const LlmCtxConfig &cc);
    BackendStatus InitializeBatchLocked(const LlmCtxConfig &cc);
    BackendStatus InitializeCpuThreadpoolsLocked();
    BackendStatus InitializePromptsAndTemplatesLocked(const LlmCtxConfig &cc);
    BackendStatus InitializeSamplerLocked(const LlmCtxConfig &cc);
    void BuildRuntimeDiagnosticsLocked(const LlmModelConfig &mc, const LlmCtxConfig &cc);
    void ApplyGenerationThreadingLocked();
    void ApplyPrefillThreadingLocked();
    BackendStatus PrefillDraftLocked(const std::string &draft_input, bool allow_debounce);
    BackendStatus WaitUntilReadyForChat(const std::string &user_input,
                                        std::string &effective_input);
    bool PrefillSystemPromptLocked();
    void ClearDraftLocked();
    bool RollbackDraftToPositionLocked(int target_n_past);
    bool BuildDraftTokensLocked(const std::string &draft_input, std::vector<llama_token> &tokens_out);

    bool EnsureContextCapacity(int incoming_tokens);

    bool DecodeTokensInBatches(const std::vector<llama_token> &tokens, llama_pos start_pos,
                               bool compute_last_logit);

    [[nodiscard]] std::vector<llama_token>
    Tokenize(std::string_view text, bool add_special, bool parse_special) const;

    [[nodiscard]] std::string
    FormatMessageChunk(std::string_view role, std::string_view content,
                       bool add_assistant) const;

    [[nodiscard]] const char *GetSystemRole() const;

    void RewindToSystemPrompt();
    void RefreshCustomStopIds();
    [[nodiscard]] bool IsCustomStopToken(llama_token token) const;
    [[nodiscard]] bool IsStopToken(const struct llama_vocab *vocab, llama_token token) const;

    void ResetUtf8Accumulator();
    bool ConsumeUtf8Bytes(const char *bytes, size_t len);
    void AppendPieceAndEmitIfValid(std::string_view piece, std::string &response_text,
                                   const std::function<void(const std::string &)> &callback);
    void FlushUtf8Accumulator(std::string &response_text,
                              const std::function<void(const std::string &)> &callback);
};

#endif
