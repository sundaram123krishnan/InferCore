package com.example.infercore.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val InferCoreM3Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Immutable
data class InferCoreShapeTokens(
    val bubble: Shape = RoundedCornerShape(20.dp),
    val bubbleUser: Shape = RoundedCornerShape(
        topStart = 20.dp, topEnd = 20.dp,
        bottomStart = 20.dp, bottomEnd = 6.dp
    ),
    val bubbleAssistant: Shape = RoundedCornerShape(
        topStart = 6.dp, topEnd = 20.dp,
        bottomStart = 20.dp, bottomEnd = 20.dp
    ),
    val input: Shape = RoundedCornerShape(24.dp),
    val card: Shape = RoundedCornerShape(16.dp),
    val chip: Shape = RoundedCornerShape(8.dp),
    val codeBlock: Shape = RoundedCornerShape(8.dp),
    val bottomSheet: Shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    val button: Shape = RoundedCornerShape(12.dp),
    val dialog: Shape = RoundedCornerShape(20.dp),
    val thinkingBlock: Shape = RoundedCornerShape(12.dp),
    val drawer: Shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
)

val LocalInferCoreShapes = staticCompositionLocalOf { InferCoreShapeTokens() }
