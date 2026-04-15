package com.example.infercore.nativebridge.status

enum class NativeStatus(override val code: Int, override val message: String) : NativeResponse {

    OK(0, "Success"),
    ERROR_FILE_NOT_FOUND(1, "File not found at the specified path."),
    ERROR_MODEL_LOAD_FAILED(2, "Model file is corrupted or format is unsupported."),
    ERROR_CONTEXT_CREATION_FAILED(3, "Failed to create context. Likely Out Of Memory (RAM)."),
    ERROR_BACKEND_INIT_FAILED(4, "Hardware backend failed to initialize."),
    ERROR_NOT_INITIALIZED(5, "Backend is not initialized."),
    ERROR_SYSTEM_PREFILL_FAILED(6, "Failed to prefill system prompt."),
    ERROR_CONTEXT_OVERFLOW(7, "Context overflow."),
    ERROR_PREFILL_FAILED(8, "Prompt prefill failed."),
    ERROR_SAMPLER_NOT_INITIALIZED(9, "Sampler is not initialized."),
    ERROR_GENERATION_FAILED(10, "Token generation failed."),
    ERROR_UNSUPPORTED_BACKEND(11, "Backend is not supported in this build."),
    ERROR_CANCELLED(12, "Generation was cancelled."),
    ERROR_BUSY(13, "Engine is still loading or prefilling."),
    ERROR_INVALID_MODEL_FORMAT(14, "Model file must have a .gguf extension."),
    ERROR_SAVE_SESSION_FAILED(15, "Failed to save session state to disk."),
    ERROR_LOAD_SESSION_FAILED(16, "Failed to load session state from disk."),
    ERROR_JNI_EXCEPTION(17, "An unexpected exception occurred at the JNI boundary."),
    ERROR_UNKNOWN(99, "An unknown internal error occurred.");

    companion object {
        fun fromCode(code: Int): NativeStatus {
            return entries.find { it.code == code } ?: ERROR_UNKNOWN
        }
    }
}
