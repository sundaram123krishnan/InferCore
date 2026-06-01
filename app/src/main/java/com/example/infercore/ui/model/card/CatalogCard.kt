package com.example.infercore.ui.model.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.components.BadgeVariant
import com.example.infercore.ui.components.ProgressRing
import com.example.infercore.ui.components.ProviderAvatar
import com.example.infercore.ui.components.StatusChip
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.ParsedModelId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogCard(
    info: ModelInfo, status: CatalogStatus, onDownload: () -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
    variant: CatalogVariant = CatalogVariant.Standard,
) {
    val dimens = InferCoreTheme.dimens
    val scheme = MaterialTheme.colorScheme
    val parsed = remember(info.id) { ParsedModelId.from(info.id) }

    val variantAccent: Color? = when (variant) {
        CatalogVariant.Standard -> null
        CatalogVariant.ToolCall -> scheme.tertiary
    }
    val showProvider = when (variant) {
        CatalogVariant.Standard -> true
        CatalogVariant.ToolCall -> false
    }
    val statusAccent: Color? = when (status) {
        CatalogStatus.Starting, is CatalogStatus.Downloading -> scheme.primary
        is CatalogStatus.Failed -> scheme.error
        CatalogStatus.Available, CatalogStatus.Installed, CatalogStatus.Paused -> null
    }
    val accent = variantAccent ?: statusAccent
    val emphasized = variantAccent != null

    val border = BorderStroke(
        if (emphasized) dimens.borderMedium else dimens.borderThin,
        (accent ?: scheme.outlineVariant).copy(
            alpha = when {
                emphasized -> 0.8f
                accent != null -> 0.6f
                else -> 0.4f
            },
        ),
    )
    val container = scheme.surfaceContainerLow

    ModelCardScaffold(
        modifier = modifier,
        border = border,
        containerColor = container,
        leading = {
            ProviderAvatar(
                iconUrl = info.providerIconUrl,
                seed = info.id,
                label = parsed.modelName
            )
        },
        trailing = {
            CatalogTrailing(
                status = status,
                onDownload = onDownload,
                onResume = onResume
            )
        },
    ) {
        if (showProvider && parsed.provider.isNotBlank()) {
            Text(
                parsed.provider.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            parsed.modelName,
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
            ModelMetaChips(info.sizeBytes, info.quantization)
            CatalogStatusChip(status)
        }
    }
}

@Composable
private fun CatalogStatusChip(status: CatalogStatus) = when (status) {
    CatalogStatus.Installed -> StatusChip("Installed", variant = BadgeVariant.SUCCESS)
    CatalogStatus.Starting -> StatusChip("Starting…")
    is CatalogStatus.Downloading -> StatusChip("${status.percent}%", emphasis = true)
    CatalogStatus.Paused -> StatusChip("Paused")
    is CatalogStatus.Failed -> StatusChip("Failed")
    CatalogStatus.Available -> StatusChip(null)
}

@Composable
private fun CatalogTrailing(status: CatalogStatus, onDownload: () -> Unit, onResume: () -> Unit) {
    when (status) {
        CatalogStatus.Available -> IconButton(
            onClick = onDownload,
            colors = IconButtonDefaults.filledTonalIconButtonColors(),
        ) {
            Icon(
                Icons.Outlined.Download,
                contentDescription = "Download",
                modifier = Modifier.size(InferCoreTheme.dimens.iconSizeLg)
            )
        }

        CatalogStatus.Installed -> Icon(
            Icons.Outlined.CheckCircle,
            contentDescription = "Installed",
            tint = InferCoreTheme.colors.success,
            modifier = Modifier.size(InferCoreTheme.dimens.iconSizeLg),
        )

        CatalogStatus.Starting -> ProgressRing(progress = null)

        is CatalogStatus.Downloading -> ProgressRing(progress = status.fraction)

        CatalogStatus.Paused, is CatalogStatus.Failed -> IconButton(
            onClick = onResume,
            colors = IconButtonDefaults.filledTonalIconButtonColors(),
        ) {
            Icon(
                Icons.Outlined.Refresh,
                contentDescription = "Resume",
                modifier = Modifier.size(InferCoreTheme.dimens.iconSizeLg)
            )
        }
    }
}
