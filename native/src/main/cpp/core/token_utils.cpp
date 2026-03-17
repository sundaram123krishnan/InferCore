#include "token_utils.h"
#include <algorithm>

namespace token_utils {
    int ComputeCommonPrefixLength(const std::vector<llama_token> &a,
                                  const std::vector<llama_token> &b) {
        const size_t limit = std::min(a.size(), b.size());
        size_t i = 0;
        while (i < limit && a[i] == b[i]) {
            ++i;
        }
        return static_cast<int>(i);
    }
}
