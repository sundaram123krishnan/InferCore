#ifndef INFERCORE_LLM_ENGINE_H
#define INFERCORE_LLM_ENGINE_H

#include "llama.h"
#include "backend_status.h"
#include "chat.h"
#include "sampling.h"
#include <string>
#include <vector>
#include <functional>
#include <atomic>
#include <cstddef>

enum class InferenceMode {
    CHAT = 0,
    TOOL_CALLING = 1
};

struct LlmModelConfig {
    std::string model_path;
    bool use_gpu = true;
    bool use_mmap = true;
    bool use_mlock = false;
};

struct LlmCtxConfig {
    int n_ctx = 1024;
    int n_threads = 4;
    int batch_size = 256;
    enum llama_flash_attn_type flash_type = LLAMA_FLASH_ATTN_TYPE_ENABLED;
    int max_gen_tokens = 1024;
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
    LlmEngine();

    ~LlmEngine();

    BackendStatus LoadModel(const LlmModelConfig &mc, const LlmCtxConfig &cc);

    void UnloadModel();

    [[nodiscard]] bool IsLoaded() const;

    BackendStatus
    Chat(const std::string &user_input, std::function<void(const std::string &)> callback);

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
    std::vector<llama_token> custom_stop_ids_;
    std::string system_prompt_;
    std::string chat_system_prompt_;
    std::string tool_system_prompt_;
    std::string utf8_cache_;
    InferenceMode inference_mode_ = InferenceMode::CHAT;

    bool system_prefilled_ = false;
    std::atomic<bool> cancel_requested_{false};
    int n_past_ = 0;
    int batch_capacity_ = 0;
    int system_prompt_tokens_ = 0;
    int max_gen_tokens_ = 0;
    int utf8_expected_continuations_ = 0;

    bool PrefillSystemPrompt();

    bool EnsureContextCapacity(int incoming_tokens);

    bool DecodeTokensInBatches(const std::vector<llama_token> &tokens, llama_pos start_pos,
                               bool compute_last_logit);

    [[nodiscard]] std::vector<llama_token>
    Tokenize(const std::string &text, bool add_special, bool parse_special) const;

    [[nodiscard]] std::string
    FormatMessageChunk(const std::string &role, const std::string &content,
                       bool add_assistant) const;

    [[nodiscard]] const char *GetSystemRole() const;

    void RewindToSystemPrompt();
    void RefreshCustomStopIds();
    [[nodiscard]] bool IsCustomStopToken(llama_token token) const;
    [[nodiscard]] bool IsStopToken(const struct llama_vocab *vocab, llama_token token) const;

    void ResetUtf8Accumulator();
    bool ConsumeUtf8Bytes(const char *bytes, size_t len);
    void AppendPieceAndEmitIfValid(const std::string &piece, std::string &response_text,
                                   const std::function<void(const std::string &)> &callback);
    void FlushUtf8Accumulator(std::string &response_text,
                              const std::function<void(const std::string &)> &callback);
};

#endif
