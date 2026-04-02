package com.example.infercore.ui.app

import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.navigation.compose.rememberNavController
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferCoreApp() {
    InferCoreTheme {
        InferCoreScaffold(
            navController = rememberNavController(),
            drawerState = rememberDrawerState(initialValue = DrawerValue.Closed),
        )
    }
}
