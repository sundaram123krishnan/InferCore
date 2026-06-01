package com.example.infercore.ui.navigation

sealed interface AppContentState {
    data object NoModel : AppContentState
    data object Ready : AppContentState
}
