#include "model_meta.h"
#include "string_utils.h"
#include "llama.h"
#include <vector>
#include <string>

namespace utils {
    std::string ReadMetaValue(const llama_model *model, const char *key, const size_t buf_size) {
        if (!model || !key) {
            return {};
        }

        std::vector<char> buf(buf_size, '\0');
        const int32_t n = llama_model_meta_val_str(model, key, buf.data(), buf.size());
        if (n <= 0) {
            return {};
        }
        return {buf.data()};
    }

    bool IsQwen35ModelByFingerprint(const llama_model *model) {
        if (!model) {
            return false;
        }

        char desc_buf[512] = {0};
        (void) llama_model_desc(model, desc_buf, sizeof(desc_buf));

        std::string fingerprint;
        fingerprint.reserve(2048);
        fingerprint.append(desc_buf);
        fingerprint.push_back(' ');
        fingerprint.append(ReadMetaValue(model, "general.name"));
        fingerprint.push_back(' ');
        fingerprint.append(ReadMetaValue(model, "general.basename"));
        fingerprint.push_back(' ');
        fingerprint.append(ReadMetaValue(model, "general.finetune"));
        fingerprint.push_back(' ');
        fingerprint.append(ReadMetaValue(model, "tokenizer.ggml.model"));

        const std::string lower = ToLowerAscii(std::move(fingerprint));
        const bool has_qwen = lower.find("qwen") != std::string::npos;
        const bool has_35 = lower.find("qwen3.5") != std::string::npos ||
                            lower.find("qwen35") != std::string::npos ||
                            lower.find("qwen-3.5") != std::string::npos ||
                            lower.find("qwen_3.5") != std::string::npos;
        return has_qwen && has_35;
    }
}
