#include "prompt_templates.h"
#include "embedded_templates.h"
#include "utils/model_meta.h"
#include "llm_engine.h"
#include <android/log.h>
#include <string>
#include <vector>

namespace {
    constexpr char kDefaultSystemPrompt[] = "You are a helpful AI assistant.";

    constexpr char kFunctionGemmaDeveloperPrompt[] =
            "You are a model that can do function calling with the following functions";
} // namespace

namespace prompt_templates {
    bool IsQwen35Model(const llama_model *model) {
        return utils::IsQwen35ModelByFingerprint(model);
    }

    const char *DefaultSystemPrompt() { return kDefaultSystemPrompt; }

    const char *FunctionGemmaDeveloperPrompt() { return kFunctionGemmaDeveloperPrompt; }

    const char *FunctionGemmaToolCallingTemplate() { return kFunctionGemmaToolCallingTemplate; }

    const char *Qwen35ChatTemplate() { return kQwen35ChatTemplate; }

    const char *
    ModelSpecificChatTemplate(const llama_model *model, const InferenceMode inference_mode) {
        char desc_buf[512] = {0};
        if (model) {
            (void) llama_model_desc(model, desc_buf, sizeof(desc_buf));
        }

        const bool is_qwen35 = IsQwen35Model(model);

        if (inference_mode == InferenceMode::TOOL_CALLING) {
            return FunctionGemmaToolCallingTemplate();
        }

        if (is_qwen35) {
            return Qwen35ChatTemplate();
        }
        return nullptr;
    }

    const std::vector<common_chat_tool> &ToolCallingTools() {
        static const std::vector<common_chat_tool> tools = {
                {
                        "turn_on_flashlight",
                        "Turns the device flashlight on",
                        R"({"type":"object","properties":{},"additionalProperties":false})"
                },
                {
                        "turn_off_flashlight",
                        "Turns the device flashlight off",
                        R"({"type":"object","properties":{},"additionalProperties":false})"
                },
                {
                        "create_contact",
                        "Creates a new contact with the provided information",
                        R"({
                "type":"object",
                "properties":{
                    "first_name":{"type":"string"},
                    "last_name":{"type":"string"},
                    "phone_number":{"type":"string"},
                    "email":{"type":"string"}
                },
                "required":["first_name", "phone_number"],
                "additionalProperties":false
            })"
                },
                {
                        "send_email",
                        "Sends an email to a recipient",
                        R"({
                "type":"object",
                "properties":{
                    "to":{"type":"string"},
                    "subject":{"type":"string"},
                    "body":{"type":"string"}
                },
                "required":["to", "subject"],
                "additionalProperties":false
            })"
                },
                {
                        "show_map",
                        "Displays a location, business, address, or city on the map",
                        R"({
                "type":"object",
                "properties":{
                    "query":{"type":"string"}
                },
                "required":["query"],
                "additionalProperties":false
            })"
                },
                {
                        "open_wifi_settings",
                        "Opens the Wi-Fi settings screen",
                        R"({"type":"object","properties":{},"additionalProperties":false})"
                },
                {
                        "create_calendar_event",
                        "Creates a calendar event with a title and ISO datetime",
                        R"({
                "type":"object",
                "properties":{
                    "title":{"type":"string"},
                    "datetime":{"type":"string", "description":"ISO format: YYYY-MM-DDTHH:MM:SS"}
                },
                "required":["title", "datetime"],
                "additionalProperties":false
            })"
                }
        };
        return tools;
    }
} // namespace prompt_templates
