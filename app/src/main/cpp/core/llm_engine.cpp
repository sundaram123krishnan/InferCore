//
// Created by sundaram on 1/20/26.
//

#include "llm_engine.h"
#include <filesystem>

LlmEngine::LlmEngine() = default;

LlmEngine::~LlmEngine() {
    UnloadModel();
}

BackendStatus
LlmEngine::LoadModel(const LlmModelConfig &llm_model_config, const LlmCtxConfig &llm_ctx_config) {
    // before initializing model check if file exists
    if (!std::filesystem::is_regular_file(llm_model_config.model_path)) {
        return BackendStatus::ERROR_FILE_NOT_FOUND;
    }

    try {
        llama_backend_init();
    } catch (...) {
        return BackendStatus::ERROR_BACKEND_INIT_FAILED;
    }

    // populate model config
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = llm_model_config.use_gpu ? 99 : 0;
    model_params.use_mmap = llm_model_config.use_mmap;
    model_params.use_mlock = llm_model_config.mlock;

    model_ = llama_model_load_from_file(llm_model_config.model_path.c_str(), model_params);
    if (model_ == nullptr) {
        return BackendStatus::ERROR_MODEL_LOAD_FAILED;
    }

    // populate context config
    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = llm_ctx_config.n_ctx;
    ctx_params.n_threads = llm_ctx_config.n_threads;
    ctx_params.n_threads_batch = llm_ctx_config.n_threads;
    ctx_params.n_batch = llm_ctx_config.batch_size;
    ctx_params.flash_attn_type = llm_ctx_config.flash_attn;

    // use kv cache for optimization
    ctx_params.type_k = llm_ctx_config.k_type;
    ctx_params.type_v = llm_ctx_config.v_type;


    ctx_ = llama_init_from_model(model_, ctx_params);

    if (ctx_ == nullptr) {
        return BackendStatus::ERROR_CONTEXT_CREATION_FAILED;
    }
    return BackendStatus::OK;
}

void LlmEngine::UnloadModel() {
    if (ctx_) {
        llama_free(ctx_);
        ctx_ = nullptr;
    }
    if (model_) {
        llama_model_free(model_);
        model_ = nullptr;
    }

    // completely deallocate resources
    llama_backend_free();
}