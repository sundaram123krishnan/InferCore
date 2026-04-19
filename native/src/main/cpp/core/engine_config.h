#ifndef INFERCORE_ENGINE_CONFIG_H
#define INFERCORE_ENGINE_CONFIG_H

#include "llama.h"
#include "sampling.h"

#include <string>

enum class inference_mode {
    CHAT,
    TOOL_CALLING,
};

struct llm_model_config {
    std::string model_path;
    bool        use_mmap;
    bool        use_mlock;
    bool        check_tensors;
};

struct llm_ctx_config {
    int                   n_ctx;
    int                   batch_size;
    int                   ubatch_size;
    int                   n_threads;
    int                   seed;
    float                 temperature;
    int                   top_k;
    float                 top_p;
    float                 min_p;
    int                   max_gen_tokens;
    llama_flash_attn_type flash_type;
    std::string           system_prompt;
    std::string           system_session_cache_path;
    bool                  enable_draft_prefill;
};

struct engine_config {
    inference_mode   mode;
    llm_model_config model_config;
    llm_ctx_config   ctx_config;
};


llama_model_params     to_llama_model_params(const llm_model_config &cfg);
llama_context_params   to_llama_context_params(const llm_ctx_config &cfg);
common_params_sampling to_sampler_params(const llm_ctx_config &cfg, inference_mode mode);

#endif // INFERCORE_ENGINE_CONFIG_H
