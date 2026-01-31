//
// Created by sundaram on 1/21/26.
//

#ifndef BACKEND_STATUS_H
#define BACKEND_STATUS_H

enum class BackendStatus {
    OK = 0,
    ERROR_FILE_NOT_FOUND = 1,
    ERROR_MODEL_LOAD_FAILED = 2,
    ERROR_CONTEXT_CREATION_FAILED = 3,
    ERROR_UNKNOWN [[maybe_unused]] = 99
};

#endif // BACKEND_STATUS_H
