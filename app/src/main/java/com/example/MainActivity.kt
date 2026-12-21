package com.example

import android.content.Intent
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
import com.example.data.AppPersonalizationStore
import com.example.data.BurnMessageStore
import com.example.data.ChatDraftStore
import com.example.data.ChatFolderStore
import com.example.data.ChatFontScaleStore
import com.example.data.ChatLockStore
import com.example.data.ChatNicknameStore
import com.example.data.ChatReadCursorStore
import com.example.data.ElziNotificationManager
import com.example.data.GhostPrivacyStore
import com.example.data.MessageReminderStore
import com.example.data.MutedStoriesStore
import com.example.data.NotificationDeepLinkBus
import com.example.data.NotificationPrefStore
import com.example.data.OfflineOutboxStore
import com.example.data.PinnedMessageStore
import com.example.data.QuickReplySnippetStore
import com.example.data.ScheduledMessageStore
import com.example.data.ViewOnceStore
import com.example.ui.ElziRoot
import com.example.ui.theme.ElziTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppAppearanceStore.init(this)
        AppPersonalizationStore.init(this)
        ChatDraftStore.init(this)
        ChatLockStore.init(this)
        ChatFontScaleStore.init(this)
        PinnedMessageStore.init(this)
        ScheduledMessageStore.init(this)
        ChatFolderStore.init(this)
        ViewOnceStore.init(this)
        ChatNicknameStore.init(this)
        ChatReadCursorStore.init(this)
        BurnMessageStore.init(this)
        MessageReminderStore.init(this)
        QuickReplySnippetStore.init(this)
        GhostPrivacyStore.init(this)
        NotificationPrefStore.init(this)
        OfflineOutboxStore.init(this)
        MutedStoriesStore.init(this)
        ElziNotificationManager(this).ensureChannels()
        NotificationDeepLinkBus.publishFromIntent(intent)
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
            val personalization by AppPersonalizationStore.prefs.collectAsStateWithLifecycle()
            val darkTheme = when (appearanceMode) {
                AppAppearanceMode.SYSTEM -> isSystemInDarkTheme()
                AppAppearanceMode.LIGHT -> false
                AppAppearanceMode.DARK -> true
            }
            ElziTheme(
                darkTheme = darkTheme,
                colorTheme = personalization.colorTheme,
            ) {
                ElziRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationDeepLinkBus.publishFromIntent(intent)
    }
}
