#include "llm_session.h"
#include "llama.h"
#include <algorithm>

namespace infercore {

    LlmSession::LlmSession() : n_past_(0) {}

    void LlmSession::Reset(struct llama_context *ctx) {
        history_tokens_.clear();
        n_past_ = 0;
        if (ctx) {
            llama_memory_t mem = llama_get_memory(ctx);
            if (mem) llama_memory_clear(mem, true);
        }
    }

    // only process the new tokens, not the entire prompt, history is stored in kv cache
    std::vector<llama_token> LlmSession::ProcessDiff(struct llama_context *ctx, const std::vector<llama_token> &full_prompt) {
        size_t common_len = 0;
        size_t min_len = std::min(full_prompt.size(), history_tokens_.size());

        for (size_t i = 0; i < min_len; i++) {
            if (full_prompt[i] == history_tokens_[i]) {
                common_len++;
            } else {
                break;
            }
        }

        if (common_len < n_past_) {
            llama_memory_t mem = llama_get_memory(ctx);
            if (llama_memory_seq_rm(mem, 0, (llama_pos) common_len, -1)) {
                n_past_ = (int32_t) common_len;
                history_tokens_.resize(common_len);
            } else {
                llama_memory_clear(mem, false);
                common_len = 0;
                n_past_ = 0;
                history_tokens_.clear();
            }
        }

        std::vector<llama_token> diff;
        if (common_len < full_prompt.size()) {
            diff.insert(diff.end(), full_prompt.begin() + common_len, full_prompt.end());
        }
        return diff;
    }

    void LlmSession::Append(llama_token id) {
        history_tokens_.push_back(id);
        n_past_++;
    }

    void LlmSession::Append(const std::vector<llama_token> &tokens) {
        if (tokens.empty()) return;
        history_tokens_.insert(history_tokens_.end(), tokens.begin(), tokens.end());
        n_past_ += tokens.size();
    }

    int LlmSession::GetPastCount() const {
        return n_past_;
    }
}
