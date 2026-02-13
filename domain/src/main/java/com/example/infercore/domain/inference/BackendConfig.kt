package com.example.infercore.domain.inference

data class BackendConfig(
    val modelPath: String,
    val backendType: BackendType
)
