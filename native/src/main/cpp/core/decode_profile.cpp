#include "decode_profile.h"

#include "utils/string_utils.h"

#include "common.h"

decode_profile decode_profile::build(const common_chat_params& params, const std::vector<std::string>& tool_triggers,
                                     const llama_vocab* vocab) {
    decode_profile profile;

    const auto to_id_set = [vocab](const std::vector<std::string>& literals, std::unordered_set<llama_token>& out) {
        for (const auto& literal : literals) {
            const auto ids = common_tokenize(vocab, literal, false, true);
            if (ids.size() == 1) {
                out.insert(ids[0]);
            }
        }
    };
    to_id_set(params.preserved_tokens, profile.preserved_ids);
    to_id_set(params.additional_stops, profile.stop_ids);

    if (!params.thinking_start_tag.empty() && !params.thinking_end_tags.empty()) {
        // segment_def only tracks one close marker; models are expected to emit the first configured tag.
        profile.segments.push_back(
            {params.thinking_start_tag, params.thinking_end_tags.front(), segment_sink::reasoning});
        if (utils::ends_with_ignoring_trailing_ws(params.prompt, params.thinking_start_tag)) {
            profile.initial_sink = segment_sink::reasoning;
        }
    }
    for (const auto& trigger : tool_triggers) {
        const std::string_view marker = utils::trim_trailing_ws(trigger);
        if (!marker.empty()) {
            profile.segments.push_back({std::string(marker), {}, segment_sink::tool_call});
        }
    }
    return profile;
}
