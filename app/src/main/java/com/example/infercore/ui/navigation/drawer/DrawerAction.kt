package com.example.infercore.ui.navigation.drawer

import com.example.infercore.domain.model.LocalModel

sealed interface DrawerAction {
    data object NewChat : DrawerAction
    data class SelectModel(val model: LocalModel) : DrawerAction
    data object OpenSettings : DrawerAction
}
