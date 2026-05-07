#include "engine_state_utils.h"

namespace utils {
    bool try_cancel_from(std::atomic<engine_state> &state, engine_state expected) noexcept {
        return state.compare_exchange_strong(expected, engine_state::CANCELLED,
                                             std::memory_order_relaxed,
                                             std::memory_order_relaxed);
    }
} // namespace utils
