package com.example.infercore.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferCoreLoader(
    modifier: Modifier = Modifier,
    size: Dp = InferCoreTheme.dimens.iconSizeMd,
    strokeWidth: Dp = InferCoreTheme.dimens.progressIndicatorStroke,
    color: Color = MaterialTheme.colorScheme.primary,
    progress: Float? = null,
) {
    if (progress == null) {
        CircularProgressIndicator(
            modifier = modifier.size(size),
            strokeWidth = strokeWidth,
            color = color,
        )
    } else {
        CircularProgressIndicator(
            progress = { progress },
            modifier = modifier.size(size),
            strokeWidth = strokeWidth,
            color = color,
        )
    }
}
