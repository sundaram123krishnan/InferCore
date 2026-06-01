package com.example.infercore.ui.model.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.domain.model.displayFileName
import com.example.infercore.ui.components.BadgeChip
import com.example.infercore.ui.components.BadgeVariant
import com.example.infercore.ui.components.ProviderAvatar
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.formatProgressLine

@Composable
fun DownloadCard(
    state: DownloadState, onCancel: () -> Unit, onResume: () -> Unit, onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = InferCoreTheme.dimens
    val scheme = MaterialTheme.colorScheme
    val info = (state.source as? ModelSource.Url.HuggingFace)?.info
    val name = state.source.displayFileName

    val accent = when (state) {
        is DownloadState.Starting, is DownloadState.Downloading -> scheme.primary
        is DownloadState.Failed -> scheme.error
        is DownloadState.Completed -> InferCoreTheme.colors.success
        else -> null
    }
    val border = BorderStroke(
        dimens.borderThin,
        (accent ?: scheme.outlineVariant).copy(alpha = if (accent != null) 0.6f else 0.4f),
    )

    val trailing: (@Composable () -> Unit)? = when (state) {
        is DownloadState.Starting, is DownloadState.Downloading -> ({
            IconButton(
                onClick = onCancel,
                modifier = Modifier.size(dimens.iconSizeXl),
                colors = IconButtonDefaults.iconButtonColors(contentColor = scheme.onSurfaceVariant),
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Cancel",
                    modifier = Modifier.size(dimens.iconSizeSm)
                )
            }
        })

        is DownloadState.Completed -> ({
            Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = "Completed",
                tint = InferCoreTheme.colors.success,
                modifier = Modifier.size(dimens.iconSizeLg),
            )
        })

        else -> null
    }

    val footer: (@Composable ColumnScope.() -> Unit)? = when (state) {
        is DownloadState.Starting -> ({
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                trackColor = scheme.surfaceContainerHighest,
            )
        })

        is DownloadState.Downloading -> ({
            LinearProgressIndicator(
                progress = { state.fraction },
                modifier = Modifier.fillMaxWidth(),
                trackColor = scheme.surfaceContainerHighest,
            )
            Spacer(Modifier.height(dimens.spaceXs))
            Text(
                text = formatProgressLine(state),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        })

        is DownloadState.Cancelled, is DownloadState.Failed -> ({
            StoppedActions(onResume = onResume, onDismiss = onDismiss)
        })

        else -> null
    }

    ModelCardScaffold(
        modifier = modifier,
        border = border,
        leading = {
            ProviderAvatar(
                iconUrl = info?.providerIconUrl, seed = state.id, label = name
            )
        },
        trailing = trailing,
        footer = footer,
    ) {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(dimens.spaceXs))
        DownloadStatus(state)
    }
}

@Composable
private fun DownloadStatus(state: DownloadState) {
    when (state) {
        is DownloadState.Starting -> BadgeChip("Connecting…")
        is DownloadState.Downloading -> BadgeChip("${state.percent}%", emphasis = true)
        is DownloadState.Cancelled -> BadgeChip("Paused")
        is DownloadState.Failed -> Text(
            text = state.message,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        is DownloadState.Completed -> BadgeChip("Done", variant = BadgeVariant.SUCCESS)
    }
}

@Composable
private fun StoppedActions(onResume: () -> Unit, onDismiss: () -> Unit) {
    val dimens = InferCoreTheme.dimens
    Row(horizontalArrangement = Arrangement.spacedBy(dimens.spaceXs)) {
        TextButton(onClick = onResume) {
            Icon(
                Icons.Outlined.Refresh,
                contentDescription = null,
                modifier = Modifier.size(InferCoreTheme.dimens.iconSizeSm)
            )
            Spacer(Modifier.width(dimens.spaceXs))
            Text("Resume")
        }
        TextButton(
            onClick = onDismiss,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Icon(
                Icons.Outlined.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(InferCoreTheme.dimens.iconSizeSm)
            )
            Spacer(Modifier.width(dimens.spaceXs))
            Text("Delete")
        }
    }
}
