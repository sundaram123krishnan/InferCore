#include "string_utils.h"
#include <algorithm>
#include <cctype>

namespace utils {
    std::string ToLowerAscii(std::string value) {
        std::transform(value.begin(), value.end(), value.begin(),
                       [](const unsigned char c) { return static_cast<char>(std::tolower(c)); });
        return value;
    }
}
