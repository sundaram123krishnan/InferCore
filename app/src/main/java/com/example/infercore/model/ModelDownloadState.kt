package com.example.infercore.model

sealed class ModelDownloadState {
    data object Idle : ModelDownloadState()
    data class Downloading(val downloadId: Long) : ModelDownloadState()
    data class Completed(val filePath: String) : ModelDownloadState()
    data class Failed(val message: String) : ModelDownloadState()
}
