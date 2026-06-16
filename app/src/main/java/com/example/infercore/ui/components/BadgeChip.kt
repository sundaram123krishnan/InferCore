package com.example.infercore.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.infercore.ui.theme.InferCoreTheme

enum class BadgeVariant { DEFAULT, SUCCESS, WARNING, ERROR }

@Composable
fun BadgeChip(
    text: String, modifier: Modifier = Modifier, emphasis: Boolean = false,
    variant: BadgeVariant = BadgeVariant.DEFAULT,
) {
    val bg = when {
        variant == BadgeVariant.SUCCESS -> InferCoreTheme.colors.success.copy(alpha = InferCoreTheme.alpha.fill)
        variant == BadgeVariant.WARNING -> InferCoreTheme.colors.warning.copy(alpha = InferCoreTheme.alpha.fill)
        variant == BadgeVariant.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = InferCoreTheme.alpha.fill)
        emphasis -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val fg = when {
        variant == BadgeVariant.SUCCESS -> InferCoreTheme.colors.success
        variant == BadgeVariant.WARNING -> InferCoreTheme.colors.warning
        variant == BadgeVariant.ERROR -> MaterialTheme.colorScheme.error
        emphasis -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .clip(InferCoreTheme.shapes.chip)
            .background(bg)
            .padding(
                horizontal = InferCoreTheme.dimens.spaceSm,
                vertical = InferCoreTheme.dimens.spaceXxs
            ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
        )
    }
}
