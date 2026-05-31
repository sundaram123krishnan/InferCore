package com.example.infercore.domain.model

data class ModelInfo(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long? = null,
    val sourceType: ModelSourceType? = null,
    val downloadUrl: String? = null,
    val quantization: String? = null,
    val localPath: String? = null,
    val providerIconUrl: String? = null,
)
