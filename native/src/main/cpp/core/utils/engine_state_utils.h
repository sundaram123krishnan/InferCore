#ifndef INFERCORE_ENGINE_STATE_UTILS_H
#define INFERCORE_ENGINE_STATE_UTILS_H

#include "../llm_engine.h"

#include <atomic>

namespace utils {

    [[nodiscard]] bool
    try_cancel_from(std::atomic<engine_state> &state, engine_state expected) noexcept;

} // namespace utils

#endif // INFERCORE_ENGINE_STATE_UTILS_H
