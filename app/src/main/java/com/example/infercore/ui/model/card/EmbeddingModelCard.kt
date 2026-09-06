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
import com.example.infercore.ui.components.Avatar
import com.example.infercore.ui.components.AvatarContent
import com.example.infercore.ui.components.BadgeChip
import com.example.infercore.ui.components.BadgeVariant
import com.example.infercore.ui.components.ProgressRing
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.formatSize

/**
 * The single embedding-model card, shared by the Models screen and the
 * Documents screen. Read-only apart from download / retry / delete — an
 * embedding model is never "selected" the way a chat model is.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmbeddingModelCard(
    model: ModelInfo,
    status: CatalogStatus,
    ready: Boolean,
    onDownload: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
) {
    val dimens = InferCoreTheme.dimens
    val scheme = MaterialTheme.colorScheme
    val colors = InferCoreTheme.colors

    val accent = when (status) {
        is CatalogStatus.Downloading, CatalogStatus.Starting -> scheme.primary
        is CatalogStatus.Failed -> scheme.error
        CatalogStatus.Installed -> if (ready) colors.success else null
        else -> null
    }
    val border = BorderStroke(
        dimens.borderThin,
        (accent ?: scheme.outlineVariant).copy(
            alpha = if (accent != null) InferCoreTheme.alpha.emphasis else InferCoreTheme.alpha.soft,
        ),
    )

    ModelCardScaffold(
        modifier = modifier,
        border = border,
        leading = {
            Avatar(
                AvatarContent.Glyph(
                    icon = AppIcons.Extension,
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ),
            )
        },
        trailing = {
            EmbeddingModelAction(
                status = status,
                ready = ready,
                onDownload = onDownload,
                onRetry = onRetry,
                onDelete = onDelete,
            )
        },
    ) {
        Text(
            "EMBEDDING MODEL",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
        Text(
            model.displayName,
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
            model.sizeBytes?.takeIf { it > 0 }?.let { BadgeChip(formatSize(it)) }
            model.quantization?.let { BadgeChip(it) }
            EmbeddingStatusChip(status, ready)
        }
    }
}

@Composable
private fun EmbeddingStatusChip(status: CatalogStatus, ready: Boolean) = when (status) {
    CatalogStatus.Installed ->
        if (ready) BadgeChip("Ready", variant = BadgeVariant.SUCCESS)
        else BadgeChip("Loading…", variant = BadgeVariant.WARNING)

    is CatalogStatus.Downloading -> BadgeChip("${status.percent}%", emphasis = true)
    CatalogStatus.Starting -> BadgeChip("Starting…")
    CatalogStatus.Paused -> BadgeChip("Paused")
    is CatalogStatus.Failed -> BadgeChip("Failed", variant = BadgeVariant.ERROR)
    CatalogStatus.Available -> Unit
}

@Composable
private fun EmbeddingModelAction(
    status: CatalogStatus,
    ready: Boolean,
    onDownload: () -> Unit,
    onRetry: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val dimens = InferCoreTheme.dimens
    when (status) {
        CatalogStatus.Available -> IconButton(
            onClick = onDownload,
            colors = IconButtonDefaults.filledTonalIconButtonColors(),
        ) {
            Icon(
                painterResource(AppIcons.Download),
                contentDescription = "Download embedding model",
                modifier = Modifier.size(dimens.iconSizeLg),
            )
        }

        CatalogStatus.Starting -> ProgressRing(progress = null)
        is CatalogStatus.Downloading -> ProgressRing(progress = status.fraction)

        CatalogStatus.Paused, is CatalogStatus.Failed -> IconButton(
            onClick = onRetry,
            colors = IconButtonDefaults.filledTonalIconButtonColors(),
        ) {
            Icon(
                painterResource(AppIcons.Refresh),
                contentDescription = "Retry",
                modifier = Modifier.size(dimens.iconSizeLg),
            )
        }

        CatalogStatus.Installed -> if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(
                    painterResource(AppIcons.Delete),
                    contentDescription = "Delete embedding model",
                    modifier = Modifier.size(dimens.iconSizeLg),
                )
            }
        } else {
            Icon(
                painterResource(if (ready) AppIcons.CheckCircle else AppIcons.Autorenew),
                contentDescription = if (ready) "Ready" else "Loading",
                tint = if (ready) InferCoreTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(dimens.iconSizeLg),
            )
        }
    }
}
