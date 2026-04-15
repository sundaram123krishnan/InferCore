package com.example.infercore.ui.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.infercore.domain.inference.InferenceMode
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.infercore.ui.chat.ChatScreen
import com.example.infercore.ui.model.ModelViewModel
import com.example.infercore.ui.navigation.NavRoute
import com.example.infercore.ui.navigation.drawer.ConnectedDrawer
import com.example.infercore.ui.navigation.topbar.ConnectedTopBar
import com.example.infercore.ui.theme.InferCoreSurface

@Composable
fun InferCoreScaffold(navController: NavHostController, drawerState: DrawerState) {
    val modelViewModel: ModelViewModel = hiltViewModel()
    val modelUiState by modelViewModel.uiState.collectAsState()
    val isToolMode = modelUiState.inferenceMode == InferenceMode.TOOL_CALLING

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
        InferCoreSurface(isToolMode = isToolMode) {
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
                NavHost(
                    navController = navController,
                    startDestination = NavRoute.Chat.route,
                    modifier = Modifier.padding(innerPadding),
                ) {
                    composable(NavRoute.Chat.route) {
                        ChatScreen(modifier = Modifier.fillMaxSize())
                    }
                    composable(NavRoute.Settings.route) {
                        PlaceholderScreen(title = "Settings")
                    }
                }
            }
        }
    }
}
