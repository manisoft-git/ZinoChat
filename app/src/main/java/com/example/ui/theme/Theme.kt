package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ElzinoExtendedColors(
    val outgoingBubble: Color,
    val outgoingBubbleEnd: Color,
    val incomingBubble: Color,
    val goldBadge: Color,
    val goldContainer: Color,
    val offlineAmber: Color,
    val cyanAccent: Color,
    val pinkGradientStart: Color,
    val pinkGradientEnd: Color,
    val storyRingStart: Color,
    val storyRingMid: Color,
    val storyRingEnd: Color,
    val isDark: Boolean,
)

val LocalElzinoColors = staticCompositionLocalOf {
    ElzinoExtendedColors(
        outgoingBubble = OutgoingBubbleLight,
        outgoingBubbleEnd = OutgoingBubbleLightEnd,
        incomingBubble = IncomingBubbleLight,
        goldBadge = RoseGoldAccent,
        goldContainer = RoseGoldLight,
        offlineAmber = OfflineAmber,
        cyanAccent = OrchidGlow,
        pinkGradientStart = PeachBlush,
        pinkGradientEnd = BerryGradientEnd,
        storyRingStart = Color(0xFFFF4D94),
        storyRingMid = Color(0xFFFF9A8B),
        storyRingEnd = Color(0xFFCE7BFF),
        isDark = false,
    )
}

private val ElzinoDarkColorScheme = darkColorScheme(
    primary = RoseLuminous,
    onPrimary = Color.White,
    primaryContainer = RoseContainerDark,
    onPrimaryContainer = RosePetalBright,
    secondary = RoseGoldAccent,
    onSecondary = VelvetBg,
    secondaryContainer = RoseGoldDark,
    onSecondaryContainer = RoseGoldAccent,
    tertiary = OrchidGlow,
    onTertiary = VelvetBg,
    background = VelvetBg,
    onBackground = InkLight,
    surface = VelvetSurface,
    onSurface = InkLight,
    surfaceVariant = VelvetSurfaceElevated,
    onSurfaceVariant = InkLightMuted,
    surfaceContainerHigh = VelvetSurfaceHighest,
    outline = VelvetOutline,
    outlineVariant = Color(0xFF3A1E34),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9E2),
)

private val ElzinoLightColorScheme = lightColorScheme(
    primary = RosePrimary,
    onPrimary = Color.White,
    primaryContainer = RoseContainerLight,
    onPrimaryContainer = Color(0xFF6B0032),
    secondary = Color(0xFFC96F86),
    onSecondary = Color.White,
    secondaryContainer = RoseGoldLight,
    onSecondaryContainer = Color(0xFF5B2331),
    tertiary = Color(0xFFA84DD6),
    onTertiary = Color.White,
    background = PearlBlushBg,
    onBackground = InkDark,
    surface = PearlSurface,
    onSurface = InkDark,
    surfaceVariant = PearlSurfaceElevated,
    onSurfaceVariant = InkDarkMuted,
    outline = PearlOutline,
    outlineVariant = Color(0xFFF6D6E5),
    error = Color(0xFFD32F5B),
    onError = Color.White,
    errorContainer = Color(0xFFFFD9E3),
    onErrorContainer = Color(0xFF690020),
)

@Composable
fun ElzinoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ElzinoDarkColorScheme else ElzinoLightColorScheme
    val extendedColors = if (darkTheme) {
        ElzinoExtendedColors(
            outgoingBubble = OutgoingBubbleDark,
            outgoingBubbleEnd = OutgoingBubbleDarkEnd,
            incomingBubble = IncomingBubbleDark,
            goldBadge = RoseGoldAccent,
            goldContainer = RoseGoldDark,
            offlineAmber = OfflineAmber,
            cyanAccent = OrchidGlow,
            pinkGradientStart = Color(0xFFFF66A6),
            pinkGradientEnd = Color(0xFFD91E73),
            storyRingStart = Color(0xFFFF5CA8),
            storyRingMid = Color(0xFFFFB299),
            storyRingEnd = Color(0xFFD580FF),
            isDark = true,
        )
    } else {
        ElzinoExtendedColors(
            outgoingBubble = OutgoingBubbleLight,
            outgoingBubbleEnd = OutgoingBubbleLightEnd,
            incomingBubble = IncomingBubbleLight,
            goldBadge = Color(0xFFC46D7E),
            goldContainer = RoseGoldLight,
            offlineAmber = Color(0xFFD97706),
            cyanAccent = Color(0xFFA84DD6),
            pinkGradientStart = PeachBlush,
            pinkGradientEnd = BerryGradientEnd,
            storyRingStart = Color(0xFFFF4D94),
            storyRingMid = Color(0xFFFF9671),
            storyRingEnd = Color(0xFFC467F2),
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalElzinoColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ElzinoTypography,
            content = content
        )
    }
}
