#include "sd_engine.h"

SdEngine::SdEngine() = default;

SdEngine::~SdEngine() {
    UnloadModel();
}

bool SdEngine::LoadModel(const SdConfig& config) {
    sd_ctx_params_t params;
    sd_ctx_params_init(&params);

    params.model_path = config.model_path.c_str();
    params.n_threads = config.thread_count;
    params.vae_decode_only = config.vae_decode_only;
    params.free_params_immediately = config.free_params_immediately;
    params.wtype = config.wtype;
    params.rng_type = config.rng_type;

    sd_ctx_ = new_sd_ctx(&params);

    if (sd_ctx_ == nullptr) {
        return false;
    }

    return true;
}

void SdEngine::UnloadModel() {
    if (sd_ctx_) {
        free_sd_ctx(sd_ctx_);
        sd_ctx_ = nullptr;
    }
}