#ifndef INFERCORE_CHAT_RESULT_H
#define INFERCORE_CHAT_RESULT_H

#include "backend_status.h"

#include <cstdint>

struct chat_stats {
    int      tokens_generated;
    double   tokens_per_second;       // pure generation rate (prefill excluded)
    int64_t  wall_time_us;            // total chat() duration
    int64_t  time_to_first_token_us;  // entry → first token emitted
};

struct chat_result {
    backend_status status;
    chat_stats     stats;
};

#endif // INFERCORE_CHAT_RESULT_H
