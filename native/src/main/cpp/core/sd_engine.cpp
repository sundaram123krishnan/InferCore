#include "sd_engine.h"
#include "backend_status.h"
#include <filesystem>

SdEngine::SdEngine() = default;

SdEngine::~SdEngine() {
    UnloadModel();
}
// TODO: Image generation
BackendStatus SdEngine::LoadModel(const SdConfig& config) {

    if (!std::filesystem::exists(config.model_path)) {
        return BackendStatus::ERROR_FILE_NOT_FOUND;
    }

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
        return BackendStatus::ERROR_MODEL_LOAD_FAILED;
        ;
    }

    return BackendStatus::OK;
}

void SdEngine::UnloadModel() {
    if (sd_ctx_) {
        free_sd_ctx(sd_ctx_);
        sd_ctx_ = nullptr;
    }
}
