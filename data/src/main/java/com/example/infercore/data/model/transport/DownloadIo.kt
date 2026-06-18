package com.example.infercore.data.model.transport

import com.example.infercore.domain.model.DownloadPart
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.domain.model.PartProgress
import kotlinx.coroutines.flow.FlowCollector
import okhttp3.Response
import java.io.File
import java.io.IOException

internal class DownloadPaths private constructor(val dest: File) {
    val part: File = File(dest.parentFile, "${dest.name}.part")

    companion object {
        fun of(dest: File): DownloadPaths {
            dest.parentFile?.mkdirs()
            return DownloadPaths(dest)
        }
    }
}

internal suspend fun FlowCollector<DownloadState>.emitProgress(
    id: String, source: ModelSource, part: DownloadPart, progress: TransferProgress,
) = emit(
    DownloadState.Downloading(
        id, source,
        listOf(PartProgress(part, progress.bytesDone, progress.totalBytes, progress.mbps)),
    )
)

internal suspend fun FlowCollector<DownloadState>.finalizeDownload(
    id: String, source: ModelSource, paths: DownloadPaths, fileName: String,
): Boolean {
    paths.dest.delete()
    if (!paths.part.renameTo(paths.dest)) {
        paths.part.delete()
        emit(DownloadState.Failed(id, source, "Failed to finalize file"))
        return false
    }
    emit(DownloadState.Completed(id, source, paths.dest.absolutePath, fileName))
    return true
}

internal suspend fun FlowCollector<DownloadState>.writeBody(
    id: String,
    source: ModelSource.Url,
    part: DownloadPart,
    resp: Response,
    resume: ResumeRequest,
    paths: DownloadPaths,
): Boolean {
    if (!resp.isSuccessful) {
        emit(DownloadState.Failed(id, source, "HTTP ${resp.code}"))
        return false
    }
    val body = resp.body

    val contentLength = body.contentLength().takeIf { it > 0 } ?: -1L
    val (resumeOffset, totalBytes) = resume.resolveTotal(resp.code, contentLength)

    val finalBytes = try {
        body.byteStream().use { input ->
            streamToFile(input, paths.part, totalBytes, resumeOffset) {
                emitProgress(id, source, part, it)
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
