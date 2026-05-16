#ifndef INFERCORE_FILE_UTILS_H
#define INFERCORE_FILE_UTILS_H

#include <string>
#include <string_view>

bool has_extension(const std::string& path, std::string_view expected_lowercase);

#endif // INFERCORE_FILE_UTILS_H
