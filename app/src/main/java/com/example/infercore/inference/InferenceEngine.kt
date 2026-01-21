package com.example.infercore.inference

class InferenceEngine {
    companion object {
        init {
            System.loadLibrary("infercore")
        }

        const val BACKEND_LLAMA = 0
        const val BACKEND_SD = 1
    }

    external  fun loadBackendNative(path: String, backendId: Int): Boolean
}