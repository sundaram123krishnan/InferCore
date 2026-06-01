package com.example.infercore.data.model.storage

import com.example.infercore.data.model.serialization.ModelInfoDto
import com.example.infercore.data.model.serialization.toDto
import com.example.infercore.data.model.serialization.toDomain
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelSource
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class DownloadMetaStore @Inject constructor(layout: StorageLayout) {

    private val store = jsonFileStore<List<DownloadEntry>>(
        file = File(layout.metadataDir, FILE_NAME),
        empty = emptyList(),
        json = Json { prettyPrint = true; ignoreUnknownKeys = true },
    )

    fun save(id: String, source: ModelSource, status: DownloadStatus, message: String? = null) {
        val entry = DownloadEntry(id = id, status = status, source = source.toDto(), message = message)
        store.update { entries -> entries.filterNot { it.id == id } + entry }
    }

    fun remove(id: String) {
        store.update { entries -> entries.filterNot { it.id == id } }
    }

    fun restoreAll(): Map<String, DownloadState> =
        store.read().mapNotNull { entry ->
            val source = entry.source.toDomain() ?: return@mapNotNull null
            val state = when (entry.status) {
                DownloadStatus.FAILED -> DownloadState.Failed(
                    id = entry.id,
                    source = source,
                    message = entry.message ?: "Previous attempt failed",
                )
                DownloadStatus.ACTIVE, DownloadStatus.CANCELLED ->
                    DownloadState.Cancelled(entry.id, source)
            }
            entry.id to state
        }.toMap()

    companion object {
        private const val FILE_NAME = "downloads.json"
    }
}

@Serializable
internal enum class DownloadStatus {
    @SerialName("active") ACTIVE,
    @SerialName("cancelled") CANCELLED,
    @SerialName("failed") FAILED,
}

@Serializable
internal data class DownloadEntry(
    val id: String,
    val status: DownloadStatus,
    val source: SourceDto,
    val message: String? = null,
)

@Serializable
internal sealed interface SourceDto {

    @Serializable
    data class HuggingFace(val info: ModelInfoDto) : SourceDto

    @Serializable
    data class External(val url: String) : SourceDto

    @Serializable
    data class Local(val uri: String, val fileName: String? = null) : SourceDto
}

internal fun ModelSource.toDto(): SourceDto = when (this) {
    is ModelSource.Url.HuggingFace -> SourceDto.HuggingFace(info.toDto())
    is ModelSource.Url.External -> SourceDto.External(url)
    is ModelSource.LocalFile -> SourceDto.Local(uriString, fileName)
}

internal fun SourceDto.toDomain(): ModelSource? = when (this) {
    is SourceDto.HuggingFace -> ModelSource.Url.HuggingFace(info.toDomain())
    is SourceDto.External -> ModelSource.Url.External(url)
    is SourceDto.Local -> ModelSource.LocalFile(uri, fileName)
}
