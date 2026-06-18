package com.example.infercore.domain.model

import com.example.infercore.domain.util.progressFraction
import com.example.infercore.domain.util.progressPercent

enum class DownloadPart { Projector, Model }

data class PartProgress(
    val part: DownloadPart,
    val bytesDone: Long,
    val totalBytes: Long,
    val mbps: Double,
) {
    val percent: Int get() = progressPercent(bytesDone, totalBytes)

    val fraction: Float get() = progressFraction(bytesDone, totalBytes)

    val isComplete: Boolean get() = totalBytes in 1..bytesDone
}

sealed interface DownloadState {
    val id: String
    val source: ModelSource

    data class Starting(override val id: String, override val source: ModelSource) : DownloadState

    data class Downloading(
        override val id: String,
        override val source: ModelSource,
        val parts: List<PartProgress>,
    ) : DownloadState {
        val isMultiPart: Boolean get() = parts.size > 1

        val bytesDone: Long get() = parts.sumOf { it.bytesDone }

        val totalBytes: Long get() = parts.sumOf { it.totalBytes.coerceAtLeast(0L) }

        val mbps: Double get() = parts.sumOf { it.mbps }

        val percent: Int get() = progressPercent(bytesDone, totalBytes)

        val fraction: Float get() = progressFraction(bytesDone, totalBytes)
    }

    data class Completed(
        override val id: String,
        override val source: ModelSource,
        val localPath: String,
        val fileName: String,
    ) : DownloadState

    data class Cancelled(override val id: String, override val source: ModelSource) : DownloadState

    data class Failed(
        override val id: String,
        override val source: ModelSource,
        val message: String,
    ) : DownloadState
}
