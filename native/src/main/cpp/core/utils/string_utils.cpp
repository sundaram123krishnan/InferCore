#include "string_utils.h"
#include <algorithm>
#include <cctype>

namespace utils {

size_t suffix_prefix_overlap(std::string_view text, std::string_view marker) {
    const size_t max_k = marker.empty() ? 0 : std::min(text.size(), marker.size() - 1);
    for (size_t k = max_k; k > 0; --k) {
        if (text.compare(text.size() - k, k, marker.substr(0, k)) == 0) {
            return k;
        }
    }
    return 0;
}

std::string_view trim_trailing_ws(std::string_view text) {
    size_t end = text.size();
    while (end > 0 && std::isspace(static_cast<unsigned char>(text[end - 1])) != 0) {
        --end;
    }
    return text.substr(0, end);
}

size_t leading_ws_count(std::string_view text) {
    size_t i = 0;
    while (i < text.size() && std::isspace(static_cast<unsigned char>(text[i])) != 0) {
        ++i;
    }
    return i;
}

bool ends_with_ignoring_trailing_ws(std::string_view text, std::string_view suffix) {
    if (suffix.empty()) {
        return false;
    }
    const std::string_view trimmed = trim_trailing_ws(text);
    return trimmed.size() >= suffix.size() &&
           trimmed.compare(trimmed.size() - suffix.size(), suffix.size(), suffix) == 0;
}

size_t utf8_safe_end(std::string_view text, size_t end) {
    if (end > text.size()) {
        end = text.size();
    }
    if (end == 0) {
        return 0;
    }

    size_t i = end;
    while (i > 0 && (static_cast<unsigned char>(text[i - 1]) & 0xC0) == 0x80) {
        --i;
    }
    if (i == 0) {
        return end;
    }

    const size_t lead = i - 1;
    const auto head = static_cast<unsigned char>(text[lead]);
    size_t need;
    if ((head & 0x80) == 0x00) {
        need = 1;
    } else if ((head & 0xE0) == 0xC0) {
        need = 2;
    } else if ((head & 0xF0) == 0xE0) {
        need = 3;
    } else if ((head & 0xF8) == 0xF0) {
        need = 4;
    } else {
        return end;
    }

    return (lead + need <= end) ? end : lead;
}
} // namespace utils
