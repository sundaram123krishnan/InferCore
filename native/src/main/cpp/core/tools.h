#ifndef INFERCORE_TOOLS_H
#define INFERCORE_TOOLS_H

#include "chat.h"
#include "chat_templates.h"

#include <string>
#include <vector>

struct tool_call_native {
    std::string name;
    std::string arguments_json;
    std::string id;
};

class tool_session {
  public:
    bool active() const noexcept { return tools_active_; }

    std::string configure(const chat_templates& tmpls, const std::string& system_prompt,
                          const std::string& tools_json);

    std::vector<tool_call_native> parse(const std::string& accumulated) const;

    const common_chat_params& params() const noexcept { return tool_params_; }

    void reset() noexcept {
        tool_params_ = {};
        tools_active_ = false;
    }

  private:
    common_chat_params tool_params_;
    bool tools_active_ = false;
};

#endif // INFERCORE_TOOLS_H
