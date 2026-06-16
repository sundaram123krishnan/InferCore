#include "stream_router.h"

#include "utils/string_utils.h"

#include <algorithm>

stream_router::stream_router(std::vector<segment_def> segments, segment_sink initial) :
    segments_(std::move(segments)), current_(initial) {
    if (current_ != segment_sink::content) {
        for (const auto& seg : segments_) {
            if (seg.sink == current_) {
                active_ = &seg;
                break;
            }
        }
    }
}

std::vector<routed> stream_router::feed(std::string_view piece) {
    std::vector<routed> out;
    if (stopped()) {
        return out;
    }
    pending_.append(piece.data(), piece.size());

    while (!stopped()) {
        size_t marker_pos = std::string::npos;
        size_t holdback = 0;
        const segment_def* opened = nullptr;
        size_t marker_len = 0;
        bool stray_close = false;

        if (current_ == segment_sink::content) {
            for (const auto& seg : segments_) {
                if (const size_t pos = pending_.find(seg.open); pos < marker_pos) {
                    marker_pos = pos;
                    opened = &seg;
                    marker_len = seg.open.size();
                    stray_close = false;
                }
                holdback = std::max(holdback, utils::suffix_prefix_overlap(pending_, seg.open));

                if (!seg.close.empty()) {
                    if (const size_t pos = pending_.find(seg.close); pos < marker_pos) {
                        marker_pos = pos;
                        opened = nullptr;
                        marker_len = seg.close.size();
                        stray_close = true;
                    }
                    holdback = std::max(holdback, utils::suffix_prefix_overlap(pending_, seg.close));
                }
            }
        } else {
            if (const size_t pos = pending_.find(active_->close); pos != std::string::npos) {
                marker_pos = pos;
                marker_len = active_->close.size();
            }
            holdback = utils::suffix_prefix_overlap(pending_, active_->close);
        }

        if (marker_pos == std::string::npos) {
            const size_t kept = pending_.size() - std::min(holdback, pending_.size());
            emit(out, utils::utf8_safe_end(pending_, kept));
            return out;
        }

        emit(out, marker_pos);
        pending_.erase(0, marker_len);
        if (current_ != segment_sink::content) {
            current_ = segment_sink::content;
            active_ = nullptr;
            content_started_ = false;
        } else if (stray_close) {
            halted_ = true;
        } else {
            current_ = opened->sink;
            active_ = (opened->sink == segment_sink::tool_call) ? nullptr : opened;
        }
    }

    pending_.clear();
    return out;
}

std::vector<routed> stream_router::finish() {
    std::vector<routed> out;
    if (current_ != segment_sink::tool_call && !pending_.empty()) {
        emit(out, utils::utf8_safe_end(pending_, pending_.size()));
    }
    return out;
}

void stream_router::emit(std::vector<routed>& out, size_t n) {
    if (n == 0) {
        return;
    }
    size_t start = 0;
    if (current_ == segment_sink::content && !content_started_) {
        start = utils::leading_ws_count(std::string_view(pending_).substr(0, n));
        if (start == n) {
            pending_.erase(0, n);
            return;
        }
        content_started_ = true;
    }
    out.push_back({current_, pending_.substr(start, n - start)});
    pending_.erase(0, n);
}
