package com.example.infercore.ui.navigation.topbar

import androidx.compose.material3.DrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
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
    val uiState by modelViewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    InferCoreTopBar(
        state = TopBarUiState(
            modelName = uiState.session.modelPath.takeIf { it.isNotBlank() }
                ?.let { resolveModelName(uiState.installedModels, it) },
            inferenceState = uiState.session.inferenceState,
        ),
        toolsSelected = backStackEntry?.destination?.route == NavRoute.ToolEditor.route,
        onAction = { action ->
            when (action) {
                TopBarAction.OpenMenu -> scope.launch { drawerState.open() }
                TopBarAction.OpenTools -> navController.navigate(NavRoute.ToolEditor.route) {
                    launchSingleTop = true
                }

                TopBarAction.OpenSettings -> navController.navigate(NavRoute.Settings.route) {
                    launchSingleTop = true
                }
            }
        },
        modifier = modifier,
    )

}
