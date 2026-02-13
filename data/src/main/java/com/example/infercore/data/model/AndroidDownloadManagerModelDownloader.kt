package com.example.infercore.data.model

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import com.example.infercore.domain.model.DataError
import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.ModelDownloadRequest
import com.example.infercore.domain.model.ModelDownloadTicket
import com.example.infercore.domain.model.ModelDownloader
import java.io.File
import androidx.core.net.toUri

class AndroidDownloadManagerModelDownloader(
    private val context: Context
) : ModelDownloader {
    // TODO: Downloader should also have specific states? i want the user to resume the download progress as well
    override suspend fun download(request: ModelDownloadRequest): DataResult<ModelDownloadTicket> {
        return try {
            val file = File(request.destinationPath)
            file.parentFile?.mkdirs()
            val uri = request.downloadUrl.toUri()
            val downloadRequest = DownloadManager.Request(uri)
                .setTitle(request.modelId)
                .setDestinationUri(Uri.fromFile(file))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)

            val downloadManager =
                context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val downloadId = downloadManager.enqueue(downloadRequest)
            DataResult.Success(ModelDownloadTicket(downloadId))
        } catch (throwable: Throwable) {
            DataResult.Failure(DataError.Unknown(throwable.message ?: "Download failed"))
        }
    }
}
