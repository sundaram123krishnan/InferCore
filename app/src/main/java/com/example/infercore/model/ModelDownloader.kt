package com.example.infercore.model

interface ModelDownloader {
    suspend fun download(request: ModelDownloadRequest): ModelResult<Long>

    companion object {
        val Noop = object : ModelDownloader {
            override suspend fun download(request: ModelDownloadRequest): ModelResult<Long> {
                return ModelResult.Failure(
                    ModelError.InvalidResponse("Downloader is not configured.")
                )
            }
        }
    }
}
