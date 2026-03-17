package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyListState

@Composable
internal fun ChatScreenContent(
    state: ChatUiState,
    listState: LazyListState,
    tokens: ChatScreenTokens,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thinkingAssistantIndex = state.messages.indexOfLast { message ->
        message.role == ChatRole.Assistant &&
            message.content == ChatMessage.AssistantThinkingPlaceholder
    }
    val hasPendingAssistant = thinkingAssistantIndex >= 0

    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(Modifier.height(16.dp))
        ChatMessagesList(
            messages = state.messages,
            listState = listState,
            thinkingAssistantIndex = if (hasPendingAssistant) thinkingAssistantIndex else -1,
            tokens = tokens,
            modifier = Modifier.weight(1f)
        )
        ChatErrorText(
            message = state.lastError,
            modifier = Modifier.padding(horizontal = tokens.inputPadding)
        )
        ChatInputBar(
            inputText = state.inputText,
            inferenceState = state.inferenceState,
            hasPendingAssistantPlaceholder = hasPendingAssistant,
            onInputChange = onInputChange,
            onSend = onSend,
            tokens = tokens,
            modifier = Modifier.padding(PaddingValues(start = 6.dp, end = 6.dp, bottom = 6.dp))
        )
        Spacer(Modifier.navigationBarsPadding())
    }
}
