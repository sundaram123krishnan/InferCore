package com.example.infercore.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.infercore.domain.rag.DocumentFormat
import com.example.infercore.ui.chat.attachment.AttachmentKind

@Composable
fun ChatScreen(modifier: Modifier = Modifier, viewModel: ChatViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val tokens = chatScreenTokens

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) viewModel.attachImage(uri.toString()) }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.attachDocument(uri.toString()) }

    LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    ChatScreenContent(
        state = uiState,
        listState = listState,
        tokens = tokens,
        onInputChange = viewModel::updateInputText,
        onAttach = { kind ->
            when (kind) {
                AttachmentKind.IMAGE ->
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

                AttachmentKind.DOCUMENT ->
                    documentPicker.launch(DocumentFormat.PICKABLE_MIME_TYPES.toTypedArray())
            }
        },
        onRemoveAttachment = viewModel::removeAttachment,
        onSend = viewModel::sendMessage,
        onStop = viewModel::cancelGeneration,
        modifier = modifier,
    )
}
