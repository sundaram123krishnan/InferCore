package com.example.infercore.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ═════════════════════════════════════════════════════════════════════════
// Semantic color set — app-specific colors beyond Material 3
// ═════════════════════════════════════════════════════════════════════════

@Immutable
data class InferCoreColors(
    // Chat bubbles
    val userBubble: Color,
    val userBubbleBorder: Color,
    val assistantBubble: Color,

    // Thinking blocks
    val thinkingBlock: Color,
    val thinkingBorder: Color,

    // Tool calling
    val toolCallAccent: Color,
    val toolCallBackground: Color,

    // Code rendering
    val codeBlock: Color,
    val codeBlockBorder: Color,

    // Status indicators
    val success: Color,
    val warning: Color,
    val info: Color,
    val statusReady: Color,
    val statusLoading: Color,
    val statusError: Color,
    val statusIdle: Color,

    // Shimmer / skeleton loading
    val shimmerBase: Color,
    val shimmerHighlight: Color,

    // Surfaces
    val drawerSurface: Color,
    val divider: Color,
)

val LocalInferCoreColors = staticCompositionLocalOf {
    InferCoreColors(
        userBubble = Color.Unspecified,
        userBubbleBorder = Color.Unspecified,
        assistantBubble = Color.Unspecified,
        thinkingBlock = Color.Unspecified,
        thinkingBorder = Color.Unspecified,
        toolCallAccent = Color.Unspecified,
        toolCallBackground = Color.Unspecified,
        codeBlock = Color.Unspecified,
        codeBlockBorder = Color.Unspecified,
        success = Color.Unspecified,
        warning = Color.Unspecified,
        info = Color.Unspecified,
        statusReady = Color.Unspecified,
        statusLoading = Color.Unspecified,
        statusError = Color.Unspecified,
        statusIdle = Color.Unspecified,
        shimmerBase = Color.Unspecified,
        shimmerHighlight = Color.Unspecified,
        drawerSurface = Color.Unspecified,
        divider = Color.Unspecified,
    )
}

// ═════════════════════════════════════════════════════════════════════════
// Material 3 color schemes
// ═════════════════════════════════════════════════════════════════════════

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    inversePrimary = InversePrimaryDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceTint = SurfaceTintDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    scrim = ScrimDark,
    surfaceBright = SurfaceBrightDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceDim = SurfaceDimDark,
    primaryFixed = PrimaryFixed,
    primaryFixedDim = PrimaryFixedDim,
    onPrimaryFixed = OnPrimaryFixed,
    onPrimaryFixedVariant = OnPrimaryFixedVariant,
    secondaryFixed = SecondaryFixed,
    secondaryFixedDim = SecondaryFixedDim,
    onSecondaryFixed = OnSecondaryFixed,
    onSecondaryFixedVariant = OnSecondaryFixedVariant,
    tertiaryFixed = TertiaryFixed,
    tertiaryFixedDim = TertiaryFixedDim,
    onTertiaryFixed = OnTertiaryFixed,
    onTertiaryFixedVariant = OnTertiaryFixedVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    inversePrimary = InversePrimaryLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceTint = SurfaceTintLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    scrim = ScrimLight,
    surfaceBright = SurfaceBrightLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceDim = SurfaceDimLight,
    primaryFixed = PrimaryFixed,
    primaryFixedDim = PrimaryFixedDim,
    onPrimaryFixed = OnPrimaryFixed,
    onPrimaryFixedVariant = OnPrimaryFixedVariant,
    secondaryFixed = SecondaryFixed,
    secondaryFixedDim = SecondaryFixedDim,
    onSecondaryFixed = OnSecondaryFixed,
    onSecondaryFixedVariant = OnSecondaryFixedVariant,
    tertiaryFixed = TertiaryFixed,
    tertiaryFixedDim = TertiaryFixedDim,
    onTertiaryFixed = OnTertiaryFixed,
    onTertiaryFixedVariant = OnTertiaryFixedVariant,
)

// ═════════════════════════════════════════════════════════════════════════
// Semantic color instances
// ═════════════════════════════════════════════════════════════════════════

