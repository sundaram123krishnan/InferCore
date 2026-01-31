package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.infercore.ChatSectionTokens

@Composable
fun ChatSection(
    controller: ChatController,
    tokens: ChatSectionTokens,
    isModelReady: Boolean,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val messages = controller.messages
    val uiState = controller.uiState

    LaunchedEffect(messages.size, messages.lastOrNull()?.content) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = tokens.listContentPadding,
            verticalArrangement = Arrangement.spacedBy(tokens.messageSpacing)
        ) {
            itemsIndexed(messages) { _, message ->
                if (message.role != ChatRole.System) {
                    ChatBubble(message, tokens)
                }
            }
        }

        ChatInputBar(
            inputText = uiState.inputText,
            isReady = isModelReady,
            isGenerating = uiState.isGenerating,
            onInputChange = controller::updateInputText,
            onSend = controller::sendMessage,
            tokens = tokens
        )
    }
}

@Composable
private fun ChatInputBar(
    inputText: String,
    isReady: Boolean,
    isGenerating: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    tokens: ChatSectionTokens,
    modifier: Modifier = Modifier
) {
    Surface(tonalElevation = tokens.inputElevation) {
        Row(
            modifier
                .padding(tokens.inputPadding)
                .navigationBarsPadding()
                .imePadding(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Message...") },
                maxLines = 4,
                enabled = isReady && !isGenerating,
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
            )
            Spacer(Modifier.width(tokens.inputSpacing))

            FloatingActionButton(
                onClick = onSend,
                containerColor = if (isReady && !isGenerating) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Gray
                }
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = Color.White)
                } else {
                    Text("➤", color = Color.White, fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    tokens: ChatSectionTokens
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
