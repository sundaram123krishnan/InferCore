#ifndef INFERCORE_EMBEDDING_ENGINE_H
#define INFERCORE_EMBEDDING_ENGINE_H

#include "backend_status.h"
#include "llama-cpp.h"
#include "llama.h"

#include <atomic>
#include <mutex>
#include <string>
#include <vector>

/*
 * A minimal second engine that mirrors llm_engine but runs the encoder path
 * (llama_encode + sequence pooling) instead of the decode loop. Kept separate
 * so the chat model and the embedding model (EmbeddingGemma-300M, <200 MB) can
 * be resident at the same time and retrieval never contends the generation lock.
 *
 * snake_case per the codebase convention.
 */
class embedding_engine {
  public:
    struct config {
        std::string model_path;
        int n_ctx = 2048;      // EmbeddingGemma max sequence length
        int n_batch = 2048;    // tokens per llama_encode
        int n_ubatch = 2048;
        int n_threads = 4;     // encode is compute-bound; more threads help here (unlike decode)
        int n_seq_max = 32;    // sequences pooled per encode call
        int output_dim = 256;  // Matryoshka truncation target; <= 0 keeps the native dimension
    };

    explicit embedding_engine(config cfg);
    ~embedding_engine();

    embedding_engine(const embedding_engine&) = delete;
    embedding_engine& operator=(const embedding_engine&) = delete;

    backend_status load_model();

    /*
     * Embed every string in `texts`, prefixed with `task_prefix` (the model's
     * retrieval task instruction). Writes `texts.size()` row-major vectors of
     * `dim()` floats each into `out`, L2-normalised. Thread-safe.
     */
    backend_status embed(const std::vector<std::string>& texts, const std::string& task_prefix,
                         std::vector<float>& out);

    int dim() const noexcept;                                  // effective (possibly truncated) dimension
    int native_dim() const noexcept { return native_dim_; }    // model n_embd
    bool ready() const noexcept { return ready_.load(std::memory_order_acquire); }

  private:
    config cfg_;
    llama_model_ptr model_;
    llama_context_ptr ctx_;
    std::mutex mutex_;
    int native_dim_ = 0;
    std::atomic<bool> ready_{false};

    std::vector<llama_token> tokenize(const std::string& text) const;
    backend_status encode_group_locked(const std::vector<std::vector<llama_token>>& groups, int dim,
                                       float* out_rows);
};

#endif // INFERCORE_EMBEDDING_ENGINE_H