private val DarkInferCoreColors = InferCoreColors(
    userBubble = SemanticDark.userBubble,
    userBubbleBorder = SemanticDark.userBubbleBorder,
    assistantBubble = SemanticDark.assistantBubble,
    thinkingBlock = SemanticDark.thinkingBlock,
    thinkingBorder = SemanticDark.thinkingBorder,
    toolCallAccent = SemanticDark.toolCallAccent,
    toolCallBackground = SemanticDark.toolCallBackground,
    codeBlock = SemanticDark.codeBlock,
    codeBlockBorder = SemanticDark.codeBlockBorder,
    success = SemanticDark.success,
    warning = SemanticDark.warning,
    info = SemanticDark.info,
    statusReady = SemanticDark.statusReady,
    statusLoading = SemanticDark.statusLoading,
    statusError = SemanticDark.statusError,
    statusIdle = SemanticDark.statusIdle,
    shimmerBase = SemanticDark.shimmerBase,
    shimmerHighlight = SemanticDark.shimmerHighlight,
    drawerSurface = SemanticDark.drawerSurface,
    divider = SemanticDark.divider,
)

private val LightInferCoreColors = InferCoreColors(
    userBubble = SemanticLight.userBubble,
    userBubbleBorder = SemanticLight.userBubbleBorder,
    assistantBubble = SemanticLight.assistantBubble,
    thinkingBlock = SemanticLight.thinkingBlock,
    thinkingBorder = SemanticLight.thinkingBorder,
    toolCallAccent = SemanticLight.toolCallAccent,
    toolCallBackground = SemanticLight.toolCallBackground,
    codeBlock = SemanticLight.codeBlock,
    codeBlockBorder = SemanticLight.codeBlockBorder,
    success = SemanticLight.success,
    warning = SemanticLight.warning,
    info = SemanticLight.info,
    statusReady = SemanticLight.statusReady,
    statusLoading = SemanticLight.statusLoading,
    statusError = SemanticLight.statusError,
    statusIdle = SemanticLight.statusIdle,
    shimmerBase = SemanticLight.shimmerBase,
    shimmerHighlight = SemanticLight.shimmerHighlight,
    drawerSurface = SemanticLight.drawerSurface,
    divider = SemanticLight.divider,
)

// ═════════════════════════════════════════════════════════════════════════
// Theme composable + accessor object
// ═════════════════════════════════════════════════════════════════════════

@Composable
fun InferCoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val inferCoreColors = if (darkTheme) DarkInferCoreColors else LightInferCoreColors
    val dimens = InferCoreDimens()
    val shapeTokens = InferCoreShapeTokens()

    CompositionLocalProvider(
        LocalInferCoreColors provides inferCoreColors,
        LocalInferCoreDimens provides dimens,
        LocalInferCoreShapes provides shapeTokens,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = InferCoreTypography,
            shapes = InferCoreM3Shapes,
            content = content,
        )
    }
}

/**
 * Convenience accessor for InferCore design tokens.
 *
 * Usage:
 * ```
 * val bubbleColor = InferCoreTheme.colors.userBubble
 * val padding = InferCoreTheme.dimens.spaceLg
 * val shape = InferCoreTheme.shapes.card
 * ```
 */
object InferCoreTheme {
    val colors: InferCoreColors
        @Composable @ReadOnlyComposable
        get() = LocalInferCoreColors.current

    val dimens: InferCoreDimens
        @Composable @ReadOnlyComposable
        get() = LocalInferCoreDimens.current

    val shapes: InferCoreShapeTokens
        @Composable @ReadOnlyComposable
        get() = LocalInferCoreShapes.current
}


@Composable
fun InferCoreSurface(
    isToolMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val base = MaterialTheme.colorScheme.background
    val colors = InferCoreTheme.colors
    val overlayColor = if (isToolMode) colors.toolCallAccent else MaterialTheme.colorScheme.primary
    val overlayAlpha = if (isToolMode) 0.15f else 0.06f
    val animatedOverlay = androidx.compose.animation.animateColorAsState(
        targetValue = overlayColor,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 400),
        label = "surface_overlay",
    )
    val animatedAlpha = androidx.compose.animation.core.animateFloatAsState(
        targetValue = overlayAlpha,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 400),
        label = "surface_overlay_alpha",
    )
    val overlay = Brush.linearGradient(
        listOf(
            animatedOverlay.value.copy(alpha = animatedAlpha.value),
            MaterialTheme.colorScheme.background.copy(alpha = 0.0f),
        )
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(base)
            .background(overlay),
    ) {
        content()
    }
}
