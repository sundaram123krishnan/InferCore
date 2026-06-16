package com.example.infercore.ui.chat.feature

import com.example.infercore.domain.inference.GenerationEvent
import com.example.infercore.tools.ToolArguments
import com.example.infercore.ui.chat.MessageState

class GenerationEventMapper {

    private var currentState: MessageState = MessageState.Chat.Thinking

    fun map(event: GenerationEvent): GenerationUpdate? = when (event) {
        is GenerationEvent.TokenBatch -> GenerationUpdate(
            newState = transitionIfNeeded(MessageState.Chat.Generating),
            contentDelta = event.text,
        )

        is GenerationEvent.ReasoningBatch -> GenerationUpdate(reasoningDelta = event.text)

        is GenerationEvent.Completed -> transition(MessageState.Idle)
        is GenerationEvent.Failed -> transition(MessageState.Idle, error = event.error.message)

        is GenerationEvent.ToolCallStarted -> GenerationUpdate(
            newState = transitionIfNeeded(MessageState.Chat.Tooling),
            toolCallStarted = ToolCallInfo(event.id, event.toolName, ToolArguments.parse(event.argumentsJson).asMap()),
        )

        is GenerationEvent.ToolCallCompleted -> GenerationUpdate(
            newState = transitionIfNeeded(MessageState.Chat.Thinking),
            toolCallCompleted = ToolCallResultInfo(event.id, event.toolName, event.result),
        )
    }

    private fun transition(state: MessageState, error: String? = null): GenerationUpdate {
        currentState = state
        return GenerationUpdate(newState = state, error = error)
    }

    private fun transitionIfNeeded(target: MessageState): MessageState? {
        if (currentState == target) return null
        currentState = target
        return target
    }
}
