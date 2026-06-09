package com.example.infercore.ui.chat.feature

import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.ui.chat.MessageState

class GenerationEventMapper {

    private val buffer = StringBuilder(512)
    private var currentState: MessageState = MessageState.Chat.Thinking

    fun map(event: GenerationEvent): GenerationUpdate? = when (event) {
        is GenerationEvent.TokenBatch -> handleTokenBatch(event.text)
        is GenerationEvent.Completed -> transition(MessageState.Idle, text = buffer.toString())
        is GenerationEvent.Failed -> transition(MessageState.Idle, error = event.error.message)
        is GenerationEvent.ToolCallStarted -> transition(
            MessageState.Tool.Executing,
            toolCallStarted = ToolCallInfo(event.toolName, event.parameters),
        )

        is GenerationEvent.ToolCallCompleted -> transition(
            MessageState.Idle,
            toolCallCompleted = ToolCallResultInfo(event.toolName, event.result),
        )
    }

    private fun handleTokenBatch(text: String): GenerationUpdate {
        buffer.append(text)
        val stateTransition = transitionIfNeeded(MessageState.Chat.Generating)
        return GenerationUpdate(newState = stateTransition, text = buffer.toString())
    }

    private fun transition(
        state: MessageState, text: String? = null, error: String? = null,
        toolCallStarted: ToolCallInfo? = null,
        toolCallCompleted: ToolCallResultInfo? = null,
    ): GenerationUpdate {
        currentState = state
        return GenerationUpdate(
            newState = state,
            text = text,
            error = error,
            toolCallStarted = toolCallStarted,
            toolCallCompleted = toolCallCompleted,
        )
    }

    private fun transitionIfNeeded(target: MessageState): MessageState? {
        if (currentState == target) return null
        currentState = target
        return target
    }
}
