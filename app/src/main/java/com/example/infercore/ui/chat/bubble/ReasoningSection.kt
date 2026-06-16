package com.example.infercore.ui.chat.bubble

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.infercore.ui.components.InferCoreCard
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ReasoningSection(reasoning: String, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(true) }
    val dimens = InferCoreTheme.dimens
    val colors = InferCoreTheme.colors
    val scheme = MaterialTheme.colorScheme
    val chevronRotation by animateFloatAsState(
        if (expanded) InferCoreTheme.motion.chevronExpanded else InferCoreTheme.motion.chevronCollapsed,
        label = "reasoning_chevron",
    )

    InferCoreCard(
        modifier = modifier.fillMaxWidth(),
        color = colors.thinkingBlock,
        border = BorderStroke(dimens.borderThin, colors.thinkingBorder),
    ) {
        Column(modifier = Modifier.padding(dimens.spaceMd)) {
            Row(
                modifier = Modifier.clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimens.spaceXs),
            ) {
                Text(
                    text = "Thinking",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceVariant,
                )
                Icon(
                    painter = painterResource(AppIcons.KeyboardArrowDown),
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(dimens.iconSizeSm)
                        .rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Text(
                    text = reasoning.trim(),
                    modifier = Modifier.padding(top = dimens.spaceSm),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
