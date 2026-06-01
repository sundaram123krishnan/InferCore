package com.example.infercore.ui.model

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelSource
import com.example.infercore.ui.components.ConfirmDialog
import com.example.infercore.ui.model.card.PasteUrlDialog
import com.example.infercore.ui.model.sections.ModelImportActions
import com.example.infercore.ui.model.sections.ModelSearch
import com.example.infercore.ui.model.sections.downloadsSection
import com.example.infercore.ui.model.sections.emptyHomeSection
import com.example.infercore.ui.model.sections.installedModelsSection
import com.example.infercore.ui.model.sections.requiredModelSection
import com.example.infercore.ui.model.sections.searchResultsSection
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ModelScreen(modifier: Modifier = Modifier, viewModel: ModelViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val dimens = InferCoreTheme.dimens
    val installedIds = remember(uiState.installedModels) {
        uiState.installedModels.mapTo(HashSet()) { it.id }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}
    var notificationAsked by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.clearSearch() }

    val acquire: (ModelSource) -> Unit = { source ->
        if (!notificationAsked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationAsked = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.startAcquire(source)
    }

    var urlDialogOpen by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ModelInfo?>(null) }
    var dismissDownloadId by remember { mutableStateOf<String?>(null) }
    val safPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) acquire(ModelSource.LocalFile(uri.toString()))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = dimens.screenPaddingHorizontal,
            vertical = dimens.screenPaddingVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(dimens.spaceSm),
    ) {
        item(key = "search") {
            ModelSearch(query = uiState.searchQuery, onQueryChange = viewModel::setQuery)
        }
        item(key = "actions") {
            ModelImportActions(
                onPasteUrl = { urlDialogOpen = true },
                onImportFile = { safPicker.launch(arrayOf("*/*")) },
            )
        }
        downloadsSection(
            downloads = uiState.downloads,
            onCancel = viewModel::cancelDownload,
            onResume = viewModel::resumeDownload,
            onDismissRequested = { dismissDownloadId = it },
        )

        requiredModelSection(
            installedIds = installedIds,
            downloads = uiState.downloads,
            onDownload = { acquire(ModelSource.Url.HuggingFace(it)) },
            onResume = viewModel::resumeDownload,
        )

        searchResultsSection(
            query = uiState.searchQuery,
            state = uiState.searchState,
            downloads = uiState.downloads,
            installedIds = installedIds,
            onDownload = { acquire(ModelSource.Url.HuggingFace(it)) },
            onResume = { viewModel.resumeDownload(it.id) },
        )

        installedModelsSection(
            installedModels = uiState.installedModels,
            activeModelPath = uiState.session.modelPath,
            onDelete = { deleteTarget = it },
        )

        emptyHomeSection(
            visible = uiState.installedModels.isEmpty() &&
                uiState.searchQuery.isBlank() &&
                uiState.downloads.isEmpty(),
            topGap = dimens.spaceXxl,
        )
    }

    if (urlDialogOpen) {
        PasteUrlDialog(
            onConfirm = { url ->
                urlDialogOpen = false
                if (url.isNotBlank()) acquire(ModelSource.Url.External(url.trim()))
            },
            onDismiss = { urlDialogOpen = false },
        )
    }

    deleteTarget?.let { model ->
        ConfirmDialog(
            title = "Delete model?",
            message = "${model.fileName} will be permanently removed from this device.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteModel(model)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }

    dismissDownloadId?.let { id ->
        val fileName = id.substringAfterLast('/')
        ConfirmDialog(
            title = "Delete download?",
            message = "All progress for $fileName will be lost.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.dismissDownload(id)
                dismissDownloadId = null
            },
            onDismiss = { dismissDownloadId = null },
        )
    }
}
