package com.example.infercore.ui.documents

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.infercore.domain.rag.RagDocument
import com.example.infercore.ui.components.ConfirmDialog
import com.example.infercore.ui.components.EmptyState
import com.example.infercore.ui.components.ScreenScaffold
import com.example.infercore.ui.components.SectionHeader
import com.example.infercore.ui.components.SwipeToDismissCard
import com.example.infercore.ui.documents.components.DocumentCard
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.model.sections.embeddingModelSection

@Composable
fun DocumentsScreen(
    modifier: Modifier = Modifier,
    viewModel: DocumentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<RagDocument?>(null) }

    ScreenScaffold(
        title = "Documents",
        subtitle = "Attach a text, Markdown or PDF file in chat and InferCore can answer from it.",
        modifier = modifier,
    ) {
        embeddingModelSection(
            installed = state.embeddingModel,
            recommended = viewModel.recommendedEmbeddingModel,
            ready = state.embeddingModelReady,
            download = state.embeddingDownload,
            onDownload = viewModel::downloadEmbeddingModel,
        )

        librarySection(
            documents = state.documents,
            totalPassages = state.totalPassages,
            onDelete = { pendingDelete = it },
        )
    }

    pendingDelete?.let { document ->
        ConfirmDialog(
            title = "Delete document?",
            message = "“${document.title}” will be removed from the corpus. This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.remove(document.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

private fun LazyListScope.librarySection(
    documents: List<RagDocument>,
    totalPassages: Int,
    onDelete: (RagDocument) -> Unit,
) {
    if (documents.isEmpty()) {
        item(key = "documents_empty") {
            EmptyState(
                icon = AppIcons.FileOpen,
                title = "No documents yet",
                description = "In a chat, tap the + button and choose a document. " +
                    "Every chat can then search across everything you add here.",
            )
        }
        return
    }

    item(key = "documents_header") {
        SectionHeader("Documents · ${documents.size}  ·  $totalPassages passages")
    }
    items(documents, key = { it.id.value }) { document ->
        SwipeToDismissCard(onDismiss = { onDelete(document) }) {
            DocumentCard(document = document, onDelete = { onDelete(document) })
        }
    }
}
