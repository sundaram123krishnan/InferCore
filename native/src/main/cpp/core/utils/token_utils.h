#ifndef INFERCORE_TOKEN_UTILS_H
#define INFERCORE_TOKEN_UTILS_H

#include "llama.h"
#include <vector>

namespace utils {
    [[nodiscard]] int common_prefix_length(const std::vector<llama_token> &a,
                                           const std::vector<llama_token> &b);
}

#endif
