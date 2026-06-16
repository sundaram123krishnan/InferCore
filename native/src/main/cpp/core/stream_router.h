#ifndef INFERCORE_STREAM_ROUTER_H
#define INFERCORE_STREAM_ROUTER_H

#include <string>
#include <string_view>
#include <vector>

enum class segment_sink {
    content,
    reasoning,
    tool_call,
};

struct segment_def {
    std::string open;
    std::string close;
    segment_sink sink;
};

struct routed {
    segment_sink sink;
    std::string text;
};

class stream_router {
  public:
    stream_router(std::vector<segment_def> segments, segment_sink initial);

    std::vector<routed> feed(std::string_view piece);
    std::vector<routed> finish();

    // sometimes model generates stray eog's, so handle it gracefully
    bool halted() const noexcept { return halted_; }


  private:
    void emit(std::vector<routed>& out, size_t n);

    bool stopped() const noexcept { return current_ == segment_sink::tool_call || halted_; }

    std::vector<segment_def> segments_;
    std::string pending_;
    segment_sink current_;
    const segment_def* active_ = nullptr;
    bool halted_ = false;
    bool content_started_ = false;
};

#endif // INFERCORE_STREAM_ROUTER_H
