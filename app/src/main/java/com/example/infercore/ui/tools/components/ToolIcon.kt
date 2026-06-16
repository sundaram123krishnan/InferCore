package com.example.infercore.ui.tools.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.example.infercore.domain.tools.ToolId
import com.example.infercore.ui.components.Avatar
import com.example.infercore.ui.components.AvatarContent
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ToolIcon(
    toolId: ToolId, modifier: Modifier = Modifier, size: Dp = InferCoreTheme.dimens.avatarSize,
) = Avatar(AvatarContent.Glyph(iconFor(toolId)), modifier, size)

@DrawableRes
private fun iconFor(toolId: ToolId): Int = when (toolId.value) {
    "open_wifi_settings" -> AppIcons.Wifi
    "open_bluetooth_settings" -> AppIcons.Bluetooth
    "open_display_settings" -> AppIcons.DisplaySettings
    "open_url" -> AppIcons.Language
    "dial_number" -> AppIcons.Dialpad
    else -> AppIcons.Extension
}
