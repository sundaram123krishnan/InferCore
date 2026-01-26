package com.example.infercore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.infercore.inference.InferenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatMessage(
    val role: String,
    val content: String
)

class MainActivity : ComponentActivity() {

    private val engine = InferenceEngine()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ChatScreen(engine)
                }
            }
        }
    }
}

@Composable
fun ChatScreen(engine: InferenceEngine) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // --- Engine State ---
    var statusText by remember { mutableStateOf("Idle") }
    var isReady by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var llmPath by remember { mutableStateOf("/data/local/tmp/chat.gguf") }

    // --- UI State ---
    val messages = remember { mutableStateListOf(ChatMessage("system", "You are a helpful assistant.")) }
    var inputText by remember { mutableStateOf("") }

    // Auto-scroll logic: Scroll whenever the *content* of the last message changes (Streaming)
    LaunchedEffect(messages.size, messages.lastOrNull()?.content) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        // --- Header: Model Loading ---
        Card(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = llmPath,
                        onValueChange = { llmPath = it },
                        label = { Text("Model Path", fontSize = 10.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                isGenerating = true // Block input while loading
                                statusText = "Loading..."
                                val result = withContext(Dispatchers.IO) {
                                    engine.loadBackend(llmPath, InferenceEngine.BACKEND_LLAMA)
                                }
                                isReady = result.isSuccess()
                                statusText = if (isReady) "Ready" else "Error: ${result.message}"
                                isGenerating = false
                            }
                        },
                        enabled = !isGenerating
                    ) {
                        Text("Load")
                    }
                }
                Text(statusText, modifier = Modifier.padding(start = 4.dp, top = 4.dp), fontSize = 12.sp)
            }
        }

        // --- Chat List ---
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(messages) { _, msg ->
                if (msg.role != "system") {
                    ChatBubble(msg)
                }
            }
        }

        // --- Input Area ---
        Surface(tonalElevation = 8.dp) {
            Row(
                Modifier
                    .padding(12.dp)
                    .navigationBarsPadding() // Handle gesture bar overlap
                    .imePadding() // Handle Keyboard overlap
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message...") },
                    maxLines = 4,
                    enabled = isReady && !isGenerating
                )
                Spacer(Modifier.width(8.dp))

                FloatingActionButton(
                    onClick = {
                        if (inputText.isBlank() || isGenerating) return@FloatingActionButton

                        val prompt = inputText
                        inputText = ""
                        isGenerating = true

                        // 1. Update UI immediately
                        messages.add(ChatMessage("user", prompt))
                        messages.add(ChatMessage("assistant", ""))
                        val assistantIndex = messages.size - 1

                        // 2. Capture History Snapshot (Must be done on Main Thread!)
                        // We exclude the empty assistant message we just added
                        val historySnapshot = messages.toList().dropLast(1)

                        scope.launch(Dispatchers.IO) {
                            try {
                                // 3. Prepare Arrays for C++
                                val roles = historySnapshot.map { it.role }.toTypedArray()
                                val contents = historySnapshot.map { it.content }.toTypedArray()

                                // 4. Format Prompt using C++ logic (Jinja/ChatML)
                                val formattedPrompt = engine.formatChatTemplate(roles, contents)

                                val sb = StringBuilder()

                                // 5. Start Generation
                                engine.generate(formattedPrompt) { token ->
                                    sb.append(token)
                                    val currentText = sb.toString()

                                    // 6. Update UI on Main Thread
                                    scope.launch(Dispatchers.Main) {
                                        messages[assistantIndex] = ChatMessage("assistant", currentText)
                                    }
                                }
                            } catch (e: Exception) {
                                scope.launch(Dispatchers.Main) {
                                    messages[assistantIndex] = ChatMessage("assistant", "Error: ${e.message}")
                                }
                            } finally {
                                isGenerating = false
                            }
                        }
                    },
                    containerColor = if (isReady && !isGenerating) MaterialTheme.colorScheme.primary else Color.Gray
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

@Composable
fun ChatBubble(msg: ChatMessage) {
    val isUser = msg.role == "user"
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(
                topStart = 16.dp, topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(
                text = msg.content,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}