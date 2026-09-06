package com.example.infercore.ui.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.Color
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.infercore.ui.chat.ChatScreen
import com.example.infercore.ui.components.DownloadStrip
import com.example.infercore.ui.documents.DocumentsScreen
import com.example.infercore.ui.components.EmptyState
import com.example.infercore.ui.model.ModelScreen
import com.example.infercore.ui.model.ModelViewModel
import com.example.infercore.ui.navigation.AppContentState
import com.example.infercore.ui.navigation.NavRoute
import com.example.infercore.ui.navigation.drawer.ConnectedDrawer
import com.example.infercore.ui.navigation.topbar.ConnectedTopBar
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.tools.ToolSelectionScreen
import com.example.infercore.ui.theme.InferCoreSurface
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferCoreScaffold(navController: NavHostController, drawerState: DrawerState) {
    val modelViewModel: ModelViewModel = hiltViewModel()
    val modelUiState by modelViewModel.uiState.collectAsStateWithLifecycle()

    val contentState: AppContentState = if (modelUiState.installedModels.isEmpty()) {
        AppContentState.NoModel
    } else {
        AppContentState.Ready
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ConnectedDrawer(
                modelViewModel = modelViewModel,
                drawerState = drawerState,
                navController = navController,
            )
        },
    ) {
        InferCoreSurface {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                topBar = {
                    ConnectedTopBar(
                        modelViewModel = modelViewModel,
                        drawerState = drawerState,
                        navController = navController,
                    )
                },
            ) { innerPadding ->
                Column(modifier = Modifier.padding(innerPadding)) {
                    DownloadStrip(
                        downloads = modelUiState.downloads,
                        onClick = {
                            navController.navigate(NavRoute.Models.route) { launchSingleTop = true }
                        },
                    )
                    NavHost(
                        navController = navController,
                        startDestination = NavRoute.Chat.route,
                    ) {
                        // TODO: Define each components and then loop over
                        composable(NavRoute.Chat.route) {
                            when (contentState) {
                                AppContentState.NoModel -> {
                                    val dimens = InferCoreTheme.dimens
                                    EmptyState(
                                        icon = AppIcons.Psychology,
                                        title = "No model installed",
                                        description = "Download a GGUF from Hugging Face, paste a direct URL, or import one from your device.",
                                        actionLabel = "Get a model", onAction = {
                                            navController.navigate(NavRoute.Models.route) {
                                                launchSingleTop = true
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = dimens.spaceMd),
                                    )
                                }

                                AppContentState.Ready -> {
                                    ChatScreen(modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                        composable(NavRoute.Models.route) {
                            ModelScreen(viewModel = modelViewModel)
                        }
                        composable(NavRoute.Documents.route) {
                            DocumentsScreen(modifier = Modifier.fillMaxSize())
                        }
                        composable(NavRoute.ToolEditor.route) {
                            ToolSelectionScreen(
                                onReloadModel = modelViewModel::reloadCurrentModel,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        composable(NavRoute.Settings.route) {
                            PlaceholderScreen(title = "Settings")
                        }
                    }
                }
            }
        }
    }
}
