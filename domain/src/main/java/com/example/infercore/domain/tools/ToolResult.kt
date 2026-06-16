package com.example.infercore.domain.tools

sealed interface ToolResult {
    data class Success(val content: String) : ToolResult
    data class Failure(val message: String) : ToolResult
}
