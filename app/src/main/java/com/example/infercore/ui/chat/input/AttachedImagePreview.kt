package com.example.infercore.ui.chat.input

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import coil3.compose.SubcomposeAsyncImage
import com.example.infercore.ui.components.InferCoreLoader
import com.example.infercore.ui.icons.AppIcons
import com.example.infercore.ui.theme.InferCoreTheme

@Composable
fun AttachedImagePreview(
    imageUri: String, onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    isProcessing: Boolean = false,
) {
    val dimens = InferCoreTheme.dimens
    val shapes = InferCoreTheme.shapes
    val scheme = MaterialTheme.colorScheme

    Box(modifier = modifier.size(dimens.chatAttachmentPreviewSize + dimens.chatAttachmentRemoveSize / 2)) {
        SubcomposeAsyncImage(
            model = imageUri,
            contentDescription = "Attached image",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(dimens.chatAttachmentPreviewSize)
                .clip(shapes.chip)
                .background(scheme.surfaceContainerHighest),
            loading = {},
            error = {},
        )
        if (isProcessing) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(dimens.chatAttachmentPreviewSize)
                    .clip(shapes.chip)
                    .background(Color.Black.copy(alpha = InferCoreTheme.alpha.medium)),
                contentAlignment = Alignment.Center,
            ) {
                InferCoreLoader(size = dimens.iconSizeMd, color = scheme.onPrimary)
            }
        }
        Surface(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = dimens.chatAttachmentRemoveSize / 4, y = -(dimens.chatAttachmentRemoveSize / 4))
                .size(dimens.chatAttachmentRemoveSize),
            shape = CircleShape,
            color = scheme.surfaceContainerHighest,
            border = BorderStroke(dimens.borderThin, scheme.outlineVariant.copy(alpha = InferCoreTheme.alpha.medium)),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(dimens.chatAttachmentRemoveSize)) {
                Icon(
                    painterResource(AppIcons.Close),
                    contentDescription = "Remove attachment",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(dimens.iconSizeSm),
                )
            }
        }
    }
}
