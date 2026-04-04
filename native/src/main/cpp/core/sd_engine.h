//
// Created by sundaram on 1/20/26.
//

#ifndef INFERCORE_SD_ENGINE_H
#define INFERCORE_SD_ENGINE_H

#include "backend_status.h"
#include "stable-diffusion.h"
#include <string>
#include <vector>

struct SdConfig {
    std::string model_path;
    int thread_count = 4;
    bool vae_decode_only = true;
    bool free_params_immediately = true;
    sd_type_t wtype = SD_TYPE_COUNT;
    rng_type_t rng_type = STD_DEFAULT_RNG;
};

class SdEngine {
  public:
    // TODO: Initialize Logger
    SdEngine();

    ~SdEngine();

    BackendStatus LoadModel(const SdConfig& config);

    void UnloadModel();

  private:
    sd_ctx_t* sd_ctx_ = nullptr;
};

#endif // INFERCORE_SD_ENGINE_H
