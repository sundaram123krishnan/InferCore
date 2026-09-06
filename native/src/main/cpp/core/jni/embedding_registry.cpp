#include "embedding_registry.h"

#include <mutex>

namespace embedding_registry {

namespace {
std::mutex g_mutex;
std::shared_ptr<embedding_engine> g_engine;
} // namespace

std::shared_ptr<embedding_engine> set(std::shared_ptr<embedding_engine> engine) {
    std::shared_ptr<embedding_engine> prior;
    {
        std::lock_guard<std::mutex> lock(g_mutex);
        prior = std::move(g_engine);
        g_engine = std::move(engine);
    }
    // `prior` destructs here, outside the lock.
    return get();
}

std::shared_ptr<embedding_engine> get() {
    std::lock_guard<std::mutex> lock(g_mutex);
    return g_engine;
}

std::shared_ptr<embedding_engine> reset() {
    std::shared_ptr<embedding_engine> prior;
    {
        std::lock_guard<std::mutex> lock(g_mutex);
        prior = std::move(g_engine);
    }
    return prior;
}

} // namespace embedding_registry
