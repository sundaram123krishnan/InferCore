package com.example.infercore.ui.util

object ModelClassifier {

    // Hybrid SSM models (e.g. Qwen 3.5) can't cleanly roll back partial-token KV, so speculative
    private val noDraftPrefillPatterns: List<Regex> = listOf(
        Regex("(qwen\\s*3\\s*[._-]?\\s*5|qwen35)", RegexOption.IGNORE_CASE),
    )

    fun shouldDisableDraftPrefill(modelName: String): Boolean {
        return noDraftPrefillPatterns.any { it.containsMatchIn(modelName) }
    }
}
