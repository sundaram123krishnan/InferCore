package com.example.infercore.domain.model

interface ModelDownloader {
    suspend fun download(request: ModelDownloadRequest): DataResult<ModelDownloadTicket>
}
