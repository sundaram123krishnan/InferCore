package com.example.infercore.ui.model.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.example.infercore.domain.model.DownloadState
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.components.EmptyState
import com.example.infercore.ui.components.SectionHeader
import com.example.infercore.ui.components.ShimmerCard
import com.example.infercore.ui.model.SearchState
import com.example.infercore.ui.model.card.CatalogCard
import com.example.infercore.ui.model.card.catalogStatusOf

fun LazyListScope.searchResultsSection(
    query: String, state: SearchState,
    downloads: Map<String, DownloadState>, installedIds: Set<String>,
    onDownload: (ModelInfo) -> Unit,
    onResume: (ModelInfo) -> Unit,
) {
    when (state) {
        SearchState.Idle -> Unit

        SearchState.Loading -> {
            item(key = "header_searching") { SectionHeader("Searching...") }
            items(1, key = { "shimmer_$it" }) { ShimmerCard(modifier = Modifier.fillMaxWidth()) }
        }

        is SearchState.Loaded -> state.result.fold(
            onSuccess = { results ->
                resultRows(query, results, downloads, installedIds, onDownload, onResume)
            },
            onFailure = { error -> errorRow(error) },
        )
    }
}

private fun LazyListScope.resultRows(
    query: String, results: List<ModelInfo>,
    downloads: Map<String, DownloadState>,
    installedIds: Set<String>,
    onDownload: (ModelInfo) -> Unit,
    onResume: (ModelInfo) -> Unit,
) {
    if (results.isEmpty()) {
        if (query.isNotBlank()) {
            item(key = "no_results") {
                EmptyState(
                    icon = Icons.Outlined.SearchOff,
                    title = "No results",
                    description = "No GGUF models found for \"$query\"",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        return
    }

    item(key = "header_search") { SectionHeader("Search results (${results.size})") }
    items(results, key = { "search:${it.id}" }) { info ->
        AnimatedVisibility(visible = true, enter = fadeIn() + expandVertically()) {
            CatalogCard(
                info = info,
                status = catalogStatusOf(info.id, downloads, installedIds),
                onDownload = { onDownload(info) },
                onResume = { onResume(info) },
            )
        }
    }
}

private fun LazyListScope.errorRow(error: Throwable) {
    item(key = "search_error") {
        Text(
            error.message ?: "Search failed",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
