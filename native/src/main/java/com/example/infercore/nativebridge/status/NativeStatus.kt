package com.example.infercore.nativebridge.status

enum class NativeStatus(override val code: Int, override val message: String) : NativeResponse {

    OK(0, "Success"),
    ERROR_FILE_NOT_FOUND(1, "File not found at the specified path."),
    ERROR_FILE_TYPE_NOT_FOUND(2, "Model file extension is not recognised."),
    ERROR_INVALID_MODEL_FORMAT(3, "Model file must have a .gguf extension."),
    ERROR_MODEL_LOAD_FAILED(4, "Model file is corrupted or format is unsupported."),
    ERROR_BACKEND_INIT_FAILED(5, "Hardware backend failed to initialize."),
    ERROR_CONTEXT_CREATION_FAILED(6, "Failed to create context. Likely Out Of Memory (RAM)."),
    ERROR_THREADPOOLS_CREATION_FAILED(7, "Failed to create native thread pools."),
    ERROR_SAMPLER_NOT_INITIALIZED(8, "Sampler is not initialized."),
    ERROR_SYSTEM_PREFILL_FAILED(9, "Failed to prefill system prompt."),
    ERROR_PREFILL_FAILED(10, "Prompt prefill failed."),
    ERROR_GENERATION_FAILED(11, "Token generation failed."),
    ERROR_CONTEXT_OVERFLOW(12, "Context overflow."),
    ERROR_CANCELLED(13, "Generation was cancelled."),
    ERROR_SAVE_SESSION_FAILED(14, "Failed to save session state to disk."),
    ERROR_LOAD_SESSION_FAILED(15, "Failed to load session state from disk."),
    ERROR_NOT_INITIALIZED(16, "Backend is not initialized."),
    ERROR_BUSY(17, "Engine is still loading or prefilling."),
    ERROR_UNSUPPORTED_BACKEND(18, "Backend is not supported in this build."),
    ERROR_JNI_EXCEPTION(19, "An unexpected exception occurred at the JNI boundary."),
    ERROR_UNKNOWN(20, "An unknown internal error occurred."),
    ERROR_VISION_NOT_SUPPORTED(21, "The loaded model does not support image input."),
    ERROR_IMAGE_LOAD_FAILED(22, "Failed to decode the attached image.");

    companion object {
        fun fromCode(code: Int): NativeStatus {
            return entries.find { it.code == code } ?: ERROR_UNKNOWN
        }
    }
}
