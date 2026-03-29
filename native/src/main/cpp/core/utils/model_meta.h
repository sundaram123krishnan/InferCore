#ifndef INFERCORE_MODEL_META_H
#define INFERCORE_MODEL_META_H

#include <string>
#include <cstddef>

struct llama_model;

namespace utils {
    std::string ReadMetaValue(const llama_model *model, const char *key, size_t buf_size = 512);
    bool IsQwen35ModelByFingerprint(const llama_model *model);
}

#endif
