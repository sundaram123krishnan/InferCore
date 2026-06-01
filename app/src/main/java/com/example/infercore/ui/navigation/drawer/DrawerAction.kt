package com.example.infercore.ui.navigation.drawer

import com.example.infercore.domain.model.ModelInfo

sealed interface DrawerAction {
    data object NewChat : DrawerAction
    data class SelectModel(val model: ModelInfo) : DrawerAction
    data object OpenModels : DrawerAction
    data object OpenSettings : DrawerAction
}
