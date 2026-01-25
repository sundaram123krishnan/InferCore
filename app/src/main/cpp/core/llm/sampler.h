//
// Created by sundaram on 1/24/26.
//

#ifndef INFERCORE_SAMPLER_H
#define INFERCORE_SAMPLER_H

#include "llama.h"

namespace infercore {
    class Sampler {
    public:
        // temperature, seed will be populated from user settings
        Sampler(float temperature, uint32_t seed);

        ~Sampler();

        llama_token Select(struct llama_context *ctx, int32_t idx);

        void Accept(llama_token token);

        void Reset();

    private:
        struct llama_sampler *sampler_ = nullptr;
    };

}

#endif //INFERCORE_SAMPLER_H
