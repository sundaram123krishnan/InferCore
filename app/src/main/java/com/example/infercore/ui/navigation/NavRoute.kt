package com.example.infercore.ui.navigation

sealed class NavRoute(val route: String) {
    data object Chat : NavRoute("chat")
    data object Models : NavRoute("models")
    data object Documents : NavRoute("documents")
    data object Settings : NavRoute("settings")
    data object ToolEditor : NavRoute("tool_editor")
}
