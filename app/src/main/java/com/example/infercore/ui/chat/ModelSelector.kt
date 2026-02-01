package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelector(
    availableModels: List<LocalModel>,
    selectedModelPath: String?,
    isModelLoading: Boolean,
    onModelSelected: (LocalModel) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val isEnabled = availableModels.isNotEmpty() && !isModelLoading
    val selectedModel = availableModels.firstOrNull { it.path == selectedModelPath }
    val selectionLabel = when {
        availableModels.isEmpty() -> "No local models found"
        isModelLoading && selectedModel != null -> "Loading ${selectedModel.name}..."
        selectedModel != null -> selectedModel.name
        else -> "Select a model"
    }

    ExposedDropdownMenuBox(
        expanded = expanded && isEnabled,
        onExpandedChange = { expanded = !expanded && isEnabled },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectionLabel,
            onValueChange = {},
            readOnly = true,
            enabled = isEnabled,
            label = { Text("Model") },
            trailingIcon = {
                if (isModelLoading) {
                    CircularProgressIndicator(Modifier.size(18.dp))
                } else {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded && isEnabled,
            onDismissRequest = { expanded = false }
        ) {
            availableModels.forEach { model ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(model.name) },
                    onClick = {
                        expanded = false
                        onModelSelected(model)
                    }
                )
            }
        }
    }
}