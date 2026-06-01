package com.example.infercore.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun InferCoreDialog(
    onDismiss: () -> Unit, title: @Composable () -> Unit, confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = "Cancel",
    text: (@Composable () -> Unit)? = null,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = InferCoreTheme.shapes.dialog,
        modifier = modifier,
        title = title,
        text = text,
        confirmButton = confirmButton ?: {
            TextButton(onClick = onConfirm) { Text(confirmLabel) }
        },
        dismissButton = dismissButton ?: {
            TextButton(onClick = onDismiss) { Text(dismissLabel) }
        },
    )
}
