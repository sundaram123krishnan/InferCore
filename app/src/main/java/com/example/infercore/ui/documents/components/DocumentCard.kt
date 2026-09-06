package com.example.infercore.ui.documents.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.RagDocument
import com.example.infercore.ui.components.Avatar
import com.example.infercore.ui.components.AvatarContent
import com.example.infercore.ui.components.BadgeChip
import com.example.infercore.ui.documents.badgeVariant
import com.example.infercore.ui.documents.formatLabel
import com.example.infercore.ui.documents.statusText
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.model.card.ModelCardScaffold
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.formatSize

/** A document in the library — same card language as `InstalledCard`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentCard(
    document: RagDocument,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = InferCoreTheme.dimens
    val scheme = MaterialTheme.colorScheme
    val failed = document.ingest is DocumentIngestState.Failed
    val progress = document.ingest as? DocumentIngestState.Embedding

    val border = BorderStroke(
        dimens.borderThin,
        (if (failed) scheme.error else scheme.outlineVariant).copy(
            alpha = if (failed) InferCoreTheme.alpha.emphasis else InferCoreTheme.alpha.soft,
        ),
    )

    ModelCardScaffold(
        modifier = modifier,
        border = border,
        leading = {
            Avatar(
                AvatarContent.Glyph(
                    icon = AppIcons.FileOpen,
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                ),
            )
        },
        trailing = {
            IconButton(
                onClick = onDelete,
                colors = IconButtonDefaults.iconButtonColors(contentColor = scheme.error),
            ) {
                Icon(
                    painterResource(AppIcons.Delete),
                    contentDescription = "Delete ${document.title}",
                    modifier = Modifier.size(dimens.iconSizeLg),
                )
            }
        },
        footer = progress?.let {
            {
                LinearProgressIndicator(
                    progress = { it.fraction },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        Text(
            document.title,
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
            BadgeChip(document.formatLabel())
            document.sizeBytes.takeIf { it > 0 }?.let { BadgeChip(formatSize(it)) }
            BadgeChip(
                document.ingest.statusText(document.chunkCount),
                variant = document.ingest.badgeVariant(),
            )
        }
    }
}
