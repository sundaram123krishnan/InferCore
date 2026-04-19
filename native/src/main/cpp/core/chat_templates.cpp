#include "chat_templates.h"

bool chat_templates::init(llama_model *model) {
    templates_ = common_chat_templates_init(model,"");
    return static_cast<bool>(templates_);
}

std::string chat_templates::format(const chat_format_options &opts) const {
    if (!templates_) {
        return {};
    }

    common_chat_templates_inputs inputs;
    inputs.use_jinja             = opts.use_jinja;
    inputs.add_generation_prompt = opts.add_generation_prompt;

    inputs.messages.reserve(opts.messages.size());
    for (const auto &m : opts.messages) {
        common_chat_msg cm;
        cm.role    = m.role;
        cm.content = m.content;
        inputs.messages.push_back(std::move(cm));
    }

    // TODO: parse opts.tools_json into `inputs.tools`
    (void) opts.tools_json;

    return common_chat_templates_apply(templates_.get(), inputs).prompt;
}

std::string chat_templates::format_system_prompt(const std::string &content,
                                                 const std::string &role) const {
    if (content.empty()) {
        return {};
    }
    chat_format_options opts;
    opts.add_generation_prompt = false;
    opts.messages.push_back({role, content});
    return format(opts);
}

std::string chat_templates::format_user_turn(const std::string &content) const {
    if (content.empty()) {
        return {};
    }
    chat_format_options opts;
    opts.add_generation_prompt = true; // append the assistant cue
    opts.messages.push_back({"user", content});
    return format(opts);
}
