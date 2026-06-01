package com.example.infercore.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ModelAvatar(
    seed: String, label: String, modifier: Modifier = Modifier,
    size: Dp = InferCoreTheme.dimens.avatarSize,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = listOf(
        scheme.primaryContainer to scheme.onPrimaryContainer,
        scheme.secondaryContainer to scheme.onSecondaryContainer,
        scheme.tertiaryContainer to scheme.onTertiaryContainer,
    )
    val (background, foreground) = palette[(seed.hashCode() and 0x7FFFFFFF) % palette.size]

    Box(
        modifier = modifier
            .size(size)
            .clip(InferCoreTheme.shapes.button)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = monogram(label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = foreground,
        )
    }
}

private fun monogram(label: String): String {
    val cleaned = label.trimStart().filter { it.isLetterOrDigit() }
    return cleaned.take(2).ifBlank { "?" }.replaceFirstChar { it.uppercase() }
}
