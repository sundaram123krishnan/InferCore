package com.example.infercore.ui.model

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.example.infercore.ui.theme.InferCoreTheme

@Immutable
data class ModelScreenTokens(
    val screenPadding: Dp,
    val sectionSpacing: Dp,
    val headerPadding: Dp,
    val headerSpacing: Dp,
    val pickerMaxWidth: Dp,
    val headerShape: Shape,
)

val modelScreenTokens: ModelScreenTokens
    @Composable get() {
        val d = InferCoreTheme.dimens
        val s = InferCoreTheme.shapes
        return ModelScreenTokens(
            screenPadding = d.screenPaddingHorizontal,
            sectionSpacing = d.spaceXs,
            headerPadding = d.spaceXs,
            headerSpacing = d.chatInputSpacing,
            pickerMaxWidth = d.modelPickerMaxWidth,
            headerShape = s.card,
        )
    }
