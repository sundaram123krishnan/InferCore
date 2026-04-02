package com.example.infercore.ui.navigation.topbar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.infercore.ui.navigation.topbar.components.InferenceModeChip
import com.example.infercore.ui.navigation.topbar.components.StatusIcon
import com.example.infercore.ui.theme.InferCoreTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InferCoreTopBar(
    state: TopBarUiState, onAction: (TopBarAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = InferCoreTheme.dimens

    TopAppBar(
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        navigationIcon = {
            IconButton(onClick = { onAction(TopBarAction.OpenMenu) }) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Open menu",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                StatusIcon(
                    inferenceState = state.inferenceState,
                    modifier = Modifier.size(dimens.iconSizeMd),
                )
                Spacer(Modifier.width(dimens.spaceSm))
                Text(
                    text = state.modelName ?: "No model loaded",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (state.modelName != null)
                        MaterialTheme.colorScheme.onSurface
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        actions = {
            topBarActionItems.forEach { item ->
                when (item.component) {
                    TopBarComponent.InferenceModeChip -> InferenceModeChip(
                        inferenceMode = state.inferenceMode,
                        onClick = { onAction(item.action) },
                    )

                    TopBarComponent.IconButton -> IconButton(onClick = { onAction(item.action) }) {
                        item.icon?.let {
                            Icon(
                                imageVector = it,
                                contentDescription = item.contentDescription,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
    )
}
