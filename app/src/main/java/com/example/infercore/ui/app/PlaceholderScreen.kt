package com.example.infercore.ui.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.infercore.ui.components.ScreenScaffold

@Composable
fun PlaceholderScreen(title: String) {
    ScreenScaffold(title = title) {
        item {
            Text(
                text = "Coming soon",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
