package com.example.infercore.ui.model

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.infercore.domain.inference.InferenceState
import java.io.File

@Composable
fun ModelScreen(
    modifier: Modifier = Modifier,
    viewModel: ModelViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val tokens = ModelScreenDefaults.tokens

    val previousState = remember { mutableStateOf<InferenceState?>(null) }
    LaunchedEffect(uiState.inferenceState) {
        val prior = previousState.value
        val current = uiState.inferenceState
        if (prior is InferenceState.Loading && current is InferenceState.Ready) {
            val name = File(uiState.modelPath).name.ifBlank { "Model" }
            Toast.makeText(context, "$name loaded", Toast.LENGTH_SHORT).show()
        }
        previousState.value = current
    }

    Column(
        modifier = modifier
            .padding(tokens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing)
    ) {
        ModelControlSection(
            uiState = uiState,
            onModelSelected = viewModel::selectLocalModel,
            tokens = tokens
        )
    }
}
