//
// Created by sundaram on 1/24/26.
//

#include "tokenizer.h"
#include "llama.h"

namespace infercore {
    Tokenizer::Tokenizer(const llama_model *model) : model_(model) {
        vocab_ = llama_model_get_vocab(model);
        add_bos_ = true;
    }

    std::vector<llama_token> Tokenizer::Encode(const std::string &text) {
        int n_tokens = text.length() + (add_bos_ ? 1 : 0);
        std::vector<llama_token> tokens(n_tokens + 1);
        int n = llama_tokenize(vocab_, text.c_str(), text.length(), tokens.data(), tokens.size(),
                               add_bos_, true);
        if (n < 0) {
            tokens.resize(-n);
            n = llama_tokenize(vocab_, text.c_str(), text.length(), tokens.data(), tokens.size(),
                               add_bos_, true);
        } else {
            tokens.resize(n);
        }
        return tokens;
    }

    std::string Tokenizer::Decode(llama_token token) {
        char buf[256];
        int n = llama_token_to_piece(vocab_, token, buf, sizeof(buf), 0, true);
        if (n < 0) return "";
        return {buf, static_cast<size_t>(n)};
    }

    bool Tokenizer::IsStopToken(llama_token token, const std::string &piece) {
        if (llama_vocab_is_eog(vocab_, token)) return true;
        return false;
    }

}
