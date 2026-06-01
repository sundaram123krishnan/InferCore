package com.example.infercore.ui.model

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.PopupProperties
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.components.BadgeChip
import com.example.infercore.ui.components.ProviderAvatar
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.ModelClassifier
import com.example.infercore.ui.util.shortName

@Composable
fun LocalModelPicker(
    installedModels: List<ModelInfo>, selectedModelPath: String?,
    onModelSelected: (ModelInfo) -> Unit,
    modifier: Modifier = Modifier,
    onBrowseModels: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    val chatModels = installedModels.filter {
        ModelClassifier.resolveInferenceMode(it.fileName) != InferenceMode.TOOL_CALLING
    }

    val dimens = InferCoreTheme.dimens
    val shapes = InferCoreTheme.shapes
    val scheme = MaterialTheme.colorScheme

    val selected = chatModels.firstOrNull { it.localPath == selectedModelPath }
    val isEmpty = chatModels.isEmpty()
    val isAddState = isEmpty && onBrowseModels != null

    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")

    val borderColor = when {
        selected != null -> scheme.primary.copy(alpha = 0.45f)
        else -> scheme.outlineVariant.copy(alpha = 0.5f)
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = shapes.card,
            color = scheme.surfaceContainerLowest,
            border = BorderStroke(dimens.borderThin, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = dimens.spaceSm),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isEmpty || onBrowseModels != null) {
                        if (isAddState) onBrowseModels() else expanded = true
                    }
                    .padding(horizontal = dimens.spaceMd, vertical = dimens.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    isAddState -> LeadingGlyph(
                        Icons.Outlined.Add,
                        scheme.tertiaryContainer,
                        scheme.onTertiaryContainer
                    )

                    selected != null -> ProviderAvatar(
                        iconUrl = selected.providerIconUrl,
                        seed = selected.id,
                        label = selected.shortName(),
                    )

                    else -> LeadingGlyph(
                        Icons.Rounded.KeyboardArrowDown,
                        scheme.surfaceContainerHigh,
                        scheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(dimens.spaceMd))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isAddState -> "Add models"
                            selected != null -> selected.shortName()
                            else -> "Select a model"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isAddState) scheme.tertiary else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    selected?.quantization?.let { quant ->
                        Spacer(Modifier.height(dimens.spaceXxs))
                        BadgeChip(quant)
                    }
                }

                if (!isAddState) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(dimens.iconSizeLg)
                            .rotate(chevronRotation),
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            properties = PopupProperties(focusable = true, usePlatformDefaultWidth = true),
        ) {
            chatModels.forEach { model ->
                val isSelected = model.localPath == selectedModelPath
                DropdownMenuItem(
                    leadingIcon = {
                        ProviderAvatar(
                            iconUrl = model.providerIconUrl,
                            seed = model.id,
                            label = model.shortName(),
                            size = dimens.spaceXxxl,
                        )
                    },
                    text = {
                        Text(
                            model.shortName(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = "Selected",
                                tint = scheme.primary,
                                modifier = Modifier.size(dimens.iconSizeMd),
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onModelSelected(model)
                    },
                )
            }
        }
    }
}

@Composable
private fun LeadingGlyph(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    background: androidx.compose.ui.graphics.Color,
    tint: androidx.compose.ui.graphics.Color,
) {
    val dimens = InferCoreTheme.dimens
    Box(
        modifier = Modifier
            .size(dimens.spaceXxxl + dimens.spaceSm)
            .clip(InferCoreTheme.shapes.button)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(dimens.iconSizeMd)
        )
    }
}
