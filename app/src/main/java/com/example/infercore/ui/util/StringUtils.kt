package com.example.infercore.ui.util

private const val ELLIPSIS = "..."
private const val MAX_CHARS = 28;

fun truncateModelName(name: String): String {
    if (name.length <= MAX_CHARS) {
        return name
    }

    val visibleChars = (MAX_CHARS - ELLIPSIS.length).coerceAtLeast(1)
    val trimPrefixRegex = Regex("^.*(?=.{${visibleChars}}$)")
    return name.replace(trimPrefixRegex, ELLIPSIS)
}
