#ifndef INFERCORE_TOKEN_UTILS_H
#define INFERCORE_TOKEN_UTILS_H

#include "llama.h"
#include <vector>

namespace token_utils {
    [[nodiscard]] int ComputeCommonPrefixLength(const std::vector<llama_token> &a,
                                                const std::vector<llama_token> &b);
}

#endif
