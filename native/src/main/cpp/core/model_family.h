#ifndef INFERCORE_MODEL_FAMILY_H
#define INFERCORE_MODEL_FAMILY_H

#include "llama.h"

#include <initializer_list>
#include <string_view>

// The struct that handles special case for models that have addon's to CHATML or doesn't follow
// traditional model transformer mechanism
struct model_family {
    std::string_view architecture;
    std::string_view chat_template_override;
    std::initializer_list<std::string_view> extra_stop_literals;
    /* NOTE: For hybrid SSM models like Qwen 3.5 needs special handling for rolling back the KV
     * cache (can't rollback the previous state), for now we have no provisions for handling the rolling back of the KV
     * with partial tokens entry, the llama.cpp sever does this through checkpoints
     */
    bool supports_kv_rollback = true;
};

const model_family& resolve_family(const llama_model* model);

#endif // INFERCORE_MODEL_FAMILY_H
