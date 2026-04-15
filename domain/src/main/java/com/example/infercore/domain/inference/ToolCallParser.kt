package com.example.infercore.domain.inference

data class ParsedToolCall(
    val toolName: String,
    val parameters: Map<String, String>,
)

object ToolCallParser {

    // TODO: This can be improved further, place the strings manipulation part to the utils and re-use?
    private const val START_TAG = "<start_function_call>"
    private const val END_TAG = "<end_function_call>"
    private const val CALL_PREFIX = "call:"
    private const val ESCAPE_TAG = "<escape>"

    fun tryParse(raw: String): ParsedToolCall? {
        val startIndex = raw.indexOf(START_TAG)
        val endIndex = raw.indexOf(END_TAG)
        if (startIndex < 0 || endIndex < 0 || endIndex <= startIndex) return null

        val body = raw.substring(startIndex + START_TAG.length, endIndex).trim()
        if (!body.startsWith(CALL_PREFIX)) return null

        val afterPrefix = body.removePrefix(CALL_PREFIX)
        val braceStart = afterPrefix.indexOf('{')
        val braceEnd = afterPrefix.lastIndexOf('}')
        if (braceStart < 0 || braceEnd < 0 || braceEnd <= braceStart) return null

        val toolName = afterPrefix.substring(0, braceStart).trim()
        val paramsBlock = afterPrefix.substring(braceStart + 1, braceEnd).trim()
        val parameters = parseParameters(paramsBlock)

        return ParsedToolCall(toolName = toolName, parameters = parameters)
    }

    private fun parseParameters(block: String): Map<String, String> {
        if (block.isBlank()) return emptyMap()

        return block.split(",").mapNotNull { entry ->
            val colonIndex = entry.indexOf(':')
            if (colonIndex < 0) return@mapNotNull null

            val key = entry.substring(0, colonIndex).trim()
            val rawValue = entry.substring(colonIndex + 1).trim()
            val value = rawValue
                .removePrefix(ESCAPE_TAG)
                .removeSuffix(ESCAPE_TAG)
                .trim()

            key to value
        }.toMap()
    }
}
