package com.example.data

import android.content.Context
import androidx.compose.ui.graphics.Color

enum class ChatMoodTheme(
    val id: String,
    val title: String,
    val subtitle: String,
    val outgoingStart: Color,
    val outgoingEnd: Color,
    val backdropLightTop: Color,
    val backdropLightBottom: Color,
    val backdropDarkTop: Color,
    val backdropDarkBottom: Color,
    val useBlossomWallpaper: Boolean,
) {
    ROSE_SILK(
        id = "rose_silk",
        title = "Rose Silk",
        subtitle = "Signature blossom",
        outgoingStart = Color(0xFFFF4D94),
        outgoingEnd = Color(0xFFE61B72),
        backdropLightTop = Color(0xFFFFF6FA),
        backdropLightBottom = Color(0xFFFFEAF3),
        backdropDarkTop = Color(0xFF140912),
        backdropDarkBottom = Color(0xFF231020),
        useBlossomWallpaper = true,
    ),
    MIDNIGHT_VELVET(
        id = "midnight_velvet",
        title = "Midnight Velvet",
        subtitle = "Plum starlight",
        outgoingStart = Color(0xFFB83280),
        outgoingEnd = Color(0xFF6B21A8),
        backdropLightTop = Color(0xFFF6EEFF),
        backdropLightBottom = Color(0xFFE9D8FD),
        backdropDarkTop = Color(0xFF0E081C),
        backdropDarkBottom = Color(0xFF1D1135),
        useBlossomWallpaper = false,
    ),
    PEACH_SUNSET(
        id = "peach_sunset",
        title = "Peach Sunset",
        subtitle = "Warm coral glow",
        outgoingStart = Color(0xFFFF7A59),
        outgoingEnd = Color(0xFFE11D74),
        backdropLightTop = Color(0xFFFFF5EE),
        backdropLightBottom = Color(0xFFFFE4D6),
        backdropDarkTop = Color(0xFF1C0D0B),
        backdropDarkBottom = Color(0xFF2D1418),
        useBlossomWallpaper = false,
    ),
    LAVENDER_DREAM(
        id = "lavender_dream",
        title = "Lavender Dream",
        subtitle = "Soft orchid mist",
        outgoingStart = Color(0xFF9F5AF0),
        outgoingEnd = Color(0xFFD946EF),
        backdropLightTop = Color(0xFFFBF5FF),
        backdropLightBottom = Color(0xFFF1E4FF),
        backdropDarkTop = Color(0xFF140B24),
        backdropDarkBottom = Color(0xFF23133A),
        useBlossomWallpaper = false,
    ),
    EMERALD_MINT(
        id = "emerald_mint",
        title = "Emerald Mint",
        subtitle = "Fresh jade breeze",
        outgoingStart = Color(0xFF10B981),
        outgoingEnd = Color(0xFF0D9488),
        backdropLightTop = Color(0xFFF0FDF9),
        backdropLightBottom = Color(0xFFCCFBF1),
        backdropDarkTop = Color(0xFF061B17),
        backdropDarkBottom = Color(0xFF0E2B25),
        useBlossomWallpaper = false,
    ),
    MINIMAL_CLEAN(
        id = "minimal_clean",
        title = "Minimal Clean",
        subtitle = "Pure distraction-free",
        outgoingStart = Color(0xFFE91E78),
        outgoingEnd = Color(0xFFC2185B),
        backdropLightTop = Color(0xFFFFFBFC),
        backdropLightBottom = Color(0xFFFFFBFC),
        backdropDarkTop = Color(0xFF120B10),
        backdropDarkBottom = Color(0xFF120B10),
        useBlossomWallpaper = false,
    );

    companion object {
        fun fromId(id: String?): ChatMoodTheme = entries.firstOrNull { it.id == id } ?: ROSE_SILK
    }
}

class ChatThemeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getTheme(chatId: String): ChatMoodTheme {
        return ChatMoodTheme.fromId(prefs.getString("theme_$chatId", null))
    }

    fun setTheme(chatId: String, theme: ChatMoodTheme) {
        prefs.edit().putString("theme_$chatId", theme.id).apply()
    }

    private companion object {
        const val PREFS_NAME = "elzi_chat_mood_themes"
    }
}
