#include "embedding_engine.h"

#include "common.h"

#include <android/log.h>
#include <algorithm>
#include <cmath>
#include <utility>

namespace {
constexpr const char* kTag = "InferCoreEmbed";
#define EMB_LOGE(...) __android_log_print(ANDROID_LOG_ERROR, kTag, __VA_ARGS__)
#define EMB_LOGI(...) __android_log_print(ANDROID_LOG_INFO, kTag, __VA_ARGS__)

// Take the first dst_dim components (Matryoshka truncation) then L2-normalise,
// so a plain dot product between two outputs is their cosine similarity.
void normalize_truncated(const float* src, int dst_dim, float* dst) {
    double sum_sq = 0.0;
    for (int i = 0; i < dst_dim; ++i) {
        sum_sq += static_cast<double>(src[i]) * src[i];
    }
    const float inv_norm = sum_sq > 0.0 ? static_cast<float>(1.0 / std::sqrt(sum_sq)) : 0.0f;
    for (int i = 0; i < dst_dim; ++i) {
        dst[i] = src[i] * inv_norm;
    }
}
} // namespace


embedding_engine::embedding_engine(config cfg) : cfg_(std::move(cfg)) {}

embedding_engine::~embedding_engine() = default;

int embedding_engine::dim() const noexcept {
    if (native_dim_ <= 0) {
        return cfg_.output_dim > 0 ? cfg_.output_dim : 0;
    }
    return cfg_.output_dim > 0 ? std::min(cfg_.output_dim, native_dim_) : native_dim_;
}

backend_status embedding_engine::load_model() {
    std::lock_guard<std::mutex> lock(mutex_);

    llama_model_params mparams = llama_model_default_params();
    mparams.load_mode = LLAMA_LOAD_MODE_MMAP;

    model_ = llama_model_ptr{llama_model_load_from_file(cfg_.model_path.c_str(), mparams)};
    if (!model_) {
        EMB_LOGE("failed to load embedding model: %s", cfg_.model_path.c_str());
        return backend_status::ERROR_MODEL_LOAD_FAILED;
    }

    native_dim_ = llama_model_n_embd(model_.get());
    if (native_dim_ <= 0) {
        model_.reset();
        return backend_status::ERROR_INVALID_MODEL_FORMAT;
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = static_cast<uint32_t>(cfg_.n_ctx);
    cparams.n_batch = static_cast<uint32_t>(cfg_.n_batch);
    cparams.n_ubatch = static_cast<uint32_t>(cfg_.n_ubatch);
    cparams.n_seq_max = static_cast<uint32_t>(cfg_.n_seq_max);
    cparams.n_threads = cfg_.n_threads;
    cparams.n_threads_batch = cfg_.n_threads;
    cparams.embeddings = true;
    cparams.pooling_type = LLAMA_POOLING_TYPE_MEAN; // EmbeddingGemma pools by mean
    cparams.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_DISABLED;
    cparams.no_perf = true;
    cparams.op_offload = false;
    cparams.offload_kqv = false;

    ctx_ = llama_context_ptr{llama_init_from_model(model_.get(), cparams)};
    if (!ctx_) {
        model_.reset();
        return backend_status::ERROR_CONTEXT_CREATION_FAILED;
    }

    llama_set_embeddings(ctx_.get(), true);
    ready_.store(true, std::memory_order_release);
    EMB_LOGI("embedding model ready: n_embd=%d, effective_dim=%d", native_dim_, dim());
    return backend_status::OK;
}

std::vector<llama_token> embedding_engine::tokenize(const std::string& text) const {
    if (!ctx_) {
        return {};
    }
    return common_tokenize(ctx_.get(), text, /*add_special=*/true, /*parse_special=*/true);
}

backend_status embedding_engine::encode_group_locked(const std::vector<std::vector<llama_token>>& groups, int dim,
                                                     float* out_rows) {
    size_t total_tokens = 0;
    for (const auto& g : groups) {
        total_tokens += g.size();
    }
    if (total_tokens == 0) {
        std::fill(out_rows, out_rows + groups.size() * static_cast<size_t>(dim), 0.0f);
        return backend_status::OK;
    }

    llama_batch batch = llama_batch_init(static_cast<int32_t>(total_tokens), 0, static_cast<int32_t>(groups.size()));
    common_batch_clear(batch);
    for (size_t seq = 0; seq < groups.size(); ++seq) {
        const auto& tokens = groups[seq];
        for (size_t pos = 0; pos < tokens.size(); ++pos) {
            common_batch_add(batch, tokens[pos], static_cast<llama_pos>(pos),
                             {static_cast<llama_seq_id>(seq)}, /*logits=*/true);
        }
    }

    llama_memory_clear(llama_get_memory(ctx_.get()), /*data=*/true);
    const int32_t rc = llama_encode(ctx_.get(), batch);
    llama_batch_free(batch);
    if (rc != 0) {
        EMB_LOGE("llama_encode failed: %d", rc);
        return backend_status::ERROR_GENERATION_FAILED;
    }

    for (size_t seq = 0; seq < groups.size(); ++seq) {
        float* row = out_rows + seq * static_cast<size_t>(dim);
        const float* pooled = groups[seq].empty() ? nullptr
                                                  : llama_get_embeddings_seq(ctx_.get(), static_cast<llama_seq_id>(seq));
        if (pooled == nullptr) {
            std::fill(row, row + dim, 0.0f);
        } else {
            normalize_truncated(pooled, dim, row);
        }
    }
    return backend_status::OK;
}

backend_status embedding_engine::embed(const std::vector<std::string>& texts, const std::string& task_prefix,
                                       std::vector<float>& out) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (!ready_.load(std::memory_order_acquire) || !ctx_) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    const int d = dim();
    if (d <= 0) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }

    out.assign(texts.size() * static_cast<size_t>(d), 0.0f);
    if (texts.empty()) {
        return backend_status::OK;
    }

    const int max_tokens_per_seq = std::max(8, cfg_.n_ctx - 4);

    std::vector<std::vector<llama_token>> group;
    group.reserve(static_cast<size_t>(cfg_.n_seq_max));
    int group_tokens = 0;
    size_t group_base = 0;

    for (size_t i = 0; i < texts.size(); ++i) {
        std::vector<llama_token> tokens = tokenize(task_prefix + texts[i]);
        if (static_cast<int>(tokens.size()) > max_tokens_per_seq) {
            tokens.resize(max_tokens_per_seq);
        }
        if (tokens.empty()) {
            tokens.push_back(0);
        }

        const bool group_full = static_cast<int>(group.size()) >= cfg_.n_seq_max ||
                                (!group.empty() && group_tokens + static_cast<int>(tokens.size()) > cfg_.n_batch);
        if (group_full) {
            const backend_status st = encode_group_locked(group, d, out.data() + group_base * static_cast<size_t>(d));
            if (st != backend_status::OK) {
                return st;
            }
            group.clear();
            group_tokens = 0;
            group_base = i;
        }

        group_tokens += static_cast<int>(tokens.size());
        group.push_back(std::move(tokens));
    }

    return encode_group_locked(group, d, out.data() + group_base * static_cast<size_t>(d));
}
