package com.example.infercore.ui.chat.feature

import com.example.infercore.ui.chat.MessageState

data class ToolCallInfo(val toolName: String, val parameters: Map<String, String>)
data class ToolCallResultInfo(val toolName: String, val result: String)

data class GenerationUpdate(
    val newState: MessageState? = null,
    val text: String? = null,
    val error: String? = null,
    val toolCallStarted: ToolCallInfo? = null,
    val toolCallCompleted: ToolCallResultInfo? = null,
)
