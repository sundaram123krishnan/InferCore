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
import com.example.infercore.domain.model.InstalledModel
import com.example.infercore.ui.components.BadgeChip
import com.example.infercore.ui.components.BadgeVariant
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.model.LocalModelPicker
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.util.shortName

@Composable
fun ModelPickerSection(
    label: String,
    chatModels: List<InstalledModel.Chat>,
    selectedModelPath: String?,
    inferenceState: InferenceState,
    embeddingModel: InstalledModel.Embedding?,
    embeddingModelReady: Boolean,
    onModelSelected: (InstalledModel.Chat) -> Unit,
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
                    .padding(dimens.spaceXxs),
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
            models = chatModels,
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
        if (embeddingModel != null) {
            Spacer(Modifier.height(dimens.spaceMd))
            EmbeddingModelRow(model = embeddingModel, ready = embeddingModelReady)
        }
    }
}

@Composable
private fun EmbeddingModelRow(model: InstalledModel.Embedding, ready: Boolean) {
    val dimens = InferCoreTheme.dimens
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimens.spaceSm),
    ) {
        Icon(
            painterResource(AppIcons.Extension),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(dimens.iconSizeSm),
        )
        Text(
            text = model.info.shortName(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        BadgeChip(
            text = if (ready) "Ready" else "Loading…",
            variant = if (ready) BadgeVariant.SUCCESS else BadgeVariant.WARNING,
        )
    }
}
