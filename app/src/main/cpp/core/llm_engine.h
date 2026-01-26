#ifndef INFERCORE_APP_SRC_MAIN_CPP_CORE_LLM_ENGINE_H_
#define INFERCORE_APP_SRC_MAIN_CPP_CORE_LLM_ENGINE_H_

#include <string>
#include <memory>
#include "llama.h"
#include "backend_status.h"
#include <functional>
#include "llm/sampler.h"
#include "llm/llm_session.h"
#include "llm/tokenizer.h"

struct LlmModelConfig {
    std::string model_path;
    bool use_gpu = true;    // n_gpu_layers (99 vs 0)
    bool mlock = false;
    bool use_mmap = true;    // enable memory map
};

struct LlmCtxConfig {
    int n_ctx = 1024;      // n_ctx - increased for longer chats
    int n_threads = 2;     // n_threads
    int batch_size = 128;  // n_batch
    llama_flash_attn_type flash_attn = LLAMA_FLASH_ATTN_TYPE_AUTO; // make it run faster on GPU's
};


class LlmEngine {
public:
    // TODO: Add Logger
    LlmEngine();

    ~LlmEngine();

    BackendStatus LoadModel(const LlmModelConfig &model_config, const LlmCtxConfig &ctx_config);
    bool IsLoaded() const;

    void UnloadModel();

    void Generate(const std::string &prompt, const LlmCtxConfig &ctx_config,
                  std::function<void(const std::string &)> onTokenCallback);

    std::string ApplyChatTemplate(const std::vector<std::pair<std::string, std::string>>& messages) const;

private:
    llama_model *model_ = nullptr;
    llama_context *ctx_ = nullptr;

    infercore::Sampler* sampler_ = nullptr;
    infercore::LlmSession* session_ = nullptr;
    infercore::Tokenizer* tokenizer_ = nullptr;
    llama_batch batch_ = { 0 };
    // cache the tokenized vector
    std::unordered_map<std::string, std::vector<llama_token>> token_cache_;
};

#endif