#include "model_family.h"
#include "embedded_templates.h"

namespace {

inline const model_family qwen35_family{
        .architecture           = "qwen35",
        .chat_template_override = kQwen35ChatTemplate,
        .extra_stop_literals    = {},
        .supports_kv_rollback   = false,
};

inline const model_family gemma3_family{
        .architecture           = "gemma3",
        .chat_template_override = kFunctionGemmaToolCallingTemplate,
        .extra_stop_literals    = {
                "<end_of_turn>",
                "<end_function_call>",
                "<start_function_response>",
                "<end_function_response>",
        },
        .supports_kv_rollback   = true,
};

inline const model_family generic_family{};

inline const model_family *const known_families[] = {
        &qwen35_family,
        &gemma3_family,
};

} // namespace

const model_family &resolve_family(const llama_model *model) {
    if (!model) {
        return generic_family;
    }
    char buf[64] = {0};
    llama_model_meta_val_str(model, "general.architecture", buf, sizeof(buf));
    const std::string_view arch{buf};
    for (const auto *f: known_families) {
        if (f->architecture == arch) {
            return *f;
        }
    }
    return generic_family;
}



