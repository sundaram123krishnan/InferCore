#include "engine_registry.h"

#include <mutex>

namespace engine_registry {

namespace {
std::mutex                  g_mutex;
std::shared_ptr<llm_engine> g_engine;
} // namespace

std::shared_ptr<llm_engine> set(std::shared_ptr<llm_engine> engine) {
    std::shared_ptr<llm_engine> prior;
    {
        std::lock_guard<std::mutex> lock(g_mutex);
        prior    = std::move(g_engine);
        g_engine = std::move(engine);
    }
    // `prior` destructs here, outside the lock.
    return get();
}

std::shared_ptr<llm_engine> get() {
    std::lock_guard<std::mutex> lock(g_mutex);
    return g_engine;
}

std::shared_ptr<llm_engine> reset() {
    std::shared_ptr<llm_engine> prior;
    {
        std::lock_guard<std::mutex> lock(g_mutex);
        prior = std::move(g_engine);
    }
    return prior;
}

} // namespace engine_registry
