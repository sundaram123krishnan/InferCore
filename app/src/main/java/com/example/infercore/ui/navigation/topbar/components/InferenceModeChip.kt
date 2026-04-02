package com.example.infercore.ui.navigation.topbar.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferenceModeChip(
    inferenceMode: InferenceMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = InferCoreTheme.dimens
    val isToolCalling = inferenceMode == InferenceMode.TOOL_CALLING

    val label = when (inferenceMode) {
        InferenceMode.CHAT -> "Chat"
        InferenceMode.TOOL_CALLING -> "Tools"
    }
    val icon = when (inferenceMode) {
        InferenceMode.CHAT -> Icons.AutoMirrored.Filled.Chat
        InferenceMode.TOOL_CALLING -> Icons.Filled.Construction
    }

    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(dimens.iconSizeSm),
            )
        },
        shape = InferCoreTheme.shapes.chip,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = if (isToolCalling)
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
            else
                MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurface,
            leadingIconContentColor = if (isToolCalling)
                MaterialTheme.colorScheme.tertiary
            else
                MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = modifier.height(dimens.minTouchTarget / 1.5f),
    )
}
