package com.example.infercore.domain.model

data class ModelInfo(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long? = null,
    val sourceType: ModelSourceType? = null,
    val downloadUrl: String? = null,
    val quantization: String? = null,
    val localPath: String? = null,
    val providerIconUrl: String? = null,
    // mmproj, mpt...etc
    val auxiliaryUrls: Map<DownloadPart, String> = emptyMap(),
    val auxiliaryPaths: Map<DownloadPart, String> = emptyMap(),
    /**
     * Set by the curated catalog when a model's role can't be inferred structurally
     * (embedding models have no projector sidecar). Null → derive from [modality].
     */
    val declaredModality: ModelModality? = null,
)
