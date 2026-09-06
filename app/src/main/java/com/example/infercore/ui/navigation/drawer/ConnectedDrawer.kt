package com.example.infercore.ui.navigation.drawer

import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.infercore.ui.model.ModelViewModel
import com.example.infercore.ui.navigation.NavRoute
import kotlinx.coroutines.launch

@Composable
fun ConnectedDrawer(
    modelViewModel: ModelViewModel,
    drawerState: DrawerState,
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val uiState by modelViewModel.uiState.collectAsStateWithLifecycle()

    InferCoreDrawer(
        state = DrawerUiState(
            chatModels = uiState.chatModels,
            selectedModelPath = uiState.session.modelPath,
            inferenceState = uiState.session.inferenceState,
            embeddingModel = uiState.embeddingModel,
            embeddingModelReady = uiState.embeddingModelReady,
        ),
        onAction = { action ->
            when (action) {
                is DrawerAction.NewChat -> {
                    navController.navigate(NavRoute.Chat.route) {
                        launchSingleTop = true
                        popUpTo(NavRoute.Chat.route) { inclusive = true }
                    }
                }

                is DrawerAction.SelectModel -> modelViewModel.selectModel(action.model)

                is DrawerAction.OpenModels ->
                    navController.navigate(NavRoute.Models.route) { launchSingleTop = true }

                is DrawerAction.OpenDocuments ->
                    navController.navigate(NavRoute.Documents.route) { launchSingleTop = true }
            }
            scope.launch { drawerState.close() }
        },
        modifier = modifier,
    )
}
