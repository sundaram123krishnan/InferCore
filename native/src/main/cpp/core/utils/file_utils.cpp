#include "file_utils.h"

#include <algorithm>
#include <cctype>
#include <filesystem>

bool has_extension(const std::string &path, std::string_view expected_lowercase) {
    auto ext = std::filesystem::path(path).extension().string();
    std::transform(ext.begin(), ext.end(), ext.begin(),
                   [](unsigned char c) { return static_cast<char>(std::tolower(c)); });
    return ext == expected_lowercase;
}
