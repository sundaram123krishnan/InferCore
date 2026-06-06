#include "chat_templates.h"

#include "nlohmann/json.hpp"

bool chat_templates::init(llama_model* model, std::string_view override_jinja) {
    templates_ = common_chat_templates_init(model, std::string(override_jinja));
    return static_cast<bool>(templates_);
}

common_chat_params chat_templates::apply(const chat_format_options& opts) const {
    common_chat_templates_inputs inputs;
    inputs.use_jinja = opts.use_jinja;
    inputs.add_generation_prompt = opts.add_generation_prompt;

    inputs.messages.reserve(opts.messages.size());
    for (const auto& m : opts.messages) {
        common_chat_msg cm;
        cm.role = m.role;
        cm.content = m.content;
        inputs.messages.push_back(std::move(cm));
    }

    if (!opts.tools_json.empty()) {
        try {
            inputs.tools = common_chat_tools_parse_oaicompat(nlohmann::ordered_json::parse(opts.tools_json));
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

std::string chat_templates::format_system_prompt(const std::string& content, const std::string& role) const {
    if (content.empty()) {
        return {};
    }
    chat_format_options opts;
    opts.add_generation_prompt = false;
    opts.messages.push_back({role, content});
    return format(opts);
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
    return common_chat_format_single(templates_.get(), past, user, true, true);
}
