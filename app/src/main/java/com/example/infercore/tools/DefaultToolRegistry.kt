package com.example.infercore.tools

import com.example.infercore.domain.tools.Tool
import com.example.infercore.domain.tools.ToolDefinition
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.domain.tools.ToolRegistry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

class DefaultToolRegistry @Inject constructor(tools: Set<@JvmSuppressWildcards Tool>) :
    ToolRegistry {

    private val byId: Map<ToolId, Tool> = tools.sortedBy { it.definition.id.value }
        .associateBy { it.definition.id }

    override fun availableTools(): List<ToolDefinition> = byId.values.map { it.definition }

    override fun openAiToolsJson(enabled: Set<ToolId>): String {
        val active = byId.values.filter { it.definition.id in enabled }
        if (active.isEmpty()) return ""
        return buildJsonArray {
            active.forEach { tool ->
                add(
                    buildJsonObject {
                        put("type", "function")
                        put(
                            "function",
                            buildJsonObject {
                                put("name", tool.definition.id.value)
                                put("description", tool.definition.description)
                                put("parameters", parseSchema(tool.definition.parametersJsonSchema))
                            },
                        )
                    },
                )
            }
        }.toString()
    }

    override fun find(id: ToolId): Tool? = byId[id]

    private fun parseSchema(raw: String): JsonObject =
        runCatching { Json.parseToJsonElement(raw).let { it as JsonObject } }
            .getOrElse { buildJsonObject { put("type", "object") } }
}
