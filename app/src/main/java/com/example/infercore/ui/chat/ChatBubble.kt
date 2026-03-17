package com.example.infercore.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.infercore.ui.theme.AppShapeTokens
import com.example.infercore.ui.util.splitPerf

@Composable
fun ChatBubble(
    message: ChatMessage,
    tokens: ChatScreenTokens,
    isThinking: Boolean = false
) {
    val isUser = message.role == ChatRole.User
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        if (isUser) {
            Surface(
                color = Color(0xFF1A1A1A),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                shape = AppShapeTokens.card,
                modifier = Modifier.widthIn(max = tokens.bubbleMaxWidth)
            ) {
                Text(
                    text = message.content,
                    modifier = Modifier.padding(tokens.bubblePadding),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            val (bodyText, perfText) = splitPerf(message.content)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            ) {
                if (isThinking) {
                    ThinkingShimmer()
                } else {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (perfText != null) {
                    Text(
                        text = perfText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingShimmer() {
    val transition = rememberInfiniteTransition(label = "thinking_shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "thinking_shimmer_shift"
    )
    val base = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.20f)
    val highlight = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val shimmer = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(0f, 0f),
        end = Offset(220f + (220f * shift), 0f)
    )

    Column(
        modifier = Modifier.padding(vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(156.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(shimmer)
        )
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .width(104.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(shimmer)
        )
    }
}
