package com.example.infercore.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferCoreCard(
    modifier: Modifier = Modifier, shape: Shape = InferCoreTheme.shapes.card,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: BorderStroke? = null,
    shadowElevation: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = shape,
        color = color,
        border = border,
        shadowElevation = shadowElevation,
        modifier = modifier,
    ) {
        content()
    }
}
