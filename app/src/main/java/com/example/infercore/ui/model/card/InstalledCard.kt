package com.example.infercore.ui.model.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.modality
import com.example.infercore.ui.components.BadgeChip
import com.example.infercore.ui.components.BadgeVariant
import com.example.infercore.ui.components.ProviderAvatar
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstalledCard(
    info: ModelInfo, isLoaded: Boolean, onDelete: () -> Unit, modifier: Modifier = Modifier
) {
    val dimens = InferCoreTheme.dimens
    val scheme = MaterialTheme.colorScheme
    val border = BorderStroke(
        if (isLoaded) dimens.borderMedium else dimens.borderThin,
        if (isLoaded) scheme.primary.copy(alpha = InferCoreTheme.alpha.strong)
        else scheme.outlineVariant.copy(alpha = InferCoreTheme.alpha.soft),
    )

    ModelCardScaffold(
        modifier = modifier,
        border = border,
        leading = {
            ProviderAvatar(
                iconUrl = info.providerIconUrl, seed = info.id, label = info.fileName
            )
        },
        trailing = {
            IconButton(
                onClick = onDelete,
                colors = IconButtonDefaults.iconButtonColors(contentColor = scheme.error),
            ) {
                Icon(
                    painterResource(AppIcons.Delete),
                    contentDescription = "Delete",
                    modifier = Modifier.size(dimens.iconSizeLg)
                )
            }
        },
    ) {
        Text(
            info.fileName,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(dimens.spaceXs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(dimens.spaceXs),
            verticalArrangement = Arrangement.spacedBy(dimens.spaceXxs),
        ) {
            ModelMetaChips(info.sizeBytes, info.quantization, modality = info.modality)
            if (isLoaded) BadgeChip("Loaded", variant = BadgeVariant.SUCCESS)
        }
    }
}
