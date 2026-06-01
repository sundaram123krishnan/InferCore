package com.example.infercore.ui.navigation.drawer.sections

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.infercore.ui.navigation.drawer.DrawerAction

enum class DrawerComponent {
    Header,
    PrimaryButton,
    ModelPicker,
    ChatHistory,
    NavItem,
}

data class DrawerSection(
    val component: DrawerComponent,
    val label: String = "",
    val subtitle: String? = null,
    val action: DrawerAction? = null,
    val icon: ImageVector? = null,
    val fillRemainingSpace: Boolean = false,
)

val drawerSections: List<DrawerSection> = listOf(
    DrawerSection(
        component = DrawerComponent.Header,
        label = "InferCore",
        subtitle = "On-device LLM inference",
    ),
    DrawerSection(
        component = DrawerComponent.PrimaryButton,
        label = "New Chat",
        action = DrawerAction.NewChat,
    ),
    DrawerSection(
        component = DrawerComponent.ModelPicker,
        label = "Model",
    ),
    DrawerSection(
        component = DrawerComponent.NavItem,
        label = "Browse models",
        icon = Icons.Default.Download,
        action = DrawerAction.OpenModels,
    ),
    DrawerSection(
        component = DrawerComponent.ChatHistory,
        label = "Recent Chats",
        fillRemainingSpace = true,
    ),
    DrawerSection(
        component = DrawerComponent.NavItem,
        label = "Settings",
        icon = Icons.Default.Settings,
        action = DrawerAction.OpenSettings,
    ),
)
