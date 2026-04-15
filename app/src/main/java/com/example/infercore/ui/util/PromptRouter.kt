package com.example.infercore.ui.util

import com.example.infercore.domain.inference.InferenceMode

object PromptRouter {
    // TODO: Have the actual pattern matching for our tools available, this is just for testing
    private val toolCallingPatterns = listOf(
        Regex(
            "(\\bsearch\\b|\\blook up\\b|\\bfind\\b|\\bfetch\\b|\\bretrieve\\b|" +
                "what'?s? (the |is )?(current |today'?s? )?(weather|time|date|price|stock|news)|" +
                "\\bcalculate\\b|\\bconvert\\b|\\btranslate\\b)",
            RegexOption.IGNORE_CASE
        ),
    )

    fun resolve(prompt: String): InferenceMode =
        if (toolCallingPatterns.any { it.containsMatchIn(prompt) })
            InferenceMode.TOOL_CALLING
        else
            InferenceMode.CHAT
}
