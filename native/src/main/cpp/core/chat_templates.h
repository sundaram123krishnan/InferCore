#ifndef INFERCORE_CHAT_TEMPLATES_H
#define INFERCORE_CHAT_TEMPLATES_H

#include "chat.h"
#include "llama.h"

#include <string>
#include <string_view>
#include <vector>

struct chat_message {
    std::string role;
    std::string content;
};

struct chat_format_options {
    std::vector<chat_message> messages;
    std::string tools_json;
    bool add_generation_prompt = false;
    bool use_jinja = true;
};

class chat_templates {
public:
    chat_templates() = default;

    // overriding jinja is needed for some models like qwen 3.5 and for functionGemma model
    bool init(llama_model *model, std::string_view override_jinja = {});

    std::string format(const chat_format_options &opts) const;

    std::string format_system_prompt(const std::string &content,
                                     const std::string &role = "system") const;

    // This is essentially to stop tokenizing the system prompt again and again in each turn
    std::string format_user_turn(const std::string &system_content,
                                     const std::string &user_content,
                                     const std::string &system_role = "system") const;

    bool ready() const noexcept { return templates_ != nullptr; }

    void reset() noexcept { templates_.reset(); }

private:
    common_chat_templates_ptr templates_;
};

#endif // INFERCORE_CHAT_TEMPLATES_H
