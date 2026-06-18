package com.example.infercore.data.model.transport

import com.example.infercore.domain.model.DownloadPart
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.domain.model.ModelStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.Call
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class HttpDownloader @Inject constructor(
    private val okHttp: OkHttpClient,
    private val storage: ModelStorage,
) {

    private val activeCalls = ConcurrentHashMap<String, Call>()

    fun download(
        id: String, source: ModelSource.Url, storedName: String, part: DownloadPart,
    ): Flow<DownloadState> = flow {
        val paths = DownloadPaths.of(storage.resolve(storedName))

        if (paths.dest.isFile && !paths.part.exists()) {
            val size = paths.dest.length()
            emitProgress(id, source, part, TransferProgress(size, size, 0.0))
            emit(DownloadState.Completed(id, source, paths.dest.absolutePath, source.fileName))
            return@flow
        }

        val resume = resolveResume(okHttp, paths.part, source.url)
        activeCalls[id] = resume.call

        try {
            val response = try {
                resume.call.execute()
            } catch (io: IOException) {
                emit(DownloadState.Failed(id, source, io.message ?: "Network error"))
                return@flow
            }

            response.use { resp ->
                if (writeBody(id, source, part, resp, resume, paths)) {
                    finalizeDownload(id, source, paths, source.fileName)
                }
            }
        } finally {
            activeCalls.remove(id)
            if (!resume.call.isCanceled()) resume.call.cancel()
        }
    }

    fun cancel(id: String) {
        activeCalls.remove(id)?.cancel()
    }
}
