package com.example.infercore.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.SubcomposeAsyncImage
import com.example.infercore.ui.theme.InferCoreTheme
import java.net.URLEncoder

@Composable
fun ProviderAvatar(
    iconUrl: String?, seed: String, label: String, modifier: Modifier = Modifier,
    size: Dp = InferCoreTheme.dimens.avatarSize,
) {
    val realUrl = iconUrl?.takeIf { it.isNotBlank() }
    val gradientUrl = vercelAvatarUrl(seed.ifBlank { label })
    SubcomposeAsyncImage(
        model = realUrl ?: gradientUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(InferCoreTheme.shapes.button),
        loading = { AvatarFallback(realUrl, gradientUrl, seed, label, size) },
        error = { AvatarFallback(realUrl, gradientUrl, seed, label, size) },
    )
}

@Composable
private fun AvatarFallback(
    realUrl: String?, gradientUrl: String, seed: String, label: String,
    size: Dp,
) {
    if (realUrl == null) {
        ModelAvatar(seed = seed, label = label, size = size)
        return
    }
    SubcomposeAsyncImage(
        model = gradientUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(InferCoreTheme.shapes.button),
        loading = { ModelAvatar(seed = seed, label = label, size = size) },
        error = { ModelAvatar(seed = seed, label = label, size = size) },
    )
}

private fun vercelAvatarUrl(seed: String): String {
    val key = URLEncoder.encode(seed.ifBlank { "model" }, "UTF-8")
    return "https://avatar.vercel.sh/$key.png?size=128"
}
