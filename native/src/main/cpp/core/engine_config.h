#ifndef INFERCORE_ENGINE_CONFIG_H
#define INFERCORE_ENGINE_CONFIG_H

#include "llama.h"
#include "sampling.h"

#include <string>
#include <string_view>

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

// Hardcoded defaults used until per-field config is propagated from Kotlin.
// TODO: replace with values forwarded from the Kotlin side.
engine_config default_engine_config(std::string_view model_path,
                                    bool             tool_calling,
                                    bool             enable_draft,
                                    std::string_view system_session_cache);

#endif // INFERCORE_ENGINE_CONFIG_H
