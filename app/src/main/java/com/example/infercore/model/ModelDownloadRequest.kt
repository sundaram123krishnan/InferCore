package com.example.infercore.model

data class ModelDownloadRequest(
    val modelId: String,
    val downloadUrl: String,
    val destinationPath: String
)
