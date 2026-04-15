package com.example.infercore.ui.chat.input

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun SendButton(
    inferenceState: InferenceState,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = InferCoreTheme.dimens
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer

    FloatingActionButton(
        onClick = when (inferenceState) {
            is InferenceState.Ready -> onSend
            else -> ({ })
        },
        modifier = modifier,
        shape = CircleShape,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        val gradient = Brush.linearGradient(listOf(primary, primaryContainer))

        Row(
            modifier = Modifier
                .size(dimens.actionButtonSize)
                .clip(CircleShape)
                .shadow(
                    elevation = dimens.elevationLow,
                    shape = CircleShape,
                    ambientColor = primary.copy(alpha = 0.6f),
                    spotColor = primary.copy(alpha = 0.6f),
                )
                .background(gradient),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            when (inferenceState) {
                is InferenceState.Switching,
                is InferenceState.Generating -> {
                    CircularProgressIndicator(
                        Modifier.size(dimens.iconSizeMd),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }

                is InferenceState.Loading,
                is InferenceState.Ready,
                is InferenceState.Idle,
                is InferenceState.Error -> {
                    Text(
                        "\u27A4",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}
