package com.example.infercore.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.infercore.domain.inference.InferenceState
import com.example.infercore.ui.theme.AppShapeTokens
import com.example.infercore.ui.theme.OutlineVariantDark
import com.example.infercore.ui.theme.PrimaryDark
import com.example.infercore.ui.theme.Seed
import com.example.infercore.ui.theme.SurfaceContainerLowestDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInputBar(
    inputText: String,
    inferenceState: InferenceState,
    hasPendingAssistantPlaceholder: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    tokens: ChatScreenTokens,
    modifier: Modifier = Modifier
) {
    val isGenerating = inferenceState is InferenceState.Generating || hasPendingAssistantPlaceholder
    val isEnabled = inferenceState is InferenceState.Ready && !hasPendingAssistantPlaceholder
    val borderColor = OutlineVariantDark.copy(alpha = 0.3f)
    Surface(
        tonalElevation = 0.dp,
        shape = AppShapeTokens.input,
        color = SurfaceContainerLowestDark,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 2.dp,
                shape = AppShapeTokens.input,
                ambientColor = Color.Black.copy(alpha = 0.5f),
                spotColor = Color.Black.copy(alpha = 0.5f)
            )
            .padding(vertical = 6.dp)
    ) {
        Column(
            modifier
                .padding(PaddingValues(start = 6.dp, end = 8.dp, top = 8.dp, bottom = 8.dp))
                .navigationBarsPadding()
                ,
            verticalArrangement = Arrangement.spacedBy(tokens.inputSpacing)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message...") },
                    maxLines = 1,
                    singleLine = true,
                    enabled = isEnabled,
                    textStyle = LocalTextStyle.current.copy(fontSize = 15.sp),
                    shape = AppShapeTokens.input,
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
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                Spacer(Modifier.width(tokens.inputSpacing))

                FloatingActionButton(
                    onClick = if (isEnabled) onSend else ({ }),
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    val gradient = Brush.linearGradient(
                        listOf(
                            PrimaryDark,
                            Seed
                        )
                    )
                    Row(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .shadow(
                                elevation = 2.dp,
                                shape = CircleShape,
                                ambientColor = Seed.copy(alpha = 0.6f),
                                spotColor = Seed.copy(alpha = 0.6f)
                            )
                            .background(gradient),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("➤", fontSize = 18.sp)
                        }
                    }
                }
            }
        }
    }
}
