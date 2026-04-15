package com.example.infercore.ui.chat.bubble

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.example.infercore.ui.chat.MessageContent
import com.example.infercore.ui.chat.MessageState
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.splitPerf

@Composable
fun TextMessageBody(content: MessageContent.Text, messageState: MessageState) {
    val dimens = InferCoreTheme.dimens
    val (bodyText, perfText) = splitPerf(content.body)

    when (messageState) {
        is MessageState.Chat.Thinking -> ThinkingShimmer()
        is MessageState.Chat.Generating, is MessageState.Idle -> {
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        else -> {}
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
