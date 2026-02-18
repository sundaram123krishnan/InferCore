package com.example.infercore.domain.inference

data class BackendConfig(
    val modelPath: String,
    val backendType: BackendType,
    // default mode is chat
    val inferenceMode: InferenceMode = InferenceMode.CHAT
)
