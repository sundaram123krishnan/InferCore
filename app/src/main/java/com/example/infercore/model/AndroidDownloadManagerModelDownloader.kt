package com.example.infercore.model

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import java.io.File

class AndroidDownloadManagerModelDownloader(
    private val context: Context
) : ModelDownloader {
    override suspend fun download(request: ModelDownloadRequest): ModelResult<Long> {
        return try {
            val file = File(request.destinationPath)
            file.parentFile?.mkdirs()
            val uri = Uri.parse(request.downloadUrl)
            val downloadRequest = DownloadManager.Request(uri)
                .setTitle(request.modelId)
                .setDestinationUri(Uri.fromFile(file))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)

            val downloadManager =
                context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val downloadId = downloadManager.enqueue(downloadRequest)
            ModelResult.Success(downloadId)
        } catch (throwable: Throwable) {
            ModelResult.Failure(ModelError.Unknown(throwable.message ?: "Download failed"))
        }
    }
}
