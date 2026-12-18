package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppAppearanceMode
import com.example.data.AppAppearanceStore
import com.example.data.ChatDraftStore
import com.example.data.ChatFontScaleStore
import com.example.data.ChatLockStore
import com.example.data.PinnedMessageStore
import com.example.data.ScheduledMessageStore
import com.example.ui.ElziRoot
import com.example.ui.theme.ElziTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppAppearanceStore.init(this)
        ChatDraftStore.init(this)
        ChatLockStore.init(this)
        ChatFontScaleStore.init(this)
        PinnedMessageStore.init(this)
        ScheduledMessageStore.init(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        setContent {
            val appearanceMode by AppAppearanceStore.mode.collectAsStateWithLifecycle()
            val darkTheme = when (appearanceMode) {
                AppAppearanceMode.SYSTEM -> isSystemInDarkTheme()
                AppAppearanceMode.LIGHT -> false
                AppAppearanceMode.DARK -> true
            }
            ElziTheme(darkTheme = darkTheme) {
                ElziRoot()
            }
        }
    }
}
