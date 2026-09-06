package com.example.infercore.domain.model

enum class ModelModality {
    TEXT,
    VISION,

    /** A text-embedding model (e.g. EmbeddingGemma) used for document retrieval, not chat. */
    EMBEDDING,
}

/**
 * Resolved modality: an explicit [ModelInfo.declaredModality] wins (embedding
 * models have no structural signal), otherwise it is derived from the presence
 * of a projector sidecar. For installed models, prefer classifying with
 * [asInstalledModel] and routing on [InstalledModel]'s cases rather than
 * comparing this enum.
 */
val ModelInfo.modality: ModelModality
    get() = declaredModality ?: when {
        DownloadPart.Projector in auxiliaryUrls || DownloadPart.Projector in auxiliaryPaths ->
            ModelModality.VISION

        else -> ModelModality.TEXT
    }

