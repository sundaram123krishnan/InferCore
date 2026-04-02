package com.example.infercore.ui.chat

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
import androidx.compose.ui.text.style.TextAlign
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.splitPerf

@Composable
fun ChatBubble(
    message: ChatMessage, tokens: ChatScreenTokens, bubbleState: ChatBubbleState = ChatBubbleState.Idle,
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
                AssistantBubble(message = message, bubbleState = bubbleState)
            }
        }
    }
}

@Composable
private fun UserBubble(message: ChatMessage, tokens: ChatScreenTokens) {
    val colors = InferCoreTheme.colors
    val shapes = InferCoreTheme.shapes
    val dimens = InferCoreTheme.dimens

    Surface(
        color = colors.userBubble,
        border = BorderStroke(dimens.borderThin, colors.userBubbleBorder),
        shape = shapes.bubbleUser,
        modifier = Modifier.widthIn(max = tokens.bubbleMaxWidth),
    ) {
        Text(
            text = message.content,
            modifier = Modifier.padding(tokens.bubblePadding),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun AssistantBubble(message: ChatMessage, bubbleState: ChatBubbleState) {
    val dimens = InferCoreTheme.dimens
    val (bodyText, perfText) = splitPerf(message.content)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = dimens.spaceXxs),
    ) {
        when (bubbleState) {
            ChatBubbleState.Thinking -> ThinkingShimmer()
            ChatBubbleState.ExecutingTool -> ThinkingShimmer() // TODO: Tool calling has a separate state
            ChatBubbleState.Generating, ChatBubbleState.Idle -> {
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (perfText != null) {
            Text(
                text = perfText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = dimens.spaceXs),
                textAlign = TextAlign.End,
            )
        }
    }
}
