package com.example.infercore.ui.navigation.topbar

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed interface TopBarAction {
    data object OpenMenu : TopBarAction
    data object OpenSettings : TopBarAction
    data object ToggleInferenceMode : TopBarAction
}

enum class TopBarComponent {
    IconButton,
    InferenceModeChip,
}

data class TopBarItem(
    val component: TopBarComponent,
    val icon: ImageVector? = null,
    val contentDescription: String = "",
    val action: TopBarAction,
)

val topBarActionItems: List<TopBarItem> = listOf(
    TopBarItem(
        component = TopBarComponent.InferenceModeChip,
        action = TopBarAction.ToggleInferenceMode,
    ),
    TopBarItem(
        component = TopBarComponent.IconButton,
        icon = Icons.Default.Settings,
        contentDescription = "Settings",
        action = TopBarAction.OpenSettings,
    ),
)
