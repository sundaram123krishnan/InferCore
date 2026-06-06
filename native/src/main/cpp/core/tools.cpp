#include "tools.h"

std::string tool_session::configure(const chat_templates& tmpls, const std::string& system_prompt,
                                    const std::string& tools_json) {
    if (!tmpls.ready() || tools_json.empty()) {
        return {};
    }
    chat_format_options capture;
    // marking add generation true to capture the grammar/parser info
    capture.add_generation_prompt = true;
    if (!system_prompt.empty()) {
        capture.messages.push_back({"system", system_prompt});
    }
    capture.tools_json = tools_json;

    common_chat_params params = tmpls.apply(capture);
    if (params.format == COMMON_CHAT_FORMAT_CONTENT_ONLY) {
        return {};
    }

    tool_params_ = std::move(params);
    tools_active_ = true;

    chat_format_options prefix = capture;
    prefix.add_generation_prompt = false;
    // only return the prompt to update the kv, and exclude the model turn opener
    return tmpls.apply(prefix).prompt;
}

std::vector<tool_call_native> tool_session::parse(const std::string& accumulated) const {
    std::vector<tool_call_native> calls;
    if (!tools_active_ || accumulated.empty()) {
        return calls;
    }

    try {
        common_chat_parser_params pp(tool_params_);
        if (!tool_params_.parser.empty()) {
            pp.parser.load(tool_params_.parser);
        }

        common_chat_msg msg = common_chat_parse(accumulated, false, pp);
        calls.reserve(msg.tool_calls.size());
        for (const auto& tc : msg.tool_calls) {
            calls.push_back({tc.name, tc.arguments, tc.id});
        }
    } catch (const std::exception&) {
    }
    return calls;
}
