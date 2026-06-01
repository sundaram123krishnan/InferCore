package com.example.infercore.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun StatusChip(
    label: String?, modifier: Modifier = Modifier, emphasis: Boolean = false,
    variant: BadgeVariant = BadgeVariant.DEFAULT,
) {
    if (label.isNullOrBlank()) return
    BadgeChip(text = label, modifier = modifier, emphasis = emphasis, variant = variant)
}
