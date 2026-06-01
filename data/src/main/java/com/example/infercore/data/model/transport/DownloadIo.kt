package com.example.infercore.data.model.transport

import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelSource
import kotlinx.coroutines.flow.FlowCollector
import okhttp3.Response
import java.io.File
import java.io.IOException

internal class DownloadPaths private constructor(val dest: File) {
    val part: File = File(dest.parentFile, "${dest.name}.part")
    val etag: File = File(dest.parentFile, "${dest.name}.part.etag")

    companion object {
        fun of(dest: File): DownloadPaths {
            dest.parentFile?.mkdirs()
            return DownloadPaths(dest)
        }
    }
}

internal suspend fun FlowCollector<DownloadState>.emitProgress(
    id: String, source: ModelSource, progress: TransferProgress,
) = emit(
    DownloadState.Downloading(
        id, source, progress.bytesDone, progress.totalBytes, progress.mbps
    )
)

internal suspend fun FlowCollector<DownloadState>.finalizeDownload(
    id: String, source: ModelSource, paths: DownloadPaths, fileName: String,
): Boolean {
    if (!paths.part.renameTo(paths.dest)) {
        paths.part.delete()
        emit(DownloadState.Failed(id, source, "Failed to finalize file"))
        return false
    }
    paths.etag.delete()
    emit(DownloadState.Completed(id, source, paths.dest.absolutePath, fileName))
    return true
}

internal suspend fun FlowCollector<DownloadState>.writeBody(
    id: String,
    source: ModelSource.Url,
    resp: Response,
    resume: ResumeRequest,
    paths: DownloadPaths,
): Boolean {
    if (!resp.isSuccessful) {
        emit(DownloadState.Failed(id, source, "HTTP ${resp.code}"))
        return false
    }
    val body = resp.body ?: run {
        emit(DownloadState.Failed(id, source, "Empty response body"))
        return false
    }

    val contentLength = body.contentLength().takeIf { it > 0 } ?: -1L
    val (resumeOffset, totalBytes) = resume.resolveTotal(resp.code, contentLength)
    persistValidator(paths.etag, resp.header("ETag"), resumeOffset)

    val finalBytes = try {
        body.byteStream().use { input ->
            streamToFile(input, paths.part, totalBytes, resumeOffset) {
                emitProgress(
                    id, source, it
                )
            }
        }
    } catch (io: IOException) {
        emit(
            if (resume.call.isCanceled()) DownloadState.Cancelled(id, source)
            else DownloadState.Failed(id, source, io.message ?: "I/O error"),
        )
        return false
    }

    if (totalBytes > 0 && finalBytes != totalBytes) {
        emit(DownloadState.Failed(id, source, "Download incomplete — tap resume"))
        return false
    }
    return true
}

private fun persistValidator(etagFile: File, etag: String?, resumeOffset: Long) {
    if (resumeOffset > 0) return
    if (etag.isNullOrBlank()) etagFile.delete() else etagFile.writeText(etag)
}
