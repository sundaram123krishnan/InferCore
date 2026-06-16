package com.example.infercore.ui.navigation.drawer.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ChatHistorySection(label: String, modifier: Modifier = Modifier) {
    val dimens = InferCoreTheme.dimens
    Column(
        modifier = modifier.padding(horizontal = dimens.spaceLg, vertical = dimens.spaceMd),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(dimens.spaceSm))
        Text(
            text = "Chat history coming soon",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = InferCoreTheme.alpha.medium),
        )
    }
}
