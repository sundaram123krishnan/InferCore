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
fun HeaderSection(title: String, subtitle: String) {
    val dimens = InferCoreTheme.dimens
    Column(modifier = Modifier.padding(horizontal = dimens.spaceLg)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(dimens.spaceXs))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(dimens.spaceXl))
}
