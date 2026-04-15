package com.example.infercore.ui.model

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.PopupProperties
import com.example.infercore.domain.inference.InferenceMode
import com.example.infercore.domain.model.LocalModel
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.ModelClassifier
import com.example.infercore.ui.util.resolveModelLabel

@Composable
fun LocalModelPicker(
    localModels: List<LocalModel>,
    selectedModelPath: String?,
    onModelSelected: (LocalModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    val chatModels = localModels.filter {
        ModelClassifier.resolveInferenceMode(it.name) != InferenceMode.TOOL_CALLING
    }

    val shapes = InferCoreTheme.shapes
    val dimens = InferCoreTheme.dimens
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)

    val label = resolveModelLabel(
        localModels = chatModels,
        selectedModelPath = selectedModelPath,
    )
    val indicatorColor = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    val iconColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            tonalElevation = dimens.elevationNone,
            shape = shapes.card,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(dimens.borderThin, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = dimens.spaceMd),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = chatModels.isNotEmpty()) { expanded = true }
                    .padding(horizontal = dimens.spaceMd, vertical = dimens.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(dimens.spaceXs)
                        .background(indicatorColor, CircleShape),
                )
                Spacer(Modifier.width(dimens.spaceSm))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor,
                )
                Spacer(Modifier.width(dimens.spaceSm))
                Text(
                    text = "\u25BE",
                    style = MaterialTheme.typography.bodySmall,
                    color = iconColor,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            properties = PopupProperties(usePlatformDefaultWidth = true),
        ) {
            chatModels.forEach { model ->
                DropdownMenuItem(
                    text = { Text(model.name) },
                    onClick = {
                        expanded = false
                        onModelSelected(model)
                    },
                )
            }
        }
    }
}
