package com.example.infercore.ui.chat.bubble

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.example.infercore.ui.components.InferCoreCard
import com.example.infercore.ui.components.InferCoreLoader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.infercore.ui.chat.ToolCallState
import com.example.infercore.ui.chat.ToolSection
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ToolCallCard(section: ToolSection, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(true) }
    val dimens = InferCoreTheme.dimens
    val scheme = MaterialTheme.colorScheme

    val accent = statusColor(section.state)
    val chevronRotation by animateFloatAsState(
        if (expanded) InferCoreTheme.motion.chevronExpanded else InferCoreTheme.motion.chevronCollapsed,
        label = "tool_chevron",
    )

    InferCoreCard(
        modifier = modifier.fillMaxWidth(),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(dimens.borderThin, scheme.outlineVariant.copy(alpha = InferCoreTheme.alpha.medium)),
    ) {
        Column(modifier = Modifier.padding(dimens.spaceMd)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimens.spaceMd),
            ) {
                StatusBadge(state = section.state, accent = accent)

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section.toolName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusLabel(section.state),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }

                Icon(
                    painter = painterResource(AppIcons.KeyboardArrowDown),
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.padding(top = dimens.spaceMd),
                    verticalArrangement = Arrangement.spacedBy(dimens.spaceMd),
                ) {
                    if (section.parameters.isNotEmpty()) {
                        LabeledSection(label = "Arguments") {
                            ArgumentsBlock(parameters = section.parameters)
                        }
                    }

                    when (val state = section.state) {
                        is ToolCallState.Completed -> LabeledSection(label = "Result") {
                            ResultBlock(
                                text = state.result,
                                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        is ToolCallState.Failed -> LabeledSection(label = "Error") {
                            ResultBlock(
                                text = state.error,
                                container = MaterialTheme.colorScheme.errorContainer,
                                content = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }

                        ToolCallState.Executing -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(state: ToolCallState, accent: Color) {
    val dimens = InferCoreTheme.dimens
    Box(
        modifier = Modifier
            .size(dimens.iconSizeXl)
            .clip(CircleShape)
            .background(accent.copy(alpha = InferCoreTheme.alpha.fill)),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            ToolCallState.Executing -> InferCoreLoader(color = accent)

            is ToolCallState.Completed -> Icon(
                painter = painterResource(AppIcons.CheckCircleFilled),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(dimens.iconSizeMd),
            )

            is ToolCallState.Failed -> Icon(
                painter = painterResource(AppIcons.Error),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(dimens.iconSizeMd),
            )
        }
    }
}

@Composable
private fun LabeledSection(label: String, content: @Composable () -> Unit) {
    val dimens = InferCoreTheme.dimens
    Column(verticalArrangement = Arrangement.spacedBy(dimens.spaceXs)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
private fun ArgumentsBlock(parameters: Map<String, String>) {
    val dimens = InferCoreTheme.dimens
    InferCoreCard(
        modifier = Modifier.fillMaxWidth(),
        shape = InferCoreTheme.shapes.codeBlock,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(
            modifier = Modifier.padding(dimens.spaceMd),
            verticalArrangement = Arrangement.spacedBy(dimens.spaceXs),
        ) {
            parameters.forEach { (key, value) ->
                Row(horizontalArrangement = Arrangement.spacedBy(dimens.spaceXs)) {
                    Text(
                        text = key,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "=",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultBlock(text: String, container: Color, content: Color) {
    InferCoreCard(
        modifier = Modifier.fillMaxWidth(),
        shape = InferCoreTheme.shapes.codeBlock,
        color = container,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = content,
            modifier = Modifier.padding(InferCoreTheme.dimens.spaceMd),
        )
    }
}

@Composable
private fun statusColor(state: ToolCallState): Color = when (state) {
    ToolCallState.Executing -> InferCoreTheme.colors.toolCallAccent
    is ToolCallState.Completed -> InferCoreTheme.colors.success
    is ToolCallState.Failed -> MaterialTheme.colorScheme.error
}

private fun statusLabel(state: ToolCallState): String = when (state) {
    ToolCallState.Executing -> "Running"
    is ToolCallState.Completed -> "Completed"
    is ToolCallState.Failed -> "Failed"
}
