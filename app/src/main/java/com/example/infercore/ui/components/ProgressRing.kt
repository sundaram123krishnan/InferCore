package com.example.infercore.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ProgressRing(
    progress: Float?, modifier: Modifier = Modifier,
    ringSize: Dp = InferCoreTheme.dimens.progressRingSize,
    indicatorSize: Dp = InferCoreTheme.dimens.progressIndicatorSize,
    strokeWidth: Dp = InferCoreTheme.dimens.progressIndicatorStroke,
) {
    Box(modifier = modifier.size(ringSize), contentAlignment = Alignment.Center) {
        if (progress == null) {
            CircularProgressIndicator(
                modifier = Modifier.size(indicatorSize),
                strokeWidth = strokeWidth
            )
        } else {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.size(indicatorSize),
                strokeWidth = strokeWidth,
            )
        }
    }
}
