package com.example.infercore.data.model.transport

import android.content.Context
import com.example.infercore.domain.model.DownloadPart
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.domain.model.ModelStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject
import javax.inject.Singleton
import androidx.core.net.toUri

@Singleton
internal class LocalFileImporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val storage: ModelStorage,
) {

    fun import(id: String, uriString: String, storedName: String, source: ModelSource): Flow<DownloadState> = flow {
        val uri = uriString.toUri()
        val resolver = context.contentResolver
        val fileName = resolver.resolveDisplayName(uri) ?: run {
            emit(DownloadState.Failed(id, source, "Could not resolve file name"))
            return@flow
        }
        val paths = DownloadPaths.of(storage.resolve(storedName))
        val totalBytes = resolver.resolveSize(uri) ?: -1L

        try {
            val input = resolver.openInputStream(uri) ?: run {
                emit(DownloadState.Failed(id, source, "Could not open input stream"))
                return@flow
            }
            val copied = input.use { stream ->
                streamToFile(stream, paths.part, totalBytes) {
                    emitProgress(id, source, DownloadPart.Model, it)
                }
            }
            if (totalBytes > 0 && copied != totalBytes) {
                paths.part.delete()
                emit(DownloadState.Failed(id, source, "Import incomplete"))
                return@flow
            }
            finalizeDownload(id, source, paths, fileName)
        } catch (t: Throwable) {
            paths.part.delete()
            emit(DownloadState.Failed(id, source, t.message ?: "Import failed"))
        }
    }.flowOn(Dispatchers.IO)
}
