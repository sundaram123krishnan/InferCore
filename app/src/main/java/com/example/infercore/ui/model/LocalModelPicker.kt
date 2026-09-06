package com.example.infercore.ui.model

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.PopupProperties
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.ui.components.Avatar
import com.example.infercore.ui.components.AvatarContent
import com.example.infercore.ui.components.BadgeChip
import com.example.infercore.ui.components.ProviderAvatar
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.shortName

@Composable
fun LocalModelPicker(
    models: List<InstalledModel.Chat>,
    selectedModelPath: String?,
    onModelSelected: (InstalledModel.Chat) -> Unit,
    modifier: Modifier = Modifier,
    onBrowseModels: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    val dimens = InferCoreTheme.dimens
    val shapes = InferCoreTheme.shapes
    val scheme = MaterialTheme.colorScheme

    val selected = models.firstOrNull { it.localPath == selectedModelPath }
    val isEmpty = models.isEmpty()
    val isAddState = isEmpty && onBrowseModels != null

    val chevronRotation by animateFloatAsState(
        if (expanded) InferCoreTheme.motion.chevronExpanded else InferCoreTheme.motion.chevronCollapsed,
        label = "chevron",
    )

    val borderColor = when {
        selected != null -> scheme.primary.copy(alpha = InferCoreTheme.alpha.muted)
        else -> scheme.outlineVariant.copy(alpha = InferCoreTheme.alpha.medium)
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
                    .padding(horizontal = dimens.spaceMd, vertical = dimens.spaceSm)
                    .heightIn(min = dimens.spaceXxxl + dimens.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    isAddState -> {
                        Avatar(
                            AvatarContent.Glyph(
                                icon = AppIcons.Add,
                                containerColor = scheme.tertiaryContainer,
                                contentColor = scheme.onTertiaryContainer,
                            ),
                        )
                        Spacer(Modifier.width(dimens.spaceMd))
                    }

                    selected != null -> {
                        ProviderAvatar(
                            iconUrl = selected.info.providerIconUrl,
                            seed = selected.info.id,
                            label = selected.info.shortName(),
                        )
                        Spacer(Modifier.width(dimens.spaceMd))
                    }

                    else -> {
                        Avatar(
                            AvatarContent.Glyph(
                                icon = AppIcons.DeployedCode,
                                containerColor = scheme.surfaceContainerHigh,
                                contentColor = scheme.onSurfaceVariant,
                            ),
                        )
                        Spacer(Modifier.width(dimens.spaceMd))
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isAddState -> "Add models"
                            selected != null -> selected.info.shortName()
                            else -> "Select a model"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isAddState) scheme.tertiary else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    selected?.info?.quantization?.let { quant ->
                        Spacer(Modifier.height(dimens.spaceXxs))
                        BadgeChip(quant)
                    }
                }

                if (!isAddState) {
                    Icon(
                        painterResource(AppIcons.KeyboardArrowDown),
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
            models.forEach { model ->
                val isSelected = model.localPath == selectedModelPath
                DropdownMenuItem(
                    leadingIcon = {
                        ProviderAvatar(
                            iconUrl = model.info.providerIconUrl,
                            seed = model.info.id,
                            label = model.info.shortName(),
                            size = dimens.spaceXxxl,
                        )
                    },
                    text = {
                        Text(
                            model.info.shortName(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(
                                painterResource(AppIcons.Check),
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
