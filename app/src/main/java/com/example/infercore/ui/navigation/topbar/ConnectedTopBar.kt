package com.example.infercore.ui.navigation.topbar

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    val showToolModelRequired by modelViewModel.showToolModelRequired.collectAsState()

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

    if (showToolModelRequired) {
        ToolModelRequiredDialog(onDismiss = { modelViewModel.dismissToolModelRequired() })
    }
}

// TODO: i haven't tested this, i already had the model with me.
@Composable
private fun ToolModelRequiredDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("FunctionGemma Required") },
        text = {
            Text(
                "Tool calling requires the FunctionGemma model (~270 MB). " +
                    "Please download it to enable this feature.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        },
    )
}
