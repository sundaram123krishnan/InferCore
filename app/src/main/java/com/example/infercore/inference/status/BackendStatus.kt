package com.example.infercore.inference.status

enum class BackendStatus(
    override val code: Int,
    override val message: String
) : NativeResponse {

    OK(0, "Success"),
    ERROR_FILE_NOT_FOUND(1, "File not found at the specified path."),
    ERROR_MODEL_LOAD_FAILED(2, "Model file is corrupted or format is unsupported."),
    ERROR_CONTEXT_CREATION_FAILED(3, "Failed to create context. Likely Out Of Memory (RAM)."),
    ERROR_BACKEND_INIT_FAILED(4, "Hardware Backend (Vulkan/CPU) failed to initialize."),
    WARN_ALREADY_LOADED(5, "Model is already loaded."),
    ERROR_UNKNOWN(99, "An unknown internal error occurred.");

    companion object {
        fun fromCode(code: Int): BackendStatus {
            return entries.find { it.code == code } ?: ERROR_UNKNOWN
        }
    }
}