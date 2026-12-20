package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.AppColorTheme

@Immutable
data class ElziExtendedColors(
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

val LocalElziColors = staticCompositionLocalOf {
    ElziExtendedColors(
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

// 1. Signature Blush Pink (Default)
private val PinkDarkScheme = darkColorScheme(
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

private val PinkLightScheme = lightColorScheme(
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

// 2. Ocean Sapphire (Cool Cobalt & Sky Cyan)
private val OceanDarkScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF041A36),
    primaryContainer = Color(0xFF173669),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF031F2E),
    secondaryContainer = Color(0xFF0F354D),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF11143B),
    background = Color(0xFF07111F),
    onBackground = Color(0xFFEFF6FF),
    surface = Color(0xFF0D1B2F),
    onSurface = Color(0xFFEFF6FF),
    surfaceVariant = Color(0xFF162742),
    onSurfaceVariant = Color(0xFF9BB4D6),
    surfaceContainerHigh = Color(0xFF1E3254),
    outline = Color(0xFF2B456F),
    outlineVariant = Color(0xFF1C3052),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9E2),
)

private val OceanLightScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF0C2A6E),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF074263),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color.White,
    background = Color(0xFFF5F9FF),
    onBackground = Color(0xFF0B192C),
    surface = Color.White,
    onSurface = Color(0xFF0B192C),
    surfaceVariant = Color(0xFFEAF2FF),
    onSurfaceVariant = Color(0xFF4B6485),
    outline = Color(0xFFC2D7F5),
    outlineVariant = Color(0xFFDCE9FC),
    error = Color(0xFFD32F5B),
    onError = Color.White,
    errorContainer = Color(0xFFFFD9E3),
    onErrorContainer = Color(0xFF690020),
)

// 3. Emerald Forest (Lush Jade & Crisp Mint)
private val EmeraldDarkScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF03261A),
    primaryContainer = Color(0xFF0E4735),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042523),
    secondaryContainer = Color(0xFF123F3C),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFF86EFAC),
    onTertiary = Color(0xFF072914),
    background = Color(0xFF071410),
    onBackground = Color(0xFFECFDF5),
    surface = Color(0xFF0E1F19),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF173028),
    onSurfaceVariant = Color(0xFF9AC5B4),
    surfaceContainerHigh = Color(0xFF1F3E34),
    outline = Color(0xFF2B5648),
    outlineVariant = Color(0xFF1C3A30),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9E2),
)

private val EmeraldLightScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = Color(0xFF16A34A),
    onTertiary = Color.White,
    background = Color(0xFFF4FBF7),
    onBackground = Color(0xFF0A221A),
    surface = Color.White,
    onSurface = Color(0xFF0A221A),
    surfaceVariant = Color(0xFFE6F6EE),
    onSurfaceVariant = Color(0xFF476B5E),
    outline = Color(0xFFBCE3D1),
    outlineVariant = Color(0xFFD7EFE4),
    error = Color(0xFFD32F5B),
    onError = Color.White,
    errorContainer = Color(0xFFFFD9E3),
    onErrorContainer = Color(0xFF690020),
)

// 4. Royal Amethyst (Deep Violet & Lavender)
private val AmethystDarkScheme = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF1E0D4A),
    primaryContainer = Color(0xFF3E2278),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFFC084FC),
    onSecondary = Color(0xFF280B42),
    secondaryContainer = Color(0xFF451D69),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF14184D),
    background = Color(0xFF0F0A1A),
    onBackground = Color(0xFFF5F3FF),
    surface = Color(0xFF181129),
    onSurface = Color(0xFFF5F3FF),
    surfaceVariant = Color(0xFF241B3B),
    onSurfaceVariant = Color(0xFFB3A6D4),
    surfaceContainerHigh = Color(0xFF30244D),
    outline = Color(0xFF483873),
    outlineVariant = Color(0xFF2E224A),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9E2),
)

private val AmethystLightScheme = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B0764),
    secondary = Color(0xFF9333EA),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E8FF),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color.White,
    background = Color(0xFFF9F7FF),
    onBackground = Color(0xFF1B1033),
    surface = Color.White,
    onSurface = Color(0xFF1B1033),
    surfaceVariant = Color(0xFFF0EBFF),
    onSurfaceVariant = Color(0xFF5D4F80),
    outline = Color(0xFFD5C7FA),
    outlineVariant = Color(0xFFE6DDFC),
    error = Color(0xFFD32F5B),
    onError = Color.White,
    errorContainer = Color(0xFFFFD9E3),
    onErrorContainer = Color(0xFF690020),
)

// 5. Sunset Coral (Warm Amber & Terracotta)
private val SunsetDarkScheme = darkColorScheme(
    primary = Color(0xFFFB923C),
    onPrimary = Color(0xFF381603),
    primaryContainer = Color(0xFF6B2B0A),
    onPrimaryContainer = Color(0xFFFFEDD5),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF332102),
    secondaryContainer = Color(0xFF573906),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = Color(0xFFF97316),
    onTertiary = Color(0xFF2B0F02),
    background = Color(0xFF170D08),
    onBackground = Color(0xFFFFF7ED),
    surface = Color(0xFF23150E),
    onSurface = Color(0xFFFFF7ED),
    surfaceVariant = Color(0xFF332016),
    onSurfaceVariant = Color(0xFFD4B09A),
    surfaceContainerHigh = Color(0xFF422A1E),
    outline = Color(0xFF613E2D),
    outlineVariant = Color(0xFF3E261A),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9E2),
)

private val SunsetLightScheme = lightColorScheme(
    primary = Color(0xFFEA580C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = Color(0xFF7C2D12),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = Color(0xFFDC2626),
    onTertiary = Color.White,
    background = Color(0xFFFFFAF5),
    onBackground = Color(0xFF291408),
    surface = Color.White,
    onSurface = Color(0xFF291408),
    surfaceVariant = Color(0xFFFFF0E2),
    onSurfaceVariant = Color(0xFF7A5641),
    outline = Color(0xFFF5D0B5),
    outlineVariant = Color(0xFFFCE3D2),
    error = Color(0xFFD32F5B),
    onError = Color.White,
    errorContainer = Color(0xFFFFD9E3),
    onErrorContainer = Color(0xFF690020),
)

// 6. Obsidian Mono (Minimal Graphite & Crisp Silver)
private val ObsidianDarkScheme = darkColorScheme(
    primary = Color(0xFFE4E4E7),
    onPrimary = Color(0xFF111114),
    primaryContainer = Color(0xFF2E2E36),
    onPrimaryContainer = Color(0xFFF4F4F5),
    secondary = Color(0xFFA1A1AA),
    onSecondary = Color(0xFF141417),
    secondaryContainer = Color(0xFF27272E),
    onSecondaryContainer = Color(0xFFE4E4E7),
    tertiary = Color(0xFF94A3B8),
    onTertiary = Color(0xFF0F172A),
    background = Color(0xFF0B0B0E),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF141418),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF1F1F26),
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceContainerHigh = Color(0xFF2A2A33),
    outline = Color(0xFF3F3F4A),
    outlineVariant = Color(0xFF27272F),
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFD9E2),
)

private val ObsidianLightScheme = lightColorScheme(
    primary = Color(0xFF27272A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E4E7),
    onPrimaryContainer = Color(0xFF18181B),
    secondary = Color(0xFF52525B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF4F4F5),
    onSecondaryContainer = Color(0xFF27272A),
    tertiary = Color(0xFF475569),
    onTertiary = Color.White,
    background = Color(0xFFF8F8FA),
    onBackground = Color(0xFF141417),
    surface = Color.White,
    onSurface = Color(0xFF141417),
    surfaceVariant = Color(0xFFEEEEF2),
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFFD4D4DC),
    outlineVariant = Color(0xFFE4E4EB),
    error = Color(0xFFD32F5B),
    onError = Color.White,
    errorContainer = Color(0xFFFFD9E3),
    onErrorContainer = Color(0xFF690020),
)

private fun resolveColorScheme(theme: AppColorTheme, darkTheme: Boolean): ColorScheme = when (theme) {
    AppColorTheme.BLUSH_PINK -> if (darkTheme) PinkDarkScheme else PinkLightScheme
    AppColorTheme.OCEAN_SAPPHIRE -> if (darkTheme) OceanDarkScheme else OceanLightScheme
    AppColorTheme.EMERALD_FOREST -> if (darkTheme) EmeraldDarkScheme else EmeraldLightScheme
    AppColorTheme.ROYAL_AMETHYST -> if (darkTheme) AmethystDarkScheme else AmethystLightScheme
    AppColorTheme.SUNSET_AMBER -> if (darkTheme) SunsetDarkScheme else SunsetLightScheme
    AppColorTheme.OBSIDIAN_SLATE -> if (darkTheme) ObsidianDarkScheme else ObsidianLightScheme
}

