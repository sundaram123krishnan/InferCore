#ifndef INFERCORE_DECODE_PROFILE_H
#define INFERCORE_DECODE_PROFILE_H

#include "chat.h"
#include "llama.h"
#include "stream_router.h"

#include <string>
#include <unordered_set>
#include <vector>

struct decode_profile {
    std::vector<segment_def> segments;
    segment_sink initial_sink = segment_sink::content;
    std::unordered_set<llama_token> preserved_ids;
    std::unordered_set<llama_token> stop_ids;

    static decode_profile build(const common_chat_params& params,
                                const std::vector<std::string>& tool_triggers,
                                const llama_vocab* vocab);
};

#endif // INFERCORE_DECODE_PROFILE_H
