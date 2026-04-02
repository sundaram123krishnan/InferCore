package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import com.example.infercore.ui.theme.InferCoreTheme


@Immutable
data class ChatScreenTokens(
    val listContentPadding: PaddingValues,
    val messageSpacing: Dp,
    val inputPadding: PaddingValues,
    val inputSpacing: Dp,
    val inputElevation: Dp,
    val bubblePadding: PaddingValues,
    val bubbleMaxWidth: Dp,
)

val chatScreenTokens: ChatScreenTokens
    @Composable get() {
        val d = InferCoreTheme.dimens
        return ChatScreenTokens(
            listContentPadding = d.chatListPadding,
            messageSpacing = d.chatMessageSpacing,
            inputPadding = d.chatInputInnerPadding,
            inputSpacing = d.chatInputSpacing,
            inputElevation = d.elevationLow,
            bubblePadding = d.chatBubblePadding,
            bubbleMaxWidth = d.chatBubbleMaxWidth,
        )
    }
