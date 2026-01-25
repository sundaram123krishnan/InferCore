package com.example.infercore.inference

import com.example.infercore.inference.status.BackendStatus
import com.example.infercore.inference.status.NativeResponse

class InferenceEngine {

    fun interface GenerateCallback {
        fun onToken(token: String)
    }

    companion object {
        init {
            System.loadLibrary("infercore")
        }

        const val BACKEND_LLAMA = 0
        const val BACKEND_SD = 1 // TODO
    }

    fun loadBackend(path: String, backendId: Int): NativeResponse {
        val statusCode = loadBackendNative(path, backendId)
        return BackendStatus.fromCode(statusCode)
    }

    fun generate(
        prompt: String,
        tokenCallback: (String) -> Unit,
    ) {
        val listener = GenerateCallback { token -> tokenCallback(token) }
        generateResponseNative(prompt, listener);
    }

    fun formatChatTemplate(roles: Array<String>, contents: Array<String>): String {
        return formatChatTemplateNative(roles, contents)
    }

    private external fun loadBackendNative(path: String, backendId: Int): Int

    private external fun generateResponseNative(prompt: String, callback: GenerateCallback)

    private external fun formatChatTemplateNative(
        roles: Array<String>, contents: Array<String>
    ): String
}
