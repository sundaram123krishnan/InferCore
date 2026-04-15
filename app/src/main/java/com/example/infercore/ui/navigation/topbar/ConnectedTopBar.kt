package com.example.infercore.ui.navigation.topbar

import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import com.example.infercore.ui.model.ModelViewModel
import com.example.infercore.ui.navigation.NavRoute
import com.example.infercore.ui.util.resolveModelName
import kotlinx.coroutines.launch

@Composable
fun ConnectedTopBar(
    modelViewModel: ModelViewModel, drawerState: DrawerState,
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val uiState by modelViewModel.uiState.collectAsState()
    InferCoreTopBar(
        state = TopBarUiState(
            modelName = uiState.modelPath.takeIf { it.isNotBlank() }
                ?.let { resolveModelName(uiState.localModels, it) },
            inferenceState = uiState.inferenceState,
            inferenceMode = uiState.inferenceMode,
        ),
        onAction = { action ->
            when (action) {
                TopBarAction.OpenMenu -> scope.launch { drawerState.open() }
                TopBarAction.OpenSettings -> navController.navigate(NavRoute.Settings.route) {
                    launchSingleTop = true
                }
            }
        },
        modifier = modifier,
    )

}
