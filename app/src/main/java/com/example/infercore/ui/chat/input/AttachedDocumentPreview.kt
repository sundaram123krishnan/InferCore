package com.example.infercore.ui.chat.input

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.infercore.domain.rag.DocumentIngestState
import com.example.infercore.domain.rag.IngestFailure
import com.example.infercore.ui.chat.attachment.AttachmentStatus
import com.example.infercore.ui.chat.attachment.DocumentAttachment
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

/** The chip above the input showing an attached document and its live ingest state. */
@Composable
fun AttachedDocumentPreview(
    attachment: DocumentAttachment,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = InferCoreTheme.dimens
    val colors = InferCoreTheme.colors
    val scheme = MaterialTheme.colorScheme

    Surface(
        shape = InferCoreTheme.shapes.chip,
        color = scheme.surfaceContainerHighest,
        border = BorderStroke(dimens.borderThin, scheme.outlineVariant.copy(alpha = InferCoreTheme.alpha.subtle)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = dimens.spaceMd, vertical = dimens.spaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimens.spaceMd),
        ) {
            Icon(
                painterResource(AppIcons.FileOpen),
                contentDescription = null,
                tint = when (attachment.status) {
                    AttachmentStatus.FAILED -> colors.statusError
                    AttachmentStatus.READY -> colors.statusReady
                    AttachmentStatus.PROCESSING -> scheme.onSurfaceVariant
                },
                modifier = Modifier.size(dimens.iconSizeMd),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = attachment.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = attachment.statusLabel(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (attachment.status == AttachmentStatus.FAILED) colors.statusError else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
                attachment.embedProgress?.let { progress ->
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = dimens.spaceXxs),
                    )
                }
            }
            Icon(
                painterResource(AppIcons.Close),
                contentDescription = "Remove attachment",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .size(dimens.iconSizeMd)
                    .clickable(onClick = onRemove),
            )
        }
    }
}

private fun DocumentAttachment.statusLabel(): String = when (val state = ingest) {
    DocumentIngestState.Queued -> "Queued…"
    DocumentIngestState.ExtractingText -> "Reading…"
    DocumentIngestState.Chunking -> "Preparing…"
    is DocumentIngestState.Embedding -> "Indexing ${state.embedded}/${state.total}"
    DocumentIngestState.Indexing -> "Finishing…"
    DocumentIngestState.Ready -> "Ready for search"
    is DocumentIngestState.Failed -> when (state.reason) {
        IngestFailure.NO_EXTRACTABLE_TEXT -> "No readable text"
        IngestFailure.UNSUPPORTED_FORMAT -> "Unsupported file"
        IngestFailure.EMBEDDING_MODEL_UNAVAILABLE -> "Embedding model needed"
        IngestFailure.UNREADABLE_SOURCE -> "Couldn't read file"
        else -> "Failed"
    }
}
