package com.example.infercore.ui.chat.bubble

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ThinkingIndicator(modifier: Modifier = Modifier) {
    val dimens = InferCoreTheme.dimens
    val motion = InferCoreTheme.motion
    val baseAlpha = InferCoreTheme.alpha.muted
    val color = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "thinking")

    Row(
        modifier = modifier.padding(vertical = dimens.spaceSm),
        horizontalArrangement = Arrangement.spacedBy(dimens.spaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val lift by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = motion.medium, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * motion.stagger),
                ),
                label = "dot_$index",
            )
            Box(
                modifier = Modifier
                    .size(dimens.statusDotSize)
                    .graphicsLayer {
                        translationY = -lift * dimens.spaceXs.toPx()
                        alpha = baseAlpha + (1f - baseAlpha) * lift
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
