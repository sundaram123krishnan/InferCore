package com.example.infercore.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object AppShapeTokens {
    val container = RoundedCornerShape(24.dp)
    val card = RoundedCornerShape(24.dp)
    val input = RoundedCornerShape(24.dp)
    val button = RoundedCornerShape(24.dp)
}

val AppCornerShape = AppShapeTokens.container

val InferCoreShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
