package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.layout.PaddingValues

@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val tokens = ChatScreenDefaults.tokens

    LaunchedEffect(Unit) {
        viewModel.refreshReadyState()
        viewModel.refreshLocalModels()
    }

    LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()?.content) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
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
            itemsIndexed(uiState.messages) { _, message ->
                if (message.role != ChatRole.System) {
                    ChatBubble(message, tokens)
                }
            }
        }

        if (uiState.lastError != null) {
            Text(
                text = uiState.lastError ?: "",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = tokens.inputPadding)
            )
        }

        ChatInputBar(
            inputText = uiState.inputText,
            isReady = uiState.isModelReady,
            isGenerating = uiState.isGenerating,
            availableModels = uiState.availableModels,
            selectedModelPath = uiState.selectedModelPath,
            isModelLoading = uiState.isModelLoading,
            onInputChange = viewModel::updateInputText,
            onSend = viewModel::sendMessage,
            onModelSelected = { viewModel.selectModel(it.path) },
            tokens = tokens
        )
    }
}

data class ChatScreenTokens(
    val listContentPadding: PaddingValues,
    val messageSpacing: Dp,
    val inputPadding: Dp,
    val inputSpacing: Dp,
    val inputElevation: Dp,
    val bubbleCornerRadius: Dp,
    val bubbleTailRadius: Dp,
    val bubblePadding: PaddingValues,
    val bubbleMaxWidth: Dp
)

object ChatScreenDefaults {
    val tokens = ChatScreenTokens(
        listContentPadding = PaddingValues(12.dp),
        messageSpacing = 8.dp,
        inputPadding = 12.dp,
        inputSpacing = 8.dp,
        inputElevation = 6.dp,
        bubbleCornerRadius = 16.dp,
        bubbleTailRadius = 6.dp,
        bubblePadding = PaddingValues(12.dp),
        bubbleMaxWidth = 300.dp
    )
}
