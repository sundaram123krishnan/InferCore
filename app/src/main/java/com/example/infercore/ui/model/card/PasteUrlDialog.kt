package com.example.infercore.ui.model.card

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.infercore.ui.components.InferCoreDialog

@Composable
fun PasteUrlDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var url by remember { mutableStateOf("") }
    InferCoreDialog(
        onDismiss = onDismiss,
        title = { Text("Paste model URL") },
        confirmLabel = "Download",
        onConfirm = { onConfirm(url) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(".gguf URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}
