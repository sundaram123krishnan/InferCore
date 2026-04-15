package com.example.infercore.ui.navigation.topbar.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferenceModeIndicator(inferenceMode: InferenceMode, modifier: Modifier = Modifier) {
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

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isToolCalling) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(dimens.iconSizeSm),
        )
        Spacer(Modifier.width(dimens.spaceXs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
