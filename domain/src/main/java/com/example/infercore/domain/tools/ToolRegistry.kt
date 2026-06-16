package com.example.infercore.domain.tools

interface ToolRegistry {
    fun availableTools(): List<ToolDefinition>

    fun openAiToolsJson(enabled: Set<ToolId>): String

    fun find(id: ToolId): Tool?
}
