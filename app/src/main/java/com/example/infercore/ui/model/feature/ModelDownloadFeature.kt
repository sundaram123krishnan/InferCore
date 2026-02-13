package com.example.infercore.ui.model.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.ModelDownloadRequest
import com.example.infercore.domain.usecase.model.DownloadModelUseCase
import com.example.infercore.ui.model.DownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ModelDownloadState(
    val downloadState: DownloadState = DownloadState.Idle
)

class ModelDownloadFeature(
    private val downloadModel: DownloadModelUseCase,
    private val dispatchers: DispatcherProvider
) {
    private val _state = MutableStateFlow(ModelDownloadState())
    val state: StateFlow<ModelDownloadState> = _state.asStateFlow()

    fun downloadModel(request: ModelDownloadRequest, scope: CoroutineScope) {
        _state.update { it.copy(downloadState = DownloadState.Idle) }

        scope.launch(dispatchers.io) {
            val result = downloadModel(request)
            withContext(dispatchers.main) {
                when (result) {
                    is DataResult.Success -> {
                        _state.update {
                            it.copy(downloadState = DownloadState.InProgress(result.value.downloadId))
                        }
                    }

                    is DataResult.Failure -> {
                        _state.update {
                            it.copy(downloadState = DownloadState.Failed(result.error.message))
                        }
                    }
                }
            }
        }
    }
}
