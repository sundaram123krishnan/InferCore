package com.example.infercore.ui.model

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.infercore.ui.theme.AppShapeTokens


data class ModelScreenTokens(
    val screenPadding: Dp,
    val sectionSpacing: Dp,
    val headerPadding: Dp,
    val headerSpacing: Dp,
    val pickerMaxWidth: Dp,
    val headerShape: Shape
)

object ModelScreenDefaults {
    val tokens = ModelScreenTokens(
        screenPadding = 0.dp,
        sectionSpacing = 4.dp,
        headerPadding = 6.dp,
        headerSpacing = 10.dp,
        pickerMaxWidth = 250.dp,
        headerShape = AppShapeTokens.card
    )
}
