package com.example.infercore.ui.model

import com.example.infercore.domain.model.ModelInfo

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Loaded(val result: Result<List<ModelInfo>>) : SearchState
}
