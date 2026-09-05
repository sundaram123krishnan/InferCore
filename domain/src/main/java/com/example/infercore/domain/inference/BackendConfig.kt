package com.example.infercore.domain.inference

data class BackendConfig(
    val modelPath: String,
    val backendType: BackendType,
    val enableDraftPrefill: Boolean = true,
    val systemSessionCachePath: String? = null,
    val toolsJson: String? = null,
    val projectorPath: String? = null,
)