private fun resolveExtendedColors(theme: AppColorTheme, darkTheme: Boolean): ElziExtendedColors = when (theme) {
    AppColorTheme.BLUSH_PINK -> if (darkTheme) {
        ElziExtendedColors(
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
        ElziExtendedColors(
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

    AppColorTheme.OCEAN_SAPPHIRE -> if (darkTheme) {
        ElziExtendedColors(
            outgoingBubble = Color(0xFF1D4ED8),
            outgoingBubbleEnd = Color(0xFF0284C7),
            incomingBubble = Color(0xFF15253E),
            goldBadge = Color(0xFF38BDF8),
            goldContainer = Color(0xFF0F354D),
            offlineAmber = OfflineAmber,
            cyanAccent = Color(0xFF38BDF8),
            pinkGradientStart = Color(0xFF3B82F6),
            pinkGradientEnd = Color(0xFF0284C7),
            storyRingStart = Color(0xFF38BDF8),
            storyRingMid = Color(0xFF3B82F6),
            storyRingEnd = Color(0xFF818CF8),
            isDark = true,
        )
    } else {
        ElziExtendedColors(
            outgoingBubble = Color(0xFF2563EB),
            outgoingBubbleEnd = Color(0xFF0284C7),
            incomingBubble = Color.White,
            goldBadge = Color(0xFF0284C7),
            goldContainer = Color(0xFFE0F2FE),
            offlineAmber = Color(0xFFD97706),
            cyanAccent = Color(0xFF2563EB),
            pinkGradientStart = Color(0xFF3B82F6),
            pinkGradientEnd = Color(0xFF1D4ED8),
            storyRingStart = Color(0xFF0284C7),
            storyRingMid = Color(0xFF2563EB),
            storyRingEnd = Color(0xFF6366F1),
            isDark = false,
        )
    }

    AppColorTheme.EMERALD_FOREST -> if (darkTheme) {
        ElziExtendedColors(
            outgoingBubble = Color(0xFF047857),
            outgoingBubbleEnd = Color(0xFF0F766E),
            incomingBubble = Color(0xFF142A23),
            goldBadge = Color(0xFF34D399),
            goldContainer = Color(0xFF0E4735),
            offlineAmber = OfflineAmber,
            cyanAccent = Color(0xFF2DD4BF),
            pinkGradientStart = Color(0xFF10B981),
            pinkGradientEnd = Color(0xFF0D9488),
            storyRingStart = Color(0xFF34D399),
            storyRingMid = Color(0xFF2DD4BF),
            storyRingEnd = Color(0xFF60A5FA),
            isDark = true,
        )
    } else {
        ElziExtendedColors(
            outgoingBubble = Color(0xFF059669),
            outgoingBubbleEnd = Color(0xFF0D9488),
            incomingBubble = Color.White,
            goldBadge = Color(0xFF059669),
            goldContainer = Color(0xFFD1FAE5),
            offlineAmber = Color(0xFFD97706),
            cyanAccent = Color(0xFF0D9488),
            pinkGradientStart = Color(0xFF10B981),
            pinkGradientEnd = Color(0xFF059669),
            storyRingStart = Color(0xFF10B981),
            storyRingMid = Color(0xFF14B8A6),
            storyRingEnd = Color(0xFF0284C7),
            isDark = false,
        )
    }

    AppColorTheme.ROYAL_AMETHYST -> if (darkTheme) {
        ElziExtendedColors(
            outgoingBubble = Color(0xFF6D28D9),
            outgoingBubbleEnd = Color(0xFF9333EA),
            incomingBubble = Color(0xFF211836),
            goldBadge = Color(0xFFC084FC),
            goldContainer = Color(0xFF3E2278),
            offlineAmber = OfflineAmber,
            cyanAccent = Color(0xFFA78BFA),
            pinkGradientStart = Color(0xFF8B5CF6),
            pinkGradientEnd = Color(0xFF7C3AED),
            storyRingStart = Color(0xFFA78BFA),
            storyRingMid = Color(0xFFC084FC),
            storyRingEnd = Color(0xFFF472B6),
            isDark = true,
        )
    } else {
        ElziExtendedColors(
            outgoingBubble = Color(0xFF7C3AED),
            outgoingBubbleEnd = Color(0xFF9333EA),
            incomingBubble = Color.White,
            goldBadge = Color(0xFF7C3AED),
            goldContainer = Color(0xFFEDE9FE),
            offlineAmber = Color(0xFFD97706),
            cyanAccent = Color(0xFF7C3AED),
            pinkGradientStart = Color(0xFF8B5CF6),
            pinkGradientEnd = Color(0xFF6D28D9),
            storyRingStart = Color(0xFF7C3AED),
            storyRingMid = Color(0xFFA855F7),
            storyRingEnd = Color(0xFFEC4899),
            isDark = false,
        )
    }

    AppColorTheme.SUNSET_AMBER -> if (darkTheme) {
        ElziExtendedColors(
            outgoingBubble = Color(0xFFC2410C),
            outgoingBubbleEnd = Color(0xFFD97706),
            incomingBubble = Color(0xFF2D1B12),
            goldBadge = Color(0xFFFBBF24),
            goldContainer = Color(0xFF573906),
            offlineAmber = OfflineAmber,
            cyanAccent = Color(0xFFFB923C),
            pinkGradientStart = Color(0xFFF97316),
            pinkGradientEnd = Color(0xFFEA580C),
            storyRingStart = Color(0xFFFB923C),
            storyRingMid = Color(0xFFFBBF24),
            storyRingEnd = Color(0xFFF43F5E),
            isDark = true,
        )
    } else {
        ElziExtendedColors(
            outgoingBubble = Color(0xFFEA580C),
            outgoingBubbleEnd = Color(0xFFD97706),
            incomingBubble = Color.White,
            goldBadge = Color(0xFFD97706),
            goldContainer = Color(0xFFFFEDD5),
            offlineAmber = Color(0xFFD97706),
            cyanAccent = Color(0xFFEA580C),
            pinkGradientStart = Color(0xFFF97316),
            pinkGradientEnd = Color(0xFFEA580C),
            storyRingStart = Color(0xFFEA580C),
            storyRingMid = Color(0xFFF59E0B),
            storyRingEnd = Color(0xFFEF4444),
            isDark = false,
        )
    }

    AppColorTheme.OBSIDIAN_SLATE -> if (darkTheme) {
        ElziExtendedColors(
            outgoingBubble = Color(0xFF3F3F46),
            outgoingBubbleEnd = Color(0xFF27272A),
            incomingBubble = Color(0xFF1D1D22),
            goldBadge = Color(0xFFD4D4D8),
            goldContainer = Color(0xFF27272E),
            offlineAmber = OfflineAmber,
            cyanAccent = Color(0xFF94A3B8),
            pinkGradientStart = Color(0xFF52525B),
            pinkGradientEnd = Color(0xFF27272A),
            storyRingStart = Color(0xFFE4E4E7),
            storyRingMid = Color(0xFF94A3B8),
            storyRingEnd = Color(0xFF52525B),
            isDark = true,
        )
    } else {
        ElziExtendedColors(
            outgoingBubble = Color(0xFF27272A),
            outgoingBubbleEnd = Color(0xFF3F3F46),
            incomingBubble = Color.White,
            goldBadge = Color(0xFF3F3F46),
            goldContainer = Color(0xFFE4E4E7),
            offlineAmber = Color(0xFFD97706),
            cyanAccent = Color(0xFF475569),
            pinkGradientStart = Color(0xFF3F3F46),
            pinkGradientEnd = Color(0xFF18181B),
            storyRingStart = Color(0xFF27272A),
            storyRingMid = Color(0xFF64748B),
            storyRingEnd = Color(0xFF94A3B8),
            isDark = false,
        )
    }
}

@Composable
fun ElziTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorTheme: AppColorTheme = AppColorTheme.BLUSH_PINK,
    content: @Composable () -> Unit
) {
    val colorScheme = resolveColorScheme(colorTheme, darkTheme)
    val extendedColors = resolveExtendedColors(colorTheme, darkTheme)

    CompositionLocalProvider(LocalElziColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ElziTypography,
            content = content
        )
    }
}
