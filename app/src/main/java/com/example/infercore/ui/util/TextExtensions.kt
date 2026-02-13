package com.example.infercore.ui.util

fun splitPerf(content: String): Pair<String, String?> {
    val marker = "\n\n[perf]"
    val index = content.indexOf(marker)
    return if (index >= 0) {
        val body = content.take(index).trimEnd()
        val perf = content.substring(index + 2).trim()
        Pair(body, perf)
    } else {
        Pair(content, null)
    }
}
