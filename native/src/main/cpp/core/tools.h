#ifndef INFERCORE_TOOLS_H
#define INFERCORE_TOOLS_H

#include "chat.h"

#include <string>
#include <vector>

struct tool_call_native {
    std::string name;
    std::string arguments_json;
    std::string id;
};

struct tool_result_native {
    std::string name;
    std::string id;
    std::string content;
};

struct tool_parse_result {
    std::string content;
    std::string reasoning;
    std::vector<tool_call_native> calls;
};

enum class tool_state {
    inactive,
    idle,
    invoked,
};

class tool_session {
  public:
    bool active() const noexcept { return state_ != tool_state::inactive; }

    void configure(const common_chat_params& params);

    tool_parse_result parse(const std::string& accumulated, bool is_partial) const;

    const std::vector<std::string>& triggers() const noexcept { return triggers_; }

    const common_chat_params& params() const noexcept { return tool_params_; }

    void begin_turn(int kv_anchor_pos) noexcept {
        turn_anchor_pos_ = kv_anchor_pos;
        if (state_ != tool_state::inactive) {
            state_ = tool_state::idle;
        }
    }
    void mark_tool_invoked() noexcept { state_ = tool_state::invoked; }
    bool tool_invoked() const noexcept { return state_ == tool_state::invoked; }
    int turn_anchor_pos() const noexcept { return turn_anchor_pos_; }

    void reset() noexcept {
        tool_params_ = {};
        parser_params_ = {};
        triggers_.clear();
        state_ = tool_state::inactive;
        turn_anchor_pos_ = 0;
    }

  private:
    common_chat_params tool_params_;
    common_chat_parser_params parser_params_;
    std::vector<std::string> triggers_;
    tool_state state_ = tool_state::inactive;
    int turn_anchor_pos_ = 0;
};

#endif // INFERCORE_TOOLS_H
