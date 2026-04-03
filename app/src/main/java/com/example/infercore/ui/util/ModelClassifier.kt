package com.example.infercore.ui.util

import com.example.infercore.domain.inference.InferenceMode

object ModelClassifier {

    data class ModelPattern(
        val regex: Regex,
        val tag: String,
    )

    private val toolCallingPatterns: List<ModelPattern> = listOf(
        ModelPattern(
            regex = Regex("(function[_\\s-]*gemma|gemma[_\\s-]*mobile[_\\s-]*actions)", RegexOption.IGNORE_CASE),
            tag = "function-gemma",
        ),
    )

    private val noDraftPrefillPatterns: List<ModelPattern> = listOf(
        ModelPattern(
            regex = Regex("(qwen\\s*3\\s*[._-]?\\s*5|qwen35)", RegexOption.IGNORE_CASE),
            tag = "qwen-3.5",
        ),
    )

    fun resolveInferenceMode(modelName: String): InferenceMode {
        val match = toolCallingPatterns.firstOrNull { it.regex.containsMatchIn(modelName) }
        return if (match != null) InferenceMode.TOOL_CALLING else InferenceMode.CHAT
    }

    fun shouldDisableDraftPrefill(modelName: String): Boolean {
        return noDraftPrefillPatterns.any { it.regex.containsMatchIn(modelName) }
    }

    fun classifyModel(modelName: String): String? {
        val allPatterns = toolCallingPatterns + noDraftPrefillPatterns
        return allPatterns.firstOrNull { it.regex.containsMatchIn(modelName) }?.tag
    }
}
