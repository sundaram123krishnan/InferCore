package com.example.infercore.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.aggregateProgress
import com.example.infercore.ui.util.formatPercent

@Composable
fun DownloadStrip(
    downloads: Map<String, DownloadState>, onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val active = downloads.values.filterIsInstance<DownloadState.Downloading>()
    val starting = downloads.values.filterIsInstance<DownloadState.Starting>()
    val visible = active.isNotEmpty() || starting.isNotEmpty()

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier,
    ) {
        val count = active.size + starting.size
        val aggregate = aggregateProgress(active)
        val percent = if (active.isNotEmpty()) " (${formatPercent(aggregate)})" else ""

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(InferCoreTheme.dimens.spaceXxl)
                .clickable(onClick = onClick),
        ) {
            if (active.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { aggregate },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = InferCoreTheme.alpha.soft),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = InferCoreTheme.alpha.soft),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
            }

            Text(
                text = "Downloading $count item${if (count != 1) "s" else ""}...$percent",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
