package com.example.infercore.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun ProviderAvatar(
    iconUrl: String?, seed: String, label: String, modifier: Modifier = Modifier,
    size: Dp = InferCoreTheme.dimens.avatarSize,
) = Avatar(AvatarContent.Remote(url = iconUrl, seed = seed, label = label), modifier, size)
