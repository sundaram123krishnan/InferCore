package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
        listContentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        messageSpacing = 6.dp,
        inputPadding = 10.dp,
        inputSpacing = 10.dp,
        inputElevation = 2.dp,
        bubbleCornerRadius = 24.dp,
        bubbleTailRadius = 12.dp,
        bubblePadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        bubbleMaxWidth = 320.dp
    )
}
