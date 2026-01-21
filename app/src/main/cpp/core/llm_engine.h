#ifndef INFERCORE_APP_SRC_MAIN_CPP_CORE_LLM_ENGINE_H_
#define INFERCORE_APP_SRC_MAIN_CPP_CORE_LLM_ENGINE_H_

#include <string>
#include "llama.h"
#include "backend_status.h"

struct LlmModelConfig {
    std::string model_path;
    bool use_gpu = true;    // n_gpu_layers (99 vs 0)
    bool mlock = false;
    bool use_mmap = true;    // improves model loading
};

struct LlmCtxConfig {
    int n_ctx = 2048;      // n_ctx
    int n_threads = 4;     // n_threads
    int batch_size = 512;  // n_batch
    llama_flash_attn_type flash_attn = LLAMA_FLASH_ATTN_TYPE_ENABLED; // make it run faster on GPU's
    ggml_type k_type = GGML_TYPE_Q8_0;
    ggml_type v_type = GGML_TYPE_Q8_0;

};

class LlmEngine {
public:
    // TODO: Add Logger
    LlmEngine();

    ~LlmEngine();

    BackendStatus LoadModel(const LlmModelConfig &model_config, const LlmCtxConfig &ctx_config);

    void UnloadModel();

private:
    llama_model *model_ = nullptr;
    llama_context *ctx_ = nullptr;
};

#endif