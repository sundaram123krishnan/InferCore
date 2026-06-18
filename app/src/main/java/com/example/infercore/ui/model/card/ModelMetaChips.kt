package com.example.infercore.ui.model.card

import androidx.compose.runtime.Composable
import com.example.infercore.domain.model.ModelModality
import com.example.infercore.ui.components.BadgeChip
import com.example.infercore.ui.components.BadgeVariant
import com.example.infercore.ui.util.formatSize

@Composable
fun ModelMetaChips(
    sizeBytes: Long?, quantization: String?, modality: ModelModality = ModelModality.TEXT,
) {
    sizeBytes?.let { BadgeChip(formatSize(it), emphasis = true) }
    quantization?.let { BadgeChip(it) }
    if (modality == ModelModality.VISION) BadgeChip("Vision", variant = BadgeVariant.WARNING)
}
