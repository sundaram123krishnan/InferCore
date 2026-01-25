//
// Created by sundaram on 1/24/26.
//

#ifndef INFERCORE_LLM_SESSION_H
#define INFERCORE_LLM_SESSION_H


#include <vector>
#include "llama.h"

namespace infercore {
    class LlmSession {
    public:
        LlmSession();

        void Reset(struct llama_context *ctx);

        void Append(llama_token id);

        void Append(const std::vector<llama_token> &tokens);

        // takes full prompt tokens, returns only the new tokens that are needed to be processed
        // to support subqueries
        std::vector<llama_token>
        ProcessDiff(struct llama_context *ctx, const std::vector<llama_token> &full_prompt);

        int GetPastCount() const;

    private:
        std::vector<llama_token> history_tokens_;
        int n_past_ = 0;
    };

}
#endif //INFERCORE_LLM_SESSION_H
