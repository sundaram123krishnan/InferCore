package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun ChatBubble(
    message: ChatMessage,
    tokens: ChatScreenTokens
) {
    val isUser = message.role == ChatRole.User
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            shape = RoundedCornerShape(
                topStart = tokens.bubbleCornerRadius,
                topEnd = tokens.bubbleCornerRadius,
                bottomStart = if (isUser) tokens.bubbleCornerRadius else tokens.bubbleTailRadius,
                bottomEnd = if (isUser) tokens.bubbleTailRadius else tokens.bubbleCornerRadius
            ),
            modifier = Modifier.widthIn(max = tokens.bubbleMaxWidth)
        ) {
            Text(
                text = message.content,
                modifier = Modifier.padding(tokens.bubblePadding),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
