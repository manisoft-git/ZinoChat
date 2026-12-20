package com.example.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class NotificationDeepLink(
    val chatId: String? = null,
    val tab: String? = null,
    val eventId: Long = System.currentTimeMillis(),
)

/**
 * Process-wide deep-link bus so tapping a WhatsApp-style Elzi notification routes
 * straight into the exact conversation or calls screen without restarting the activity.
 */
object NotificationDeepLinkBus {
    private val _pending = MutableStateFlow<NotificationDeepLink?>(null)
    val pending: StateFlow<NotificationDeepLink?> = _pending.asStateFlow()

    fun publishFromIntent(intent: Intent?) {
        if (intent == null) return
        val chatId = intent.getStringExtra(ElziNotificationManager.EXTRA_OPEN_CHAT_ID)?.takeIf { it.isNotBlank() }
        val tab = intent.getStringExtra(ElziNotificationManager.EXTRA_OPEN_TAB)?.takeIf { it.isNotBlank() }
        if (chatId != null || tab != null) {
            _pending.value = NotificationDeepLink(chatId = chatId, tab = tab)
            intent.removeExtra(ElziNotificationManager.EXTRA_OPEN_CHAT_ID)
            intent.removeExtra(ElziNotificationManager.EXTRA_OPEN_TAB)
        }
    }

    fun consume(eventId: Long) {
        if (_pending.value?.eventId == eventId) {
            _pending.value = null
        }
    }
}

/**
 * WhatsApp-style Android Notification engine for Elzi.
 * Manages high-priority heads-up channels for encrypted messages, incoming calls,
 * and official ELZI| • |MANI$OFT & owner moderation alerts.
 */
class ElziNotificationManager(context: Context) {
    private val appContext = context.applicationContext

    init {
        ensureChannels()
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Elzi Messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Heads-up alerts for new encrypted messages and group chats"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 140L, 80L, 140L)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }

        val callsChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Incoming Calls",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Urgent alerts for incoming Elzi voice and video calls"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 450L, 250L, 450L)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val officialChannel = NotificationChannel(
            CHANNEL_OFFICIAL,
            "Official & Admin Alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Verified ELZI| • |MANI\$OFT announcements and owner moderation alerts"
            enableVibration(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }

        nm.createNotificationChannels(listOf(messagesChannel, callsChannel, officialChannel))
    }

    fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(appContext).areNotificationsEnabled()
    }

    fun notifyIncomingMessage(
        chatId: String,
        chatTitle: String,
        senderName: String,
        rawPreview: String,
        isGroup: Boolean,
        isOfficial: Boolean,
        stealthMode: Boolean,
        timestampMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val prefs = NotificationPrefStore.prefs.value
        if (isOfficial && !prefs.officialAlertsEnabled) return false
        if (!isOfficial && !prefs.messagesEnabled) return false
        if (!canPostNotifications()) return false

        val safeBody = NotificationPrefStore.resolveNotificationBody(
            rawPreview = rawPreview,
            showPreviews = prefs.showPreviews,
            stealthMode = stealthMode,
        )
        val displayTitle = if (stealthMode) "Elzi" else chatTitle.ifBlank { "Elzi" }
        val displaySender = when {
            stealthMode -> "Elzi"
            isOfficial -> OFFICIAL_ADMIN_SENDER
            else -> senderName.ifBlank { displayTitle }
        }

        val senderPerson = Person.Builder()
            .setName(displaySender)
            .build()
        val selfPerson = Person.Builder()
            .setName("You")
            .build()

        val messagingStyle = NotificationCompat.MessagingStyle(selfPerson)
        messagingStyle.isGroupConversation = isGroup && !stealthMode
        if (isGroup && !stealthMode) {
            messagingStyle.conversationTitle = displayTitle
        }
        messagingStyle.addMessage(safeBody, timestampMs, senderPerson)

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
            putExtra(EXTRA_OPEN_TAB, TAB_CHATS)
        }
        val notifId = chatNotificationId(chatId)
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = if (isOfficial) CHANNEL_OFFICIAL else CHANNEL_MESSAGES
        val accentColor = if (isOfficial) 0xFF2563EB.toInt() else 0xFFE6397A.toInt()

        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(displayTitle)
            .setContentText(safeBody)
            .setStyle(messagingStyle)
            .setColor(accentColor)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setGroup(GROUP_MESSAGES)
            .setWhen(timestampMs)
            .setShowWhen(true)
            .setContentIntent(pendingIntent)
            .apply {
                if (prefs.vibrateEnabled) {
                    setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
                } else {
                    setDefaults(NotificationCompat.DEFAULT_SOUND)
                }
            }

        return postSafely(notifId, builder.build())
    }

    fun notifyIncomingCall(
        callId: String,
        callerName: String,
        callType: String,
    ): Boolean {
        val prefs = NotificationPrefStore.prefs.value
        if (!prefs.callsEnabled || !canPostNotifications()) return false

        val label = if (callType == "video") "Incoming Video Call" else "Incoming Voice Call"
        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_CALLS)
        }
        val notifId = callNotificationId(callId)
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(callerName.ifBlank { "Elzi Contact" })
            .setContentText(label)
            .setColor(0xFFE6397A.toInt())
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setDefaults(
                if (prefs.vibrateEnabled) NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE
                else NotificationCompat.DEFAULT_SOUND
            )

        return postSafely(notifId, builder.build())
    }

    fun notifyAdminNewReport(
        reportId: String,
        reportedName: String,
        reason: String,
    ): Boolean {
        val prefs = NotificationPrefStore.prefs.value
        if (!prefs.officialAlertsEnabled || !canPostNotifications()) return false

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_CHATS)
        }
        val notifId = 900_000 + abs(reportId.hashCode() % 50_000)
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notifId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_OFFICIAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Mani\$oft Alert • New Report")
            .setContentText("${reportedName.ifBlank { "User" }} reported for ${reason.ifBlank { "safety review" }}")
            .setColor(0xFF2563EB.toInt())
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        return postSafely(notifId, builder.build())
    }

    fun sendTestNotification(stealthMode: Boolean): Boolean {
        if (!canPostNotifications()) return false
        val body = NotificationPrefStore.resolveNotificationBody(
            rawPreview = "Notifications are live! Tap to jump straight into Elzi.",
            showPreviews = NotificationPrefStore.prefs.value.showPreviews,
            stealthMode = stealthMode,
        )
        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_CHATS)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            TEST_NOTIF_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(appContext, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (stealthMode) "Elzi" else "Elzi Messenger")
            .setContentText(body)
            .setColor(0xFFE6397A.toInt())
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        return postSafely(TEST_NOTIF_ID, builder.build())
    }

    fun cancelChatNotification(chatId: String) {
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(chatNotificationId(chatId))
        }
    }

    fun cancelCallNotification(callId: String) {
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(callNotificationId(callId))
        }
    }

    private fun postSafely(notificationId: Int, notification: Notification): Boolean {
        return runCatching {
            NotificationManagerCompat.from(appContext).notify(notificationId, notification)
            true
        }.onFailure { err ->
            Log.w(TAG, "Unable to post notification: ${err.localizedMessage}")
        }.getOrDefault(false)
    }

    companion object {
        private const val TAG = "ElziNotificationMgr"
        const val CHANNEL_MESSAGES = "elzi_messages_channel"
        const val CHANNEL_CALLS = "elzi_calls_channel"
        const val CHANNEL_OFFICIAL = "elzi_official_channel"
        const val GROUP_MESSAGES = "elzi_messages_group"

        const val EXTRA_OPEN_CHAT_ID = "extra_open_chat_id"
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_CHATS = "chats"
        const val TAB_CALLS = "calls"

        private const val TEST_NOTIF_ID = 777_001

        fun chatNotificationId(chatId: String): Int = 100_000 + abs(chatId.hashCode() % 400_000)
        fun callNotificationId(callId: String): Int = 600_000 + abs(callId.hashCode() % 200_000)
    }
}
