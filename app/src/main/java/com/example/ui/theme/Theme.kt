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
    val incomingBubble: Color,
    val goldBadge: Color,
    val goldContainer: Color,
    val offlineAmber: Color,
    val cyanAccent: Color,
)

val LocalElzinoColors = staticCompositionLocalOf {
    ElzinoExtendedColors(
        outgoingBubble = OutgoingBubbleDark,
        incomingBubble = IncomingBubbleDark,
        goldBadge = GoldAccent,
        goldContainer = GoldContainerDark,
        offlineAmber = OfflineAmber,
        cyanAccent = CyanPulse,
    )
}

private val ElzinoDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = ObsidianBg,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldBright,
    secondary = GoldAccent,
    onSecondary = ObsidianBg,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = GoldAccent,
    tertiary = CyanPulse,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = InkLightMuted,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF1D303A),
    error = ErrorRed,
    onError = ObsidianBg,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD6),
)

private val ElzinoLightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = Color(0xFF003828),
    secondary = Color(0xFFB37D00),
    onSecondary = Color.White,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = Color(0xFF422C00),
    tertiary = Color(0xFF006E7F),
    onTertiary = Color.White,
    background = AlabasterBg,
    onBackground = InkDark,
    surface = AlabasterSurface,
    onSurface = InkDark,
    surfaceVariant = AlabasterSurfaceElevated,
    onSurfaceVariant = InkDarkMuted,
    outline = AlabasterOutline,
    outlineVariant = Color(0xFFDCE9E3),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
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
            incomingBubble = IncomingBubbleDark,
            goldBadge = GoldAccent,
            goldContainer = GoldContainerDark,
            offlineAmber = OfflineAmber,
            cyanAccent = CyanPulse,
        )
    } else {
        ElzinoExtendedColors(
            outgoingBubble = OutgoingBubbleLight,
            incomingBubble = IncomingBubbleLight,
            goldBadge = Color(0xFFB37D00),
            goldContainer = GoldContainerLight,
            offlineAmber = Color(0xFFD97706),
            cyanAccent = Color(0xFF008394),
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
