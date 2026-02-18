#ifndef INFERCORE_PROMPT_TEMPLATES_H
#define INFERCORE_PROMPT_TEMPLATES_H

#include "chat.h"
#include <vector>

namespace prompt_templates {
    const char *DefaultSystemPrompt();
    const char *FunctionGemmaDeveloperPrompt();
    const char *FunctionGemmaToolCallingTemplate();
    const std::vector<common_chat_tool> &ToolCallingTools();
}

// namespace prompt_templates

#endif
