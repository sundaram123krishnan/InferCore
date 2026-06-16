package com.example.infercore.ui.tools.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.infercore.ui.components.InferCoreCard
import com.example.infercore.ui.components.InferCoreLoader
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme
import com.example.infercore.ui.tools.ToolReloadStatus

@Composable
fun ToolReloadBar(status: ToolReloadStatus, onReload: () -> Unit, modifier: Modifier = Modifier) {
    val dimens = InferCoreTheme.dimens
    val scheme = MaterialTheme.colorScheme
    val reloading = status == ToolReloadStatus.Reloading

    InferCoreCard(
        modifier = modifier.fillMaxWidth(),
        shape = RectangleShape,
        color = scheme.surfaceContainerHigh,
        shadowElevation = dimens.elevationMedium,
    ) {
        Column {
            HorizontalDivider(color = InferCoreTheme.colors.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(dimens.cardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(dimens.spaceMd),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tool changes pending",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Reload the model to apply your selection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }

                Button(onClick = onReload, enabled = !reloading) {
                    if (reloading) {
                        InferCoreLoader(color = scheme.onPrimary)
                        Spacer(Modifier.width(dimens.spaceSm))
                        Text("Reloading", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(
                            painter = painterResource(AppIcons.Autorenew),
                            contentDescription = null,
                            modifier = Modifier.size(dimens.iconSizeMd),
                        )
                        Spacer(Modifier.width(dimens.spaceSm))
                        Text("Reload", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
