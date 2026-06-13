#ifndef INFERCORE_STRING_UTILS_H
#define INFERCORE_STRING_UTILS_H

#include <string>
#include <string_view>

namespace utils {
size_t suffix_prefix_overlap(std::string_view text, std::string_view marker);

// Returns `text` with trailing ASCII whitespace removed (a view, no copy).
std::string_view trim_trailing_ws(std::string_view text);

bool ends_with_ignoring_trailing_ws(std::string_view text, std::string_view suffix);

size_t utf8_safe_end(std::string_view text, size_t end);
}

#endif
