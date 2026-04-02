package com.example.infercore.ui.model

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
internal fun ModelControlSection(
    uiState: ModelUiState,
    onModelSelected: (LocalModel) -> Unit,
    tokens: ModelScreenTokens
) {
    Column(
        modifier = Modifier.padding(tokens.headerPadding),
        verticalArrangement = Arrangement.spacedBy(tokens.headerSpacing)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            LocalModelPicker(
                localModels = uiState.localModels,
                selectedModelPath = uiState.modelPath,
                onModelSelected = onModelSelected,
                modifier = Modifier.widthIn(max = tokens.pickerMaxWidth)
            )
        }
        if (uiState.inferenceState is InferenceState.Loading) {
            Text(
                text = "Loading model...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = InferCoreTheme.dimens.spaceSm),
                textAlign = TextAlign.Center
            )
        }
    }
}
