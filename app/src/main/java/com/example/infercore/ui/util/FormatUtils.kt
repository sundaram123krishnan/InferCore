package com.example.infercore.ui.util

import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.util.progressFraction
import com.example.infercore.domain.util.progressPercent

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var size = bytes.toDouble()
    var unit = 0
    while (size >= 1024 && unit < units.lastIndex) {
        size /= 1024.0
        unit++
    }
    return "%.1f %s".format(size, units[unit])
}

fun formatProgressLine(p: DownloadState.Downloading): String {
    val done = formatSize(p.bytesDone)
    val total = if (p.totalBytes > 0) formatSize(p.totalBytes) else "?"
    val speed = if (p.mbps > 0.01) " (%.1f MB/s)".format(p.mbps) else ""
    return "$done / $total$speed"
}

fun aggregateProgress(downloads: Collection<DownloadState.Downloading>): Float {
    if (downloads.isEmpty()) return 0f
    return progressFraction(downloads.sumOf { it.bytesDone }, downloads.sumOf { it.totalBytes })
}

fun formatPercent(fraction: Float): String = "${(fraction * 100).toInt().coerceIn(0, 100)}%"

data class ParsedModelId(val provider: String, val modelName: String) {
    companion object {
        fun from(id: String): ParsedModelId {
            val parts = id.split('/')
            return when {
                parts.size >= 3 -> ParsedModelId(
                    provider = parts[0],
                    modelName = parts.last(),
                )

                parts.size == 2 -> ParsedModelId(
                    provider = parts[0],
                    modelName = parts[1],
                )

                else -> ParsedModelId(provider = "", modelName = id)
            }
        }
    }
}
