package com.example.infercore.domain.model

import com.example.infercore.domain.util.progressFraction
import com.example.infercore.domain.util.progressPercent

sealed interface DownloadState {
    val id: String
    val source: ModelSource

    data class Starting(override val id: String, override val source: ModelSource) : DownloadState

    data class Downloading(
        override val id: String,
        override val source: ModelSource,
        val bytesDone: Long,
        val totalBytes: Long,
        val mbps: Double,
    ) : DownloadState {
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
