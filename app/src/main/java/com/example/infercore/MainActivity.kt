package com.example.infercore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.infercore.inference.BackendType
import com.example.infercore.inference.InferenceManager
import com.example.infercore.ui.chat.ChatController
import com.example.infercore.ui.chat.ChatSection
import com.example.infercore.ui.model.ModelController
import com.example.infercore.ui.model.ModelUiState

class MainActivity : ComponentActivity() {
    private val inferenceManager = InferenceManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreen(inferenceManager)
                }
            }
        }
    }
}

@Composable
private fun MainScreen(inferenceManager: InferenceManager) {
    val scope = rememberCoroutineScope()
    val modelController = remember(inferenceManager, scope) {
        ModelController(inferenceManager, scope)
    }
    val chatController = remember(inferenceManager, scope, modelController) {
        ChatController(
            inferenceManager = inferenceManager,
            isModelReady = { modelController.uiState.isReady },
            scope = scope
        )
    }
    val tokens = MainScreenDefaults.tokens

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(tokens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing)
    ) {
        ModelControlSection(
            uiState = modelController.uiState,
            onModelPathChange = modelController::updateModelPath,
            onBackendChange = modelController::updateBackendType,
            onLoad = modelController::loadModel,
            tokens = tokens
        )

        ChatSection(
            controller = chatController,
            tokens = tokens.chatTokens,
            isModelReady = modelController.uiState.isReady,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelControlSection(
    uiState: ModelUiState,
    onModelPathChange: (String) -> Unit,
    // TODO: Implement backend switching
    onBackendChange: (BackendType) -> Unit,
    onLoad: () -> Unit,
    tokens: MainScreenTokens,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = tokens.headerShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(tokens.headerPadding),
            verticalArrangement = Arrangement.spacedBy(tokens.headerSpacing)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.headerSpacing)
            ) {
                OutlinedTextField(
                    value = uiState.modelPath,
                    onValueChange = onModelPathChange,
                    label = { Text("Model Path", fontSize = 10.sp) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = onLoad, enabled = !uiState.isLoading
                ) {
                    Text("Load")
                }
            }

            Text(uiState.statusText, fontSize = 12.sp)
        }
    }
}

data class ChatSectionTokens(
    val listContentPadding: PaddingValues,
    val messageSpacing: Dp,
    val inputPadding: Dp,
    val inputSpacing: Dp,
    val inputElevation: Dp,
    val bubbleCornerRadius: Dp,
    val bubbleTailRadius: Dp,
    val bubblePadding: PaddingValues,
    val bubbleMaxWidth: Dp
)

data class MainScreenTokens(
    val screenPadding: Dp,
    val sectionSpacing: Dp,
    val headerPadding: Dp,
    val headerSpacing: Dp,
    val headerShape: Shape,
    val backendSelectorWidth: Dp,
    val chatTokens: ChatSectionTokens
)

object MainScreenDefaults {
    val tokens = MainScreenTokens(
        screenPadding = 12.dp,
        sectionSpacing = 12.dp,
        headerPadding = 12.dp,
        headerSpacing = 8.dp,
        headerShape = RoundedCornerShape(12.dp),
        backendSelectorWidth = 160.dp,
        chatTokens = ChatSectionTokens(
            listContentPadding = PaddingValues(12.dp),
            messageSpacing = 8.dp,
            inputPadding = 12.dp,
            inputSpacing = 8.dp,
            inputElevation = 6.dp,
            bubbleCornerRadius = 16.dp,
            bubbleTailRadius = 6.dp,
            bubblePadding = PaddingValues(12.dp),
            bubbleMaxWidth = 300.dp
        )
    )
}