//
// Created by sundaram on 1/24/26.
//

#ifndef INFERCORE_TOKENIZER_H
#define INFERCORE_TOKENIZER_H

#include "llama.h"
#include <string>
#include <vector>

namespace infercore {

    class Tokenizer {
    public:
        explicit Tokenizer(const llama_model *model);

        std::vector<llama_token> Encode(const std::string &text);

        std::string Decode(llama_token token);

        bool IsStopToken(llama_token token, const std::string &piece);

    private:
        const llama_model *model_;
        const llama_vocab *vocab_;

        // keep default to true
        bool add_bos_ = true;

    };
}
#endif //INFERCORE_TOKENIZER_H
