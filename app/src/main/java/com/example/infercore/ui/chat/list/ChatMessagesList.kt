package com.example.infercore.ui.chat.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.infercore.ui.chat.ChatMessage
import com.example.infercore.ui.chat.ChatScreenTokens
import com.example.infercore.ui.chat.bubble.ChatBubble

@Composable
fun ChatMessagesList(
    messages: List<ChatMessage>,
    listState: LazyListState,
    tokens: ChatScreenTokens,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = tokens.listContentPadding,
        verticalArrangement = Arrangement.spacedBy(tokens.messageSpacing),
    ) {
        items(messages, key = { it.id }) { message ->
            ChatBubble(
                message = message,
                tokens = tokens,
                messageState = message.messageState,
            )
        }
    }
}
