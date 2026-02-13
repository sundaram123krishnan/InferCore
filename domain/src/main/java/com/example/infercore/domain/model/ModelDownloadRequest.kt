package com.example.infercore.domain.model

data class ModelDownloadRequest(
    val modelId: String,
    val downloadUrl: String,
    val destinationPath: String
)
