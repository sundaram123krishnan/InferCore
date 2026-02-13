package com.example.infercore.ui.model.feature

import com.example.infercore.core.DispatcherProvider
import com.example.infercore.domain.model.DataResult
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.domain.model.ModelQuery
import com.example.infercore.domain.usecase.model.SearchModelsUseCase
import com.example.infercore.ui.model.SearchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ModelSearchState(
    val availableModels: List<ModelInfo> = emptyList(),
    val searchState: SearchState = SearchState.Idle
)

class ModelSearchFeature(
    private val searchModels: SearchModelsUseCase,
    private val dispatchers: DispatcherProvider
) {
    private val _state = MutableStateFlow(ModelSearchState())
    val state: StateFlow<ModelSearchState> = _state.asStateFlow()

    fun searchModels(query: ModelQuery, scope: CoroutineScope) {
        val current = _state.value
        if (current.searchState is SearchState.Loading) {
            return
        }

        _state.update { it.copy(searchState = SearchState.Loading) }

        scope.launch(dispatchers.io) {
            val result = searchModels(query)
            withContext(dispatchers.main) {
                when (result) {
                    is DataResult.Success -> {
                        _state.update {
                            it.copy(
                                availableModels = result.value,
                                searchState = SearchState.Idle
                            )
                        }
                    }

                    is DataResult.Failure -> {
                        _state.update {
                            it.copy(searchState = SearchState.Failed(result.error.message))
                        }
                    }
                }
            }
        }
    }
}
