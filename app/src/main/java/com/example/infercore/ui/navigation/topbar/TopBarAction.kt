package com.example.infercore.ui.navigation.topbar

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed interface TopBarAction {
    data object OpenMenu : TopBarAction
    data object OpenSettings : TopBarAction
}

enum class TopBarComponent {
    ModeIndicator,
    ActionButton,
}

data class TopBarItem(
    val component: TopBarComponent,
    val icon: ImageVector? = null,
    val contentDescription: String = "",
    val action: TopBarAction? = null,
)

val topBarItems: List<TopBarItem> = listOf(
    TopBarItem(component = TopBarComponent.ModeIndicator),
    TopBarItem(
        component = TopBarComponent.ActionButton,
        icon = Icons.Default.Settings,
        contentDescription = "Settings",
        action = TopBarAction.OpenSettings,
    ),
)
