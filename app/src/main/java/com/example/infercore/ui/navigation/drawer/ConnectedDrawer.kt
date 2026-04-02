package com.example.infercore.ui.navigation.drawer

import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import com.example.infercore.ui.model.ModelViewModel
import com.example.infercore.ui.navigation.NavRoute
import kotlinx.coroutines.launch

@Composable
fun ConnectedDrawer(
    modelViewModel: ModelViewModel, drawerState: DrawerState,
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val uiState by modelViewModel.uiState.collectAsState()

    InferCoreDrawer(
        state = DrawerUiState(
            localModels = uiState.localModels,
            selectedModelPath = uiState.modelPath,
            inferenceState = uiState.inferenceState,
        ),
        onAction = { action ->
            when (action) {
                is DrawerAction.NewChat -> {
                    // TODO: clear chat session
                }

                is DrawerAction.SelectModel -> {
                    modelViewModel.selectLocalModel(action.model)
                }

                is DrawerAction.OpenSettings -> {
                    navController.navigate(NavRoute.Settings.route) { launchSingleTop = true }
                }
            }
            scope.launch { drawerState.close() }
        },
        modifier = modifier,
    )
}
