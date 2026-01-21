package com.example.infercore.inference

import com.example.infercore.inference.status.BackendStatus
import com.example.infercore.inference.status.NativeResponse

class InferenceEngine {
    companion object {
        init {
            System.loadLibrary("infercore")
        }

        const val BACKEND_LLAMA = 0
        const val BACKEND_SD = 1
    }

    fun loadBackend(path: String, backendId: Int): NativeResponse {
        val statusCode = loadBackendNative(path, backendId)
        return BackendStatus.fromCode(statusCode)
    }

    private external fun loadBackendNative(path: String, backendId: Int): Int
}