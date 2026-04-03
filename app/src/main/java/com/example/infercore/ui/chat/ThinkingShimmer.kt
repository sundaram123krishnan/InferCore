package com.example.infercore.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.example.infercore.ui.theme.InferCoreTheme


// TODO: I think this should be improved, shimmer on top of text instead of just boxes??
@Composable
fun ThinkingShimmer(modifier: Modifier = Modifier) {

    val colors = InferCoreTheme.colors
    val dimens = InferCoreTheme.dimens
    val shapes = InferCoreTheme.shapes

    val transition = rememberInfiniteTransition(label = "thinking_shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "thinking_shimmer_shift",
    )

    val shimmer = Brush.linearGradient(
        colors = listOf(colors.shimmerBase, colors.shimmerHighlight, colors.shimmerBase),
        start = Offset(0f, 0f),
        end = Offset(220f + (220f * shift), 0f),
    )

    Column(modifier = modifier.padding(vertical = dimens.spaceXs)) {
        Box(
            modifier = Modifier
                .width(dimens.shimmerBarWidthLong)
                .height(dimens.shimmerBarHeight)
                .clip(shapes.chip)
                .background(shimmer),
        )
        Box(
            modifier = Modifier
                .padding(top = dimens.spaceSm)
                .width(dimens.shimmerBarWidthShort)
                .height(dimens.shimmerBarHeight)
                .clip(shapes.chip)
                .background(shimmer),
        )
    }
}
