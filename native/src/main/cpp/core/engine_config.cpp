#include "engine_config.h"

llama_model_params to_llama_model_params(const llm_model_config& cfg) {
    llama_model_params mparams = llama_model_default_params();
    if (cfg.use_mmap && cfg.use_mlock) {
        mparams.load_mode = LLAMA_LOAD_MODE_MMAP_MLOCK;
    } else if (cfg.use_mlock) {
        mparams.load_mode = LLAMA_LOAD_MODE_MLOCK;
    } else if (cfg.use_mmap) {
        mparams.load_mode = LLAMA_LOAD_MODE_MMAP;
    } else {
        mparams.load_mode = LLAMA_LOAD_MODE_NONE;
    }
    mparams.check_tensors = cfg.check_tensors;
    return mparams;
}

llama_context_params to_llama_context_params(const llm_ctx_config& cfg) {
    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = cfg.n_ctx;
    cparams.n_batch = cfg.batch_size;
    cparams.n_ubatch = cfg.ubatch_size;
    cparams.n_threads = cfg.n_threads;
    cparams.n_threads_batch = cfg.n_threads;
    cparams.flash_attn_type = cfg.flash_type;
    cparams.no_perf = true;     // TODO: I am not sure of this, but for now we have our own telemetry
    cparams.op_offload = false; // keep compute on CPU
    cparams.offload_kqv = false;
    return cparams;
}

engine_config default_engine_config(std::string_view model_path, bool enable_draft,
                                    std::string_view system_session_cache,
                                    std::string_view projector_path) {
    engine_config cfg{};

    cfg.model_config.model_path = std::string(model_path);
    cfg.model_config.projector_path = std::string(projector_path);
    cfg.model_config.use_mmap = true;
    cfg.model_config.use_mlock = false;
    cfg.model_config.check_tensors = false;

    cfg.ctx_config.n_ctx = 512; // TODO: Decide it later
    cfg.ctx_config.batch_size = 256;
    cfg.ctx_config.ubatch_size = 256;
    // text gen is memory-bound, more threads don't help much; vision gets its own pool (attach_vision)
    cfg.ctx_config.n_threads = 2;
    cfg.ctx_config.seed = -1;
    cfg.ctx_config.temperature = 0.7f;
    cfg.ctx_config.top_k = 40;
    cfg.ctx_config.top_p = 0.95f;
    cfg.ctx_config.min_p = 0.05f;
    cfg.ctx_config.max_gen_tokens = 2048;
    cfg.ctx_config.flash_type = LLAMA_FLASH_ATTN_TYPE_ENABLED;
    cfg.ctx_config.enable_draft_prefill = enable_draft;
    cfg.ctx_config.system_prompt = "you are a helpful assitant"; // TODO: propagate from Kotlin
    cfg.ctx_config.system_session_cache_path = std::string(system_session_cache);
    return cfg;
}

common_params_sampling to_sampler_params(const llm_ctx_config& cfg) {
    common_params_sampling sparams;
    sparams.temp = cfg.temperature;
    sparams.top_k = cfg.top_k;
    sparams.top_p = cfg.top_p;
    sparams.min_p = cfg.min_p;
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
