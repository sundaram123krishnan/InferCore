#include "kv_cache.h"

#include <algorithm>
#include <android/log.h>
#include "llama_raii.h"


constexpr int kContextHeadroom = 8;


backend_status kv_cache::init(llama_context *ctx, const int batch_capacity) {
    ctx_ = ctx;
    batch_capacity_ = std::max(1, batch_capacity);
    batch_ = llama_batch_owner{llama_batch_init(batch_capacity_, 0, 1)};
    if (!batch_.b.token) {
        return backend_status::ERROR_CONTEXT_CREATION_FAILED;
    }
    return backend_status::OK;
}

backend_status kv_cache::append(const std::vector<llama_token> &tokens,
                                const bool compute_last_logits) {
    if (!ctx_ || !batch_.b.token) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    if (tokens.empty()) {
        return backend_status::OK;
    }

    const int n = static_cast<int>(tokens.size());

    for (int i = 0; i < n; i += batch_capacity_) {
        const int n_eval = std::min(batch_capacity_, n - i);
        const bool is_last_batch = (i + n_eval) == n;

        batch_.b.n_tokens = n_eval;
        for (int j = 0; j < n_eval; ++j) {
            const bool is_last_token = is_last_batch && (j == n_eval - 1);
            batch_.b.token[j] = tokens[i + j];
            batch_.b.pos[j] = current_pos_ + i + j;
            batch_.b.n_seq_id[j] = 1;
            batch_.b.seq_id[j][0] = 0;
            batch_.b.logits[j] = compute_last_logits && is_last_token;
        }

        if (llama_decode(ctx_, batch_.b) != 0) {
            return backend_status::ERROR_PREFILL_FAILED;
        }
    }

    current_pos_ += n;
    return backend_status::OK;
}

void kv_cache::clear() {
    current_pos_ = 0;
    if (!ctx_) {
        return;
    }
    llama_memory_t mem = llama_get_memory(ctx_);
    if (mem) {
        llama_memory_clear(mem, /*data=*/false);
    }
}

void kv_cache::set_pos(const int pos) noexcept {
    current_pos_ = std::max(0, pos);
}

int kv_cache::context_budget() const noexcept {
    if (!ctx_) {
        return 0;
    }
    const int n_ctx = static_cast<int>(llama_n_ctx(ctx_));
    return std::max(0, n_ctx - kContextHeadroom - current_pos_);
}

bool kv_cache::can_fit(const int incoming) const noexcept {
    return incoming <= context_budget();
}

backend_status kv_cache::truncate_to(const int pos) {
    if (!ctx_ || pos < 0 || pos > current_pos_) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    if (pos == current_pos_) {
        return backend_status::OK; // nothing to do
    }

    llama_memory_t mem = llama_get_memory(ctx_);
    if (mem) {
        llama_memory_seq_rm(mem, 0, pos, -1);
    }
    current_pos_ = pos;
    return backend_status::OK;
}

kv_cache::transaction kv_cache::begin_transaction() noexcept {
    return transaction{*this};
}


kv_cache::transaction::transaction(kv_cache &kv) noexcept
    : kv_(&kv), saved_pos_(kv.current_pos_), committed_(false) {}

kv_cache::transaction::~transaction() noexcept {
    if (kv_ && !committed_) {
        (void) kv_->truncate_to(saved_pos_);
    }
}

void kv_cache::transaction::commit() noexcept {
    committed_ = true;
}

kv_cache::transaction::transaction(transaction &&other) noexcept
    : kv_(other.kv_), saved_pos_(other.saved_pos_), committed_(other.committed_) {
    other.kv_ = nullptr;
}

backend_status kv_cache::transaction::truncate_after(const int offset) noexcept {
    if (!kv_ || offset < 0) {
        return backend_status::ERROR_NOT_INITIALIZED;
    }
    return kv_->truncate_to(saved_pos_ + offset);
}
