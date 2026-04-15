package com.example.infercore.ui.navigation.topbar.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun StatusIcon(
    inferenceState: InferenceState,
    modifier: Modifier = Modifier,
) {
    val colors = InferCoreTheme.colors

    when (inferenceState) {
        is InferenceState.Ready -> {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Ready",
                tint = colors.statusReady,
                modifier = modifier,
            )
        }

        is InferenceState.Generating -> {
            GeneratingDots(color = colors.statusReady, modifier = modifier)
        }

        is InferenceState.Loading -> {
            CircularProgressIndicator(
                modifier = modifier,
                color = colors.statusLoading,
                strokeWidth = InferCoreTheme.dimens.spaceXxs,
            )
        }

        is InferenceState.Switching -> {
            StatusIcon(inferenceState = inferenceState.phase, modifier = modifier)
        }

        is InferenceState.Error -> {
            Icon(
                imageVector = Icons.Outlined.Cancel,
                contentDescription = "Error",
                tint = colors.statusError,
                modifier = modifier,
            )
        }

        is InferenceState.Idle -> {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = "No model",
                tint = colors.statusIdle,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun GeneratingDots(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "generating_dots")
    val bounce0 by transition.animateFloat(
        initialValue = 0f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot_0",
    )
    val bounce1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 400, delayMillis = 130, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot_1",
    )
    val bounce2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 400, delayMillis = 260, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot_2",
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(bounce0, bounce1, bounce2).forEach { offsetY ->
            Surface(
                color = color,
                shape = CircleShape,
                modifier = Modifier
                    .size(4.dp)
                    .offset(y = offsetY.dp),
                content = {},
            )
        }
    }
}
