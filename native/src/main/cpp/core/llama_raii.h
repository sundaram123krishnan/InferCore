#ifndef INFERCORE_LLAMA_RAII_H
#define INFERCORE_LLAMA_RAII_H

#include "ggml.h"
#include "llama.h"
#include "sampling.h"
#include <memory>
#include <type_traits>

/*
 * generic delemeter parametrized for free functions
 */
template <auto FreeFn> struct c_deleter {
    template <typename T> void operator()(T* p) const noexcept {
        if (p)
            FreeFn(p);
    }
};

using ggml_threadpool_ptr = std::unique_ptr<std::remove_pointer_t<ggml_threadpool_t>, c_deleter<ggml_threadpool_free>>;

struct llama_batch_owner {
    llama_batch b{};

    llama_batch_owner() = default;

    explicit llama_batch_owner(llama_batch batch) noexcept : b(batch) {}

    ~llama_batch_owner() noexcept {
        if (b.token)
            llama_batch_free(b);
    }

    llama_batch_owner(const llama_batch_owner&) = delete;

    llama_batch_owner& operator=(const llama_batch_owner&) = delete;

    llama_batch_owner(llama_batch_owner&& other) noexcept : b(other.b) { other.b = {}; }

    llama_batch_owner& operator=(llama_batch_owner&& other) noexcept {
        if (this != &other) {
            if (b.token)
                llama_batch_free(b);
            b = other.b;
            other.b = {};
        }
        return *this;
    }
};

#endif // INFERCORE_LLAMA_RAII_H
