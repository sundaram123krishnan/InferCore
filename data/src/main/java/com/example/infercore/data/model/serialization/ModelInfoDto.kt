package com.example.infercore.data.model.serialization

import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelSourceType
import kotlinx.serialization.Serializable

@Serializable
data class ModelInfoDto(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long? = null,
    val sourceType: String? = null,
    val downloadUrl: String? = null,
    val quantization: String? = null,
    val providerIconUrl: String? = null,
)

fun ModelInfo.toDto(): ModelInfoDto = ModelInfoDto(
    id = id,
    displayName = displayName,
    fileName = fileName,
    sizeBytes = sizeBytes,
    sourceType = sourceType?.name,
    downloadUrl = downloadUrl,
    quantization = quantization,
    providerIconUrl = providerIconUrl,
)


fun ModelInfoDto.toDomain(localPath: String? = null, fallbackSizeBytes: Long? = null): ModelInfo =
    ModelInfo(
        id = id,
        displayName = displayName,
        fileName = fileName,
        sizeBytes = sizeBytes ?: fallbackSizeBytes,
        sourceType = sourceType?.let { runCatching { ModelSourceType.valueOf(it) }.getOrNull() },
        downloadUrl = downloadUrl,
        quantization = quantization,
        localPath = localPath,
        providerIconUrl = providerIconUrl,
    )
