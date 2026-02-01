package com.example.infercore.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInputBar(
    inputText: String,
    isReady: Boolean,
    isGenerating: Boolean,
    availableModels: List<LocalModel>,
    selectedModelPath: String?,
    isModelLoading: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onModelSelected: (LocalModel) -> Unit,
    tokens: ChatScreenTokens,
    modifier: Modifier = Modifier
) {
    Surface(tonalElevation = tokens.inputElevation) {
        Column(
            modifier
                .padding(tokens.inputPadding)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(tokens.inputSpacing)
        ) {
            ModelSelector(
                availableModels = availableModels,
                selectedModelPath = selectedModelPath,
                isModelLoading = isModelLoading,
                onModelSelected = onModelSelected
            )

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message...") },
                    maxLines = 4,
                    enabled = isReady && !isGenerating,
                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                )
                Spacer(Modifier.width(tokens.inputSpacing))

                FloatingActionButton(
                    onClick = onSend,
                    containerColor = if (isReady && !isGenerating) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Gray
                    }
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = Color.White)
                    } else {
                        Text("➤", color = Color.White, fontSize = 20.sp)
                    }
                }
            }
        }
    }
}