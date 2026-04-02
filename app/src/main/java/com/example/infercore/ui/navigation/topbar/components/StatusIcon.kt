package com.example.infercore.ui.navigation.topbar.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
            val transition = rememberInfiniteTransition(label = "generating_pulse")
            val alpha by transition.animateFloat(
                initialValue = 1f,
                targetValue = 0.4f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 800, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "generating_alpha",
            )
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Generating",
                tint = colors.statusReady,
                modifier = modifier.alpha(alpha),
            )
        }

        is InferenceState.Loading -> {
            CircularProgressIndicator(
                modifier = modifier,
                color = colors.statusLoading,
                strokeWidth = InferCoreTheme.dimens.spaceXxs,
            )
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
