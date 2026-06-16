package com.example.infercore.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

@JvmInline
value class ToolArguments private constructor(private val obj: JsonObject) {

    private fun primitive(key: String): JsonPrimitive? = obj[key] as? JsonPrimitive

    fun string(key: String): String? = primitive(key)?.contentOrNull?.takeIf { it.isNotBlank() }

    fun int(key: String): Int? = primitive(key)?.intOrNull

    fun boolean(key: String): Boolean? = primitive(key)?.booleanOrNull

    fun asMap(): Map<String, String> =
        obj.mapValues { (_, value) -> (value as? JsonPrimitive)?.content ?: value.toString() }

    companion object {
        private val EMPTY = ToolArguments(JsonObject(emptyMap()))

        fun parse(argumentsJson: String): ToolArguments {
            if (argumentsJson.isBlank()) return EMPTY
            val obj = runCatching { Json.parseToJsonElement(argumentsJson).jsonObject }.getOrNull()
            return if (obj != null) ToolArguments(obj) else EMPTY
        }
    }
}
