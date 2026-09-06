package com.example.infercore.ui.chat.input

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.ui.chat.ChatScreenTokens
import com.example.infercore.ui.chat.attachment.AttachmentStatus
import com.example.infercore.ui.chat.attachment.ChatAttachment
import com.example.infercore.ui.chat.attachment.ImageAttachment
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ChatInputBar(
    inputText: String, inferenceState: InferenceState,
    attachment: ChatAttachment?,
    canAttachImage: Boolean,
    onInputChange: (String) -> Unit,
    onAttachImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    tokens: ChatScreenTokens,
    modifier: Modifier = Modifier,
) {
    val inputEnabled = inferenceState is InferenceState.Ready

    val dimens = InferCoreTheme.dimens
    val shapes = InferCoreTheme.shapes
    val borderColor =
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = InferCoreTheme.alpha.subtle)

    Surface(
        tonalElevation = dimens.elevationNone,
        shape = shapes.input,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(dimens.borderThin, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = tokens.inputElevation,
                shape = shapes.input,
                ambientColor = Color.Black.copy(alpha = InferCoreTheme.alpha.medium),
                spotColor = Color.Black.copy(alpha = InferCoreTheme.alpha.medium),
            )
            .padding(vertical = dimens.spaceXs),
    ) {
        Column(
            Modifier
                .padding(tokens.inputPadding)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(tokens.inputSpacing),
        ) {
            attachment?.let { current ->
                when (current) {
                    is ImageAttachment -> AttachedImagePreview(
                        imageUri = current.uri,
                        isProcessing = current.status == AttachmentStatus.PROCESSING,
                        onRemove = onRemoveImage,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val attachEnabled = inputEnabled && canAttachImage
                IconButton(onClick = onAttachImage, enabled = attachEnabled) {
                    Icon(
                        painterResource(AppIcons.AddPhoto),
                        contentDescription = "Attach image",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (attachEnabled) 1f else InferCoreTheme.alpha.subtle,
                        ),
                        modifier = Modifier.size(dimens.iconSizeLg),
                    )
                }
                Spacer(Modifier.width(dimens.spaceXs))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message...") },
                    maxLines = 1,
                    singleLine = true,
                    enabled = inputEnabled,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    shape = shapes.input,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
                Spacer(Modifier.width(tokens.inputSpacing))
                SendButton(
                    inferenceState = inferenceState,
                    onSend = onSend,
                    onStop = onStop,
                )
            }
        }
    }
}
