#include "tools.h"

void tool_session::configure(const common_chat_params& params) {
    if (params.format == COMMON_CHAT_FORMAT_CONTENT_ONLY) {
        return;
    }

    tool_params_ = params;

    parser_params_ = common_chat_parser_params(tool_params_);
    if (!tool_params_.parser.empty()) {
        parser_params_.parser.load(tool_params_.parser);
    }

    triggers_.clear();
    for (const auto& trigger : tool_params_.grammar_triggers) {
        if (trigger.type == COMMON_GRAMMAR_TRIGGER_TYPE_WORD && !trigger.value.empty()) {
            triggers_.push_back(trigger.value);
        }
    }

    state_ = tool_state::idle;
}

tool_parse_result tool_session::parse(const std::string& accumulated, bool is_partial) const {
    tool_parse_result result;
    if (!active() || accumulated.empty()) {
        return result;
    }

    try {
        common_chat_msg msg = common_chat_parse(accumulated, is_partial, parser_params_);
        result.content = std::move(msg.content);
        result.reasoning = std::move(msg.reasoning_content);
        result.calls.reserve(msg.tool_calls.size());
        for (const auto& tc : msg.tool_calls) {
            result.calls.push_back({tc.name, tc.arguments, tc.id});
        }
    } catch (const std::exception&) {
    }
    return result;
}
