package com.example.infercore.ui.navigation.topbar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.navigation.topbar.components.StatusIcon
import com.example.infercore.ui.theme.InferCoreTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InferCoreTopBar(
    state: TopBarUiState,
    onAction: (TopBarAction) -> Unit,
    modifier: Modifier = Modifier,
    toolsSelected: Boolean = false,
    menuItems: List<TopBarMenuItem> = topBarMenuItems,
) {
    val dimens = InferCoreTheme.dimens
    var menuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        navigationIcon = {
            IconButton(onClick = { onAction(TopBarAction.OpenMenu) }) {
                Icon(
                    painter = painterResource(AppIcons.Menu),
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
            IconButton(onClick = { onAction(TopBarAction.OpenTools) }) {
                Icon(
                    painter = painterResource(if (toolsSelected) AppIcons.BuildFilled else AppIcons.Build),
                    contentDescription = "Tools",
                    tint = if (toolsSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    painter = painterResource(AppIcons.MoreVert),
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                menuItems.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.label) },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(item.icon),
                                contentDescription = null,
                                modifier = Modifier.size(dimens.iconSizeMd),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onAction(item.action)
                        },
                    )
                }
            }
        },
    )
}
