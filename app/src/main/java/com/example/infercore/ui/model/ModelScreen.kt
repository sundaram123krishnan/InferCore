package com.example.infercore.ui.model

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun ModelScreen(
    modifier: Modifier = Modifier,
    viewModel: ModelViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val tokens = ModelScreenDefaults.tokens

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(tokens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing)
    ) {
        ModelControlSection(
            uiState = uiState,
            onModelPathChange = viewModel::updateModelPath,
            onLoad = viewModel::loadModel,
            tokens = tokens
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelControlSection(
    uiState: ModelUiState,
    onModelPathChange: (String) -> Unit,
    onLoad: () -> Unit,
    tokens: ModelScreenTokens,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = tokens.headerShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(tokens.headerPadding),
            verticalArrangement = Arrangement.spacedBy(tokens.headerSpacing)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.headerSpacing)
            ) {
                OutlinedTextField(
                    value = uiState.modelPath,
                    onValueChange = onModelPathChange,
                    label = { Text("Model Path", fontSize = 10.sp) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = onLoad,
                    enabled = !uiState.isLoading
                ) {
                    Text("Load")
                }
            }

            Text(uiState.statusText, fontSize = 12.sp)
        }
    }
}

data class ModelScreenTokens(
    val screenPadding: Dp,
    val sectionSpacing: Dp,
    val headerPadding: Dp,
    val headerSpacing: Dp,
    val headerShape: Shape
)

object ModelScreenDefaults {
    val tokens = ModelScreenTokens(
        screenPadding = 12.dp,
        sectionSpacing = 12.dp,
        headerPadding = 12.dp,
        headerSpacing = 8.dp,
        headerShape = RoundedCornerShape(12.dp)
    )
}
