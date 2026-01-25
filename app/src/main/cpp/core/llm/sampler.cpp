#include "sampler.h"

namespace infercore {

    Sampler::Sampler(float temperature, uint32_t seed) {
        if (temperature <= 0.0f) {
            sampler_ = llama_sampler_init_greedy();
        } else {

            sampler_ = llama_sampler_chain_init(llama_sampler_chain_default_params());
            llama_sampler_chain_add(sampler_, llama_sampler_init_top_k(seed));
            llama_sampler_chain_add(sampler_, llama_sampler_init_top_p(temperature, 1));
            llama_sampler_chain_add(sampler_, llama_sampler_init_temp(temperature));
            llama_sampler_chain_add(sampler_, llama_sampler_init_dist(seed));
        }
    }

    Sampler::~Sampler() {
        if (sampler_) {
            llama_sampler_free(sampler_);
            sampler_ = nullptr;
        }
    }

    llama_token Sampler::Select(struct llama_context *ctx, int32_t idx) {
        return (sampler_ && ctx) ? llama_sampler_sample(sampler_, ctx, idx) : -1;
    }

    void Sampler::Accept(llama_token token) {
        if (sampler_) llama_sampler_accept(sampler_, token);
    }

    void Sampler::Reset() {
        if (sampler_) llama_sampler_reset(sampler_);
    }
}
