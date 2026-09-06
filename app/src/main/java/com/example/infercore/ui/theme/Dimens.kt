package com.example.infercore.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class InferCoreDimens(

    val spaceXxs: Dp = 2.dp,
    val spaceXs: Dp = 4.dp,
    val spaceSm: Dp = 8.dp,
    val spaceMd: Dp = 12.dp,
    val spaceLg: Dp = 16.dp,
    val spaceXl: Dp = 20.dp,
    val spaceXxl: Dp = 24.dp,
    val spaceXxxl: Dp = 32.dp,

    val screenPaddingHorizontal: Dp = 16.dp,
    val screenPaddingVertical: Dp = 16.dp,

    val chatListPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    val chatMessageSpacing: Dp = 6.dp,
    val chatBubblePadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    val chatBubbleMaxWidth: Dp = 320.dp,
    val chatInputInnerPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    val chatInputSpacing: Dp = 10.dp,
    val chatAttachmentPreviewSize: Dp = 64.dp,
    val chatAttachmentRemoveSize: Dp = 20.dp,
    val chatMessageImageHeight: Dp = 180.dp,

    val messageBlockSpacing: Dp = 8.dp,

    val iconSizeSm: Dp = 16.dp,
    val iconSizeMd: Dp = 20.dp,
    val iconSizeLg: Dp = 24.dp,
    val iconSizeXl: Dp = 32.dp,
    val iconSizeXxl: Dp = 48.dp,
    val actionButtonSize: Dp = 44.dp,
    val statusDotSize: Dp = 8.dp,
    val minTouchTarget: Dp = 48.dp,
    val avatarSize: Dp = 40.dp,

    val progressRingSize: Dp = 40.dp,
    val progressIndicatorSize: Dp = 22.dp,
    val progressIndicatorStroke: Dp = 2.dp,

    val borderThin: Dp = 1.dp,
    val borderMedium: Dp = 1.5.dp,
    val elevationNone: Dp = 0.dp,
    val elevationLow: Dp = 2.dp,
    val elevationMedium: Dp = 4.dp,
    val elevationHigh: Dp = 8.dp,

    val drawerWidth: Dp = 300.dp,
    val drawerHeaderHeight: Dp = 120.dp,
    val drawerItemHeight: Dp = 48.dp,
    val drawerItemPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),

    val topBarHeight: Dp = 56.dp,

    val shimmerBarHeight: Dp = 12.dp,
    val shimmerBarWidthLong: Dp = 156.dp,
    val shimmerBarWidthShort: Dp = 104.dp,

    val cardPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    val cardSpacing: Dp = 12.dp,

    val modelPickerMaxWidth: Dp = 250.dp,

    val settingsItemPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    val settingsSectionSpacing: Dp = 24.dp,
    val sliderHeight: Dp = 48.dp,
)

val LocalInferCoreDimens = staticCompositionLocalOf { InferCoreDimens() }
