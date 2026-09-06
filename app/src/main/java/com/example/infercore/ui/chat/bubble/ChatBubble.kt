package com.example.infercore.ui.chat.bubble

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import coil3.compose.SubcomposeAsyncImage
import com.example.infercore.ui.chat.ChatMessage
import com.example.infercore.ui.chat.ChatRole
import com.example.infercore.ui.chat.ChatScreenTokens
import com.example.infercore.ui.chat.MessageAttachment
import com.example.infercore.ui.chat.MessageSegment
import com.example.infercore.ui.chat.MessageState
import com.example.infercore.ui.chat.contentText
import com.example.infercore.ui.icons.AppIcons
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
    val text = message.contentText()

    Surface(
        color = colors.userBubble,
        border = BorderStroke(dimens.borderThin, colors.userBubbleBorder),
        shape = shapes.bubbleUser,
        modifier = Modifier.widthIn(max = tokens.bubbleMaxWidth),
    ) {
        Column(
            modifier = Modifier.padding(tokens.bubblePadding),
            verticalArrangement = Arrangement.spacedBy(dimens.messageBlockSpacing),
        ) {
            when (val attachment = message.attachment) {
                is MessageAttachment.Image -> SubcomposeAsyncImage(
                    model = attachment.uri,
                    contentDescription = "Attached image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dimens.chatMessageImageHeight)
                        .clip(shapes.chip)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    loading = {},
                    error = {},
                )

                is MessageAttachment.Document -> MessageDocumentChip(name = attachment.name)

                null -> Unit
            }
            if (text.isNotEmpty()) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun MessageDocumentChip(name: String) {
    val dimens = InferCoreTheme.dimens
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = InferCoreTheme.shapes.chip,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = dimens.spaceMd, vertical = dimens.spaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimens.spaceSm),
        ) {
            Icon(
                painterResource(AppIcons.FileOpen),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(dimens.iconSizeMd),
            )
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AssistantBubble(message: ChatMessage, messageState: MessageState) {
    val dimens = InferCoreTheme.dimens

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = dimens.spaceXxs),
        verticalArrangement = Arrangement.spacedBy(dimens.messageBlockSpacing),
    ) {
        message.segments.forEach { segment ->
            when (segment) {
                is MessageSegment.Reasoning -> ReasoningSection(reasoning = segment.text)
                is MessageSegment.Content -> TextMessageBody(text = segment.text)
                is MessageSegment.ToolCall -> ToolCallCard(section = segment.section)
            }
        }
        if (message.segments.isEmpty() && messageState is MessageState.Chat) {
            ThinkingIndicator()
        }
    }
}
