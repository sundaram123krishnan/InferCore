#ifndef INFERCORE_MODEL_META_H
#define INFERCORE_MODEL_META_H

#include <cstddef>
#include <string>

struct llama_model;

namespace utils {
std::string ReadMetaValue(const llama_model* model, const char* key, size_t buf_size = 512);
bool IsQwen35ModelByFingerprint(const llama_model* model);
} // namespace utils

#endif
