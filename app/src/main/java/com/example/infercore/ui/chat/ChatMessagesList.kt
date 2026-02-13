package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun ChatMessagesList(
    messages: List<ChatMessage>,
    listState: LazyListState,
    tokens: ChatScreenTokens,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = tokens.listContentPadding,
        verticalArrangement = Arrangement.spacedBy(tokens.messageSpacing)
    ) {
        itemsIndexed(messages) { _, message ->
            if (message.role != ChatRole.System) {
                ChatBubble(message, tokens)
            }
        }
    }
}
