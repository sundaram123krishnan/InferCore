package com.example.infercore.domain.tools

interface Tool {
    val definition: ToolDefinition

    suspend fun execute(argumentsJson: String): ToolResult
}
