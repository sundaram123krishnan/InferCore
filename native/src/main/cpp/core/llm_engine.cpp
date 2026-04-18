#include "llm_engine.h"
#include "utils/file_utils.h"

#include <filesystem>

llm_engine::llm_engine(engine_config &cfg) : cfg_(cfg) {}

llm_engine::~llm_engine() = default;

backend_status llm_engine::load_model() {
    std::lock_guard<std::mutex> lock(engine_mutex_);

    state_.store(engine_state::LOADING);

    if (!std::filesystem::exists(cfg_.model_config.model_path)) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_FILE_NOT_FOUND;
    }

    if (!has_extension(cfg_.model_config.model_path, ".gguf")) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_INVALID_MODEL_FORMAT;
    }

    try {
        ggml_backend_load_all();
    } catch (...) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_BACKEND_INIT_FAILED;
    }

    llama_model_params mparams = llama_model_default_params();
    mparams.use_mmap      = cfg_.model_config.use_mmap;
    mparams.use_mlock     = cfg_.model_config.use_mlock;
    mparams.check_tensors = cfg_.model_config.check_tensors; // disabling it by default

    model_ = llama_model_ptr{
            llama_model_load_from_file(cfg_.model_config.model_path.c_str(), mparams)
    };
    if (!model_) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_MODEL_LOAD_FAILED;
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx           = cfg_.ctx_config.n_ctx;
    cparams.n_batch         = cfg_.ctx_config.batch_size;
    cparams.n_ubatch        = cfg_.ctx_config.ubatch_size;
    cparams.n_threads       = cfg_.ctx_config.n_threads;
    cparams.n_threads_batch = cfg_.ctx_config.n_threads;
    cparams.flash_attn_type = cfg_.ctx_config.flash_type;
    cparams.no_perf         = true;   // disable llama's perf metrics
    cparams.op_offload      = false;  // everything on CPU
    cparams.offload_kqv     = false;

    ctx_ = llama_context_ptr{llama_init_from_model(model_.get(), cparams)};
    if (!ctx_) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_CONTEXT_CREATION_FAILED;
    }

    common_params_sampling sparams;
    const bool is_tool_calling = cfg_.mode == inference_mode::TOOL_CALLING;
    sparams.temp  = is_tool_calling ? 0.0f : cfg_.ctx_config.temperature;
    sparams.top_k = is_tool_calling ? 1    : cfg_.ctx_config.top_k;
    sparams.top_p = is_tool_calling ? 1.0f : cfg_.ctx_config.top_p;
    sparams.min_p = is_tool_calling ? 0.0f : cfg_.ctx_config.min_p;
    sparams.samplers = {
            COMMON_SAMPLER_TYPE_TOP_K,
            COMMON_SAMPLER_TYPE_TOP_P,
            COMMON_SAMPLER_TYPE_MIN_P,
            COMMON_SAMPLER_TYPE_TEMPERATURE,
    };

    sampler_ = common_sampler_ptr{common_sampler_init(model_.get(), sparams)};
    if (!sampler_) {
        state_.store(engine_state::ERROR);
        return backend_status::ERROR_SAMPLER_NOT_INITIALIZED;
    }

    // TODO: thread pools, chat templates, and system-prompt prefill before declaring READY.


    state_.store(engine_state::READY);
    return backend_status::OK;
}
