package com.example.infercore.data.model.serialization

import com.example.infercore.domain.model.DownloadPart
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelModality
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
    val auxiliaryUrls: Map<String, String> = emptyMap(),
    val auxiliaryPaths: Map<String, String> = emptyMap(),
    val declaredModality: String? = null,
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
    auxiliaryUrls = auxiliaryUrls.toStored(),
    auxiliaryPaths = auxiliaryPaths.toStored(),
    declaredModality = declaredModality?.name,
)

fun ModelInfoDto.toDomain(
    localPath: String? = null, fallbackSizeBytes: Long? = null,
    auxiliaryPaths: Map<DownloadPart, String> = this.auxiliaryPaths.toParts(),
): ModelInfo =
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
        auxiliaryUrls = auxiliaryUrls.toParts(),
        auxiliaryPaths = auxiliaryPaths,
        declaredModality = declaredModality
            ?.let { name -> runCatching { ModelModality.valueOf(name) }.getOrNull() },
    )

internal fun Map<DownloadPart, String>.toStored(): Map<String, String> = mapKeys { it.key.name }

internal fun Map<String, String>.toParts(): Map<DownloadPart, String> =
    mapNotNull { (key, value) ->
        runCatching { DownloadPart.valueOf(key) }.getOrNull()?.let { it to value }
    }.toMap()
