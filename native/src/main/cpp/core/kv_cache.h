#ifndef INFERCORE_KV_CACHE_H
#define INFERCORE_KV_CACHE_H

#include "backend_status.h"
#include "llama.h"
#include "llama_raii.h"

#include <vector>

/*
 * The whole management of KV is being done by this class
 * I am using a transaction based approach to manage the KV whenever any failure happens or interrupt requests takes
 * place This is all performed by the transaction class, each chat call is tied with the lifetime of the transaction.
 * Any transaction is successful whenever it is commited, else rollback to previous position
 * */
class kv_cache {
  public:
    kv_cache() = default;

    backend_status init(llama_context* ctx, int batch_capacity);

    backend_status append(const std::vector<llama_token>& tokens, bool compute_last_logits);

    void clear();

    void set_pos(int pos) noexcept;

    int current_pos() const noexcept { return current_pos_; }

    backend_status truncate_to(int pos);

    int context_budget() const noexcept;

    bool can_fit(int incoming) const noexcept;

    class transaction;

    [[nodiscard]] transaction begin_transaction() noexcept;

  private:
    friend class transaction;

    llama_context* ctx_{nullptr};
    llama_batch_owner batch_;
    int batch_capacity_{0};
    int current_pos_{0};
};

class kv_cache::transaction {
  public:
    ~transaction() noexcept;

    void commit() noexcept;

    backend_status truncate_after(int offset) noexcept;

    transaction(const transaction&) = delete;

    transaction& operator=(const transaction&) = delete;

    transaction(transaction&&) noexcept;

    transaction& operator=(transaction&&) = delete;

  private:
    friend class kv_cache;

    explicit transaction(kv_cache& kv) noexcept;

    kv_cache* kv_;
    int saved_pos_;
    bool committed_;
};

#endif // INFERCORE_KV_CACHE_H
