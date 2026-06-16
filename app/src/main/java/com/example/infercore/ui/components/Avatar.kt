package com.example.infercore.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import coil3.compose.SubcomposeAsyncImage
import com.example.infercore.ui.theme.InferCoreTheme
import java.net.URLEncoder

sealed interface AvatarContent {
    data class Glyph(
        @param:DrawableRes val icon: Int,
        val containerColor: Color? = null,
        val contentColor: Color? = null,
    ) : AvatarContent

    data class Remote(val url: String?, val seed: String, val label: String) : AvatarContent
}

@Composable
fun Avatar(
    content: AvatarContent, modifier: Modifier = Modifier,
    size: Dp = InferCoreTheme.dimens.avatarSize,
) {
    when (content) {
        is AvatarContent.Glyph -> AvatarTile(
            modifier = modifier,
            size = size,
            containerColor = content.containerColor ?: MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(
                painter = painterResource(content.icon),
                contentDescription = null,
                tint = content.contentColor ?: MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(InferCoreTheme.dimens.iconSizeMd),
            )
        }

        is AvatarContent.Remote -> RemoteImage(content, modifier, size)
    }
}

@Composable
private fun AvatarTile(
    modifier: Modifier, size: Dp, containerColor: Color = Color.Transparent,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(InferCoreTheme.shapes.button)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun RemoteImage(content: AvatarContent.Remote, modifier: Modifier, size: Dp) {
    val realUrl = content.url?.takeIf { it.isNotBlank() }
    val gradientUrl = vercelAvatarUrl(content.seed.ifBlank { content.label })
    SubcomposeAsyncImage(
        model = realUrl ?: gradientUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(InferCoreTheme.shapes.button),
        loading = { RemoteFallback(realUrl, gradientUrl, content, size) },
        error = { RemoteFallback(realUrl, gradientUrl, content, size) },
    )
}

@Composable
private fun RemoteFallback(
    realUrl: String?, gradientUrl: String, content: AvatarContent.Remote, size: Dp,
) {
    if (realUrl == null) {
        ModelAvatar(seed = content.seed, label = content.label, size = size)
        return
    }
    SubcomposeAsyncImage(
        model = gradientUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(InferCoreTheme.shapes.button),
        loading = { ModelAvatar(seed = content.seed, label = content.label, size = size) },
        error = { ModelAvatar(seed = content.seed, label = content.label, size = size) },
    )
}

private fun vercelAvatarUrl(seed: String): String {
    val key = URLEncoder.encode(seed.ifBlank { "model" }, "UTF-8")
    return "https://avatar.vercel.sh/$key.png?size=128"
}
