package com.example.infercore.ui.navigation.drawer.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.domain.model.ModelInfo
import com.example.infercore.ui.icons.AppIcons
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .clickable(onClick = onBrowseModels)
                    .padding(vertical = dimens.spaceXxs, horizontal = dimens.spaceXxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimens.spaceXxs),
            ) {
                Text(
                    text = "Browse",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    painter = painterResource(AppIcons.ArrowOutward),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(dimens.iconSizeSm),
                )
            }
        }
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
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = InferCoreTheme.alpha.emphasis),
            )
        }
    }
}
