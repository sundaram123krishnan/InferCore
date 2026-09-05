package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.infercore.ui.chat.input.ChatErrorText
import com.example.infercore.ui.chat.input.ChatInputBar
import com.example.infercore.ui.chat.list.ChatMessagesList
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
internal fun ChatScreenContent(
    state: ChatUiState, listState: LazyListState, tokens: ChatScreenTokens,
    onInputChange: (String) -> Unit,
    onAttachImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = InferCoreTheme.dimens

    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(Modifier.height(dimens.spaceLg))
        Box(modifier = Modifier
            .weight(1f)
            .fillMaxWidth()) {
            ChatMessagesList(
                messages = state.messages,
                listState = listState,
                tokens = tokens,
            )
        }
        ChatErrorText(
            message = state.lastError,
            modifier = Modifier.padding(horizontal = dimens.spaceSm),
        )
        ChatInputBar(
            inputText = state.inputText,
            inferenceState = state.inferenceState,
            attachment = state.attachment,
            canAttachImage = state.canAttachImage,
            onInputChange = onInputChange,
            onAttachImage = onAttachImage,
            onRemoveImage = onRemoveImage,
            onSend = onSend,
            onStop = onStop,
            tokens = tokens,
            modifier = Modifier.padding(
                PaddingValues(
                    start = dimens.spaceSm,
                    end = dimens.spaceSm,
                    bottom = dimens.spaceXs,
                ),
            ),
        )
        Spacer(Modifier.navigationBarsPadding())
    }
}
