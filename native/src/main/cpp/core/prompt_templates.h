#ifndef INFERCORE_PROMPT_TEMPLATES_H
#define INFERCORE_PROMPT_TEMPLATES_H

#include "chat.h"
#include <vector>

struct llama_model;
enum class InferenceMode;

namespace prompt_templates {
bool IsQwen35Model(const llama_model* model);
const char* DefaultSystemPrompt();
const char* FunctionGemmaDeveloperPrompt();
const char* FunctionGemmaToolCallingTemplate();
const char* Qwen35ChatTemplate();
const char* ModelSpecificChatTemplate(const llama_model* model, InferenceMode inference_mode);
const std::vector<common_chat_tool>& ToolCallingTools();
} // namespace prompt_templates

// namespace prompt_templates

#endif
