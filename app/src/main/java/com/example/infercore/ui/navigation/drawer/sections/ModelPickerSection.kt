package com.example.infercore.ui.navigation.drawer.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.model.LocalModelPicker
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ModelPickerSection(
    label: String, installedModels: List<ModelInfo>,
    selectedModelPath: String?,
    inferenceState: InferenceState,
    onModelSelected: (ModelInfo) -> Unit,
    onBrowseModels: () -> Unit,
) {
    val dimens = InferCoreTheme.dimens
    Column(
        modifier = Modifier.padding(horizontal = dimens.spaceLg, vertical = dimens.spaceMd),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(dimens.spaceSm))
        LocalModelPicker(
            installedModels = installedModels,
            selectedModelPath = selectedModelPath,
            onModelSelected = onModelSelected,
            onBrowseModels = onBrowseModels,
        )
        if (inferenceState is InferenceState.Loading) {
            Spacer(Modifier.height(dimens.spaceXs))
            Text(
                text = "Loading model…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}
