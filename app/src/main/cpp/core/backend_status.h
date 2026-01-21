//
// Created by sundaram on 1/21/26.
//

#ifndef BACKEND_STATUS_H
#define BACKEND_STATUS_H

enum class BackendStatus {
    OK = 0,
    ERROR_FILE_NOT_FOUND = 1,
    ERROR_MODEL_LOAD_FAILED = 2, // corrupted file or parsing error
    ERROR_CONTEXT_CREATION_FAILED = 3, // usually when out of RAM
    ERROR_BACKEND_INIT_FAILED = 4, // gpu driver issue
    ERROR_UNKNOWN [[maybe_unused]] = 99 // is it needed??
};

#endif // BACKEND_STATUS_H
