package com.example.infercore.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferCoreCard(
    modifier: Modifier = Modifier, shape: Shape = InferCoreTheme.shapes.card,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = shape,
        color = color,
        modifier = modifier,
    ) {
        content()
    }
}
