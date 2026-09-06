package com.example.infercore.ui.model.card

import com.example.infercore.domain.model.DownloadState

sealed interface CatalogStatus {
    data object Available : CatalogStatus
    data object Installed : CatalogStatus
    data object Starting : CatalogStatus
    data class Downloading(val percent: Int, val fraction: Float) : CatalogStatus
    data object Paused : CatalogStatus
    data class Failed(val message: String) : CatalogStatus
}

fun catalogStatusOf(
    modelId: String, downloads: Map<String, DownloadState>,
    installedIds: Set<String>,
): CatalogStatus = catalogStatusOf(downloads[modelId], installed = modelId in installedIds)

fun catalogStatusOf(download: DownloadState?, installed: Boolean): CatalogStatus = when (download) {
    is DownloadState.Starting -> CatalogStatus.Starting
    is DownloadState.Downloading -> CatalogStatus.Downloading(download.percent, download.fraction)
    is DownloadState.Cancelled -> CatalogStatus.Paused
    is DownloadState.Failed -> CatalogStatus.Failed(download.message)
    is DownloadState.Completed -> CatalogStatus.Installed
    null -> if (installed) CatalogStatus.Installed else CatalogStatus.Available
}
