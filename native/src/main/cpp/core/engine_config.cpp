#include "engine_config.h"

llama_model_params to_llama_model_params(const llm_model_config &cfg) {
    llama_model_params mparams = llama_model_default_params();
    mparams.use_mmap = cfg.use_mmap;
    mparams.use_mlock = cfg.use_mlock;
    mparams.check_tensors = cfg.check_tensors;
    return mparams;
}

llama_context_params to_llama_context_params(const llm_ctx_config &cfg) {
    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = cfg.n_ctx;
    cparams.n_batch = cfg.batch_size;
    cparams.n_ubatch = cfg.ubatch_size;
    cparams.n_threads = cfg.n_threads;
    cparams.n_threads_batch = cfg.n_threads;
    cparams.flash_attn_type = cfg.flash_type;
    cparams.no_perf = true;   // TODO: I am not sure of this, but for now we have our own telemetry
    cparams.op_offload = false;  // keep compute on CPU
    cparams.offload_kqv = false;
    return cparams;
}

engine_config default_engine_config(std::string_view model_path,
                                    bool             tool_calling,
                                    bool             enable_draft,
                                    std::string_view system_session_cache) {
    engine_config cfg{};
    cfg.mode = tool_calling ? inference_mode::TOOL_CALLING : inference_mode::CHAT;

    cfg.model_config.model_path    = std::string(model_path);
    cfg.model_config.use_mmap      = true;
    cfg.model_config.use_mlock     = false;
    cfg.model_config.check_tensors = false;

    cfg.ctx_config.n_ctx         = 512;
    cfg.ctx_config.batch_size    = 256;
    cfg.ctx_config.ubatch_size   = 256;
    // TODO: auto-detect performance cores and pin the thread pool to them.
    cfg.ctx_config.n_threads                 = 2;
    cfg.ctx_config.seed                      = -1;
    cfg.ctx_config.temperature               = 0.7f;
    cfg.ctx_config.top_k                     = 40;
    cfg.ctx_config.top_p                     = 0.95f;
    cfg.ctx_config.min_p                     = 0.05f;
    cfg.ctx_config.max_gen_tokens            = 200;
    cfg.ctx_config.flash_type                = LLAMA_FLASH_ATTN_TYPE_ENABLED;
    cfg.ctx_config.enable_draft_prefill      = enable_draft;
    cfg.ctx_config.system_prompt             = "you are a helpful assitant"; // TODO: propagate from Kotlin
    cfg.ctx_config.system_session_cache_path = std::string(system_session_cache);
    return cfg;
}

common_params_sampling to_sampler_params(const llm_ctx_config &cfg,
                                         const inference_mode mode) {
    const bool is_tool_calling = mode == inference_mode::TOOL_CALLING;
    // some specific settings recommend by google for funcionGemma
    common_params_sampling sparams;
    sparams.temp = is_tool_calling ? 0.0f : cfg.temperature;
    sparams.top_k = is_tool_calling ? 1 : cfg.top_k;
    sparams.top_p = is_tool_calling ? 1.0f : cfg.top_p;
    sparams.min_p = is_tool_calling ? 0.0f : cfg.min_p;
    sparams.seed = cfg.seed;
    sparams.penalty_last_n = 0;
    sparams.penalty_repeat = 1.0f;
    sparams.no_perf = true;
    sparams.samplers = {
            COMMON_SAMPLER_TYPE_TOP_K,
            COMMON_SAMPLER_TYPE_TOP_P,
            COMMON_SAMPLER_TYPE_MIN_P,
            COMMON_SAMPLER_TYPE_TEMPERATURE,
    };
    return sparams;
}
