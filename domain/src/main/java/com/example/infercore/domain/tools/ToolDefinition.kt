package com.example.infercore.domain.tools

data class ToolDefinition(
    val id: ToolId,
    val description: String,
    val parametersJsonSchema: String,
)
