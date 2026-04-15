package com.example.infercore.ui.chat.bubble

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.infercore.ui.chat.ChatMessage
import com.example.infercore.ui.chat.ChatRole
import com.example.infercore.ui.chat.ChatScreenTokens
import com.example.infercore.ui.chat.MessageContent
import com.example.infercore.ui.chat.MessageState
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ChatBubble(
    message: ChatMessage, tokens: ChatScreenTokens, messageState: MessageState = MessageState.Idle,
) {
    when (message.role) {
        ChatRole.User -> {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                UserBubble(message = message, tokens = tokens)
            }
        }

        ChatRole.Assistant -> {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart,
            ) {
                AssistantBubble(message = message, messageState = messageState)
            }
        }
    }
}

@Composable
private fun UserBubble(message: ChatMessage, tokens: ChatScreenTokens) {
    val colors = InferCoreTheme.colors
    val shapes = InferCoreTheme.shapes
    val dimens = InferCoreTheme.dimens
    val text = (message.content as MessageContent.Text).body

    Surface(
        color = colors.userBubble,
        border = BorderStroke(dimens.borderThin, colors.userBubbleBorder),
        shape = shapes.bubbleUser,
        modifier = Modifier.widthIn(max = tokens.bubbleMaxWidth),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(tokens.bubblePadding),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun AssistantBubble(message: ChatMessage, messageState: MessageState) {
    val dimens = InferCoreTheme.dimens

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = dimens.spaceXxs),
    ) {
        when (val content = message.content) {
            is MessageContent.Text -> TextMessageBody(
                content = content,
                messageState = messageState
            )

            is MessageContent.ToolInvocation -> ToolCallCard(
                toolInvocation = content,
                messageState = messageState,
            )
        }
    }
}
