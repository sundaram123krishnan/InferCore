package com.example.infercore.ui.util

private const val ELLIPSIS = "..."
private const val MAX_CHARS = 28;

fun truncateModelName(name: String): String {
    if (name.length <= MAX_CHARS) {
        return name
    }
    // truncate it from right, so (model_name.....)
    return name.take(MAX_CHARS - ELLIPSIS.length) + ELLIPSIS
}
