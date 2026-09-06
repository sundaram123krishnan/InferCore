package com.example.infercore.ui.navigation.drawer

import com.example.infercore.domain.model.InstalledModel

sealed interface DrawerAction {
    data object NewChat : DrawerAction
    data class SelectModel(val model: InstalledModel.Chat) : DrawerAction
    data object OpenModels : DrawerAction
    data object OpenDocuments : DrawerAction
}
