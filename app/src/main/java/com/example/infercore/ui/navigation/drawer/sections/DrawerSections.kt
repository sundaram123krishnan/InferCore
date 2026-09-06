package com.example.infercore.ui.navigation.drawer.sections

import androidx.annotation.DrawableRes
import com.example.infercore.ui.icons.AppIcons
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
    @param:DrawableRes val icon: Int? = null,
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
        component = DrawerComponent.ChatHistory,
        label = "Recent Chats",
        fillRemainingSpace = true,
    ),
    DrawerSection(
        component = DrawerComponent.NavItem,
        label = "Documents",
        action = DrawerAction.OpenDocuments,
        icon = AppIcons.FileOpen,
    ),
)
