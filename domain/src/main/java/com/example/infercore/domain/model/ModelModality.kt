package com.example.infercore.domain.model

enum class ModelModality {
    TEXT,
    VISION,
}

val ModelInfo.modality: ModelModality
    get() = if (DownloadPart.Projector in auxiliaryUrls || DownloadPart.Projector in auxiliaryPaths) {
        ModelModality.VISION
    } else {
        ModelModality.TEXT
    }
