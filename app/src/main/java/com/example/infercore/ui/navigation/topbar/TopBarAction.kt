package com.example.infercore.ui.navigation.topbar

import androidx.annotation.DrawableRes
import com.example.infercore.ui.icons.AppIcons

sealed interface TopBarAction {
    data object OpenMenu : TopBarAction
    data object OpenTools : TopBarAction
    data object OpenSettings : TopBarAction
}

data class TopBarMenuItem(
    @param:DrawableRes val icon: Int,
    val label: String,
    val action: TopBarAction,
)

val topBarMenuItems: List<TopBarMenuItem> = listOf(
    TopBarMenuItem(AppIcons.Settings, "Settings", TopBarAction.OpenSettings),
)
