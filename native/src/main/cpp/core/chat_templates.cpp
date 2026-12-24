#include "chat_templates.h"

bool chat_templates::init(llama_model* model, std::string_view override_jinja) {
    templates_ = common_chat_templates_init(model, std::string(override_jinja));
    return templates_ != nullptr;
}

common_chat_params chat_templates::apply(const chat_format_options& opts) const {
    common_chat_templates_inputs inputs;
    inputs.use_jinja = opts.use_jinja;
    inputs.add_generation_prompt = opts.add_generation_prompt;
    inputs.enable_thinking = enable_thinking_;

    inputs.messages.reserve(opts.messages.size());
    for (const auto& m : opts.messages) {
        common_chat_msg cm;
        cm.role = m.role;
        cm.content = m.content;
        inputs.messages.push_back(std::move(cm));
    }

    if (!opts.tools_json.empty()) {
        try {
            inputs.tools = common_chat_tools_parse_oaicompat(common_json::parse(opts.tools_json));
        } catch (const std::exception&) {
            // TOOD: Do something about this dead caught exceptions
        }
    }

    return common_chat_templates_apply(templates_.get(), inputs);
}

std::string chat_templates::format(const chat_format_options& opts) const {
    if (!templates_) {
        return {};
    }
    return apply(opts).prompt;
}

std::string chat_templates::format_user_turn(const std::string& system_content, const std::string& user_content,
                                             const std::string& system_role) const {
    if (!templates_ || user_content.empty()) {
        return {};
    }
    std::vector<common_chat_msg> past;
    if (!system_content.empty()) {
        common_chat_msg sys;
        sys.role = system_role;
        sys.content = system_content;
        past.push_back(std::move(sys));
    }
    common_chat_msg user;
    user.role = "user";
    user.content = user_content;
    std::string formatted = common_chat_format_single(templates_.get(), past, user, true, true);
    // common_chat_format_single always renders with enable_thinking = true. With thinking disabled,
    // close the reasoning block exactly as the template does for enable_thinking = false.
    constexpr std::string_view open_tag = "<think>\n";
    if (!enable_thinking_ && formatted.size() >= open_tag.size() &&
        formatted.compare(formatted.size() - open_tag.size(), open_tag.size(), open_tag) == 0) {
        formatted += "\n</think>\n\n";
    }
    return formatted;
}

std::string chat_templates::format_tool_turn(const std::string& tool_name, const std::string& tool_call_id,
                                             const std::string& result) const {
    if (!templates_) {
        return {};
    }
    common_chat_msg tool_msg;
    tool_msg.role = "tool";
    tool_msg.content = result;
    tool_msg.tool_name = tool_name;
    tool_msg.tool_call_id = tool_call_id;
    return common_chat_format_single(templates_.get(), {}, tool_msg, true, true);
}
