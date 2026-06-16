package com.example.infercore.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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

@Composable
fun ShimmerCard(modifier: Modifier = Modifier) {
    val dimens = InferCoreTheme.dimens
    val colors = InferCoreTheme.colors
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateX by transition.animateFloat(
        initialValue = -300f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = InferCoreTheme.motion.slow, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_x",
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(colors.shimmerBase, colors.shimmerHighlight, colors.shimmerBase),
        start = Offset(translateX, 0f),
        end = Offset(translateX + 300f, 0f),
    )

    InferCoreCard(color = colors.shimmerBase, modifier = modifier) {
        Column(modifier = Modifier.padding(dimens.cardPadding)) {
            Box(
                modifier = Modifier
                    .width(dimens.shimmerBarWidthShort)
                    .height(dimens.shimmerBarHeight)
                    .clip(InferCoreTheme.shapes.chip)
                    .background(shimmerBrush),
            )
            Spacer(Modifier.height(dimens.spaceXs))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(dimens.shimmerBarHeight)
                    .clip(InferCoreTheme.shapes.chip)
                    .background(shimmerBrush),
            )
            Spacer(Modifier.height(dimens.spaceSm))
            Box(
                modifier = Modifier
                    .width(dimens.shimmerBarWidthLong)
                    .height(dimens.shimmerBarHeight)
                    .clip(InferCoreTheme.shapes.chip)
                    .background(shimmerBrush),
            )
        }
    }
}
