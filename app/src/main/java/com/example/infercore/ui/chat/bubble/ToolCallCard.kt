package com.example.infercore.ui.chat.bubble

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.example.infercore.ui.chat.MessageContent
import com.example.infercore.ui.chat.MessageState
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ToolCallCard(
    toolInvocation: MessageContent.ToolInvocation, messageState: MessageState,
    modifier: Modifier = Modifier,
) {
    // TODO: This also should be revisited.
    var expanded by remember { mutableStateOf(true) }

    val colors = InferCoreTheme.colors
    val shapes = InferCoreTheme.shapes
    val dimens = InferCoreTheme.dimens
    val accentColor = colors.toolCallAccent
    val accentWidth = 3.dp

    Surface(
        color = colors.toolCallBackground,
        shape = shapes.card,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = accentColor,
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height),
                    strokeWidth = accentWidth.toPx(),
                )
            },
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = dimens.spaceMd,
                vertical = dimens.spaceSm
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimens.spaceXs),
            ) {
                Icon(
                    imageVector = Icons.Filled.Construction,
                    contentDescription = null,
                    tint = accentColor,
                )
                Text(
                    text = toolInvocation.toolName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier.padding(top = dimens.spaceSm),
                    verticalArrangement = Arrangement.spacedBy(dimens.spaceXs),
                ) {
                    toolInvocation.parameters.forEach { (key, value) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(dimens.spaceXs)) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    if (messageState is MessageState.Tool.Executing && toolInvocation.result == null) {
                        ThinkingShimmer()
                    } else if (toolInvocation.result != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = shapes.chip,
                        ) {
                            Text(
                                text = toolInvocation.result,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(
                                    horizontal = dimens.spaceSm,
                                    vertical = dimens.spaceXs
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
