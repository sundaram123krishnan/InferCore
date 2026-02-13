package com.example.infercore.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.infercore.ui.chat.ChatScreen
import com.example.infercore.ui.model.ModelScreen
import com.example.infercore.ui.theme.AppShapeTokens
import com.example.infercore.ui.theme.InferCoreSurface

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    InferCoreSurface {
        Box(modifier = modifier.fillMaxSize()) {
            Surface(
                shape = AppShapeTokens.container,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .align(Alignment.Center)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    ModelScreen(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(16.dp))
                    ChatScreen(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
