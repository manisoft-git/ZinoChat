package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

enum class AppAppearanceMode(val id: String, val label: String) {
    SYSTEM("system", "System default"),
    LIGHT("light", "Pearl Blush (Light)"),
    DARK("dark", "Velvet Berry (Dark)");

    companion object {
        fun fromId(id: String?): AppAppearanceMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/**
 * Persists user-chosen Light/Dark/System appearance mode with live StateFlow updates.
 */
object AppAppearanceStore {
    private const val PREFS_NAME = "elzi_app_appearance"
    private const val KEY_MODE = "appearance_mode"

    private val _mode = MutableStateFlow(AppAppearanceMode.SYSTEM)
    val mode: StateFlow<AppAppearanceMode> = _mode.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _mode.value = AppAppearanceMode.fromId(prefs.getString(KEY_MODE, null))
    }

    fun setMode(context: Context, mode: AppAppearanceMode) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_MODE, mode.id).apply()
        _mode.value = mode
    }
}

/**
 * Auto-saves unsent message drafts per chat so users never lose half-typed messages.
 */
object ChatDraftStore {
    private const val PREFS_NAME = "elzi_chat_drafts"

    private val _drafts = MutableStateFlow<Map<String, String>>(emptyMap())
    val drafts: StateFlow<Map<String, String>> = _drafts.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = mutableMapOf<String, String>()
        prefs.all.forEach { (k, v) ->
            if (v is String && v.isNotBlank()) loaded[k] = v
        }
        _drafts.value = loaded
    }

    fun getDraft(context: Context, chatId: String): String {
        val cached = _drafts.value[chatId]
        if (cached != null) return cached
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(chatId, "").orEmpty()
    }

    fun saveDraft(context: Context, chatId: String, text: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = _drafts.value.toMutableMap()
        if (text.isBlank()) {
            prefs.edit().remove(chatId).apply()
            next.remove(chatId)
        } else {
            val trimmed = text.take(2000)
            prefs.edit().putString(chatId, trimmed).apply()
            next[chatId] = trimmed
        }
        _drafts.value = next
    }
}

/**
 * Per-chat Privacy Lock backed by a SHA-256 salted PIN hash stored strictly in app-private storage.
 */
object ChatLockStore {
    private const val PREFS_NAME = "elzi_chat_privacy_lock"
    private const val KEY_PIN_HASH = "pin_sha256"
    private const val KEY_LOCKED_IDS = "locked_chat_ids"
    private const val HASH_SALT = "Elzi-Manisoft-ChatLock-v1|"

    private val _lockedChatIds = MutableStateFlow<Set<String>>(emptySet())
    val lockedChatIds: StateFlow<Set<String>> = _lockedChatIds.asStateFlow()

    private val _hasPin = MutableStateFlow(false)
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _hasPin.value = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
        _lockedChatIds.value = prefs.getStringSet(KEY_LOCKED_IDS, emptySet()).orEmpty().toSet()
    }

    fun setPin(context: Context, pin: String): Boolean {
        val clean = pin.trim()
        if (clean.length !in 4..6 || !clean.all { it.isDigit() }) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PIN_HASH, hashPin(clean)).apply()
        _hasPin.value = true
        return true
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return stored == hashPin(pin.trim())
    }

    fun clearPinAndUnlockAll(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_PIN_HASH).remove(KEY_LOCKED_IDS).apply()
        _hasPin.value = false
        _lockedChatIds.value = emptySet()
    }

    fun isChatLocked(chatId: String): Boolean = chatId in _lockedChatIds.value

    fun setChatLocked(context: Context, chatId: String, locked: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = _lockedChatIds.value.toMutableSet()
        if (locked) updated.add(chatId) else updated.remove(chatId)
        prefs.edit().putStringSet(KEY_LOCKED_IDS, updated).apply()
        _lockedChatIds.value = updated
    }

    private fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest((HASH_SALT + pin).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

enum class ChatFontSize(val id: String, val label: String, val scale: Float) {
    COMPACT("compact", "Compact", 0.90f),
    STANDARD("standard", "Standard", 1.0f),
    LARGE("large", "Large", 1.18f);

    companion object {
        fun fromId(id: String?): ChatFontSize =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

/**
 * Persists user-chosen chat message text size for effortless readability.
 */
object ChatFontScaleStore {
    private const val PREFS_NAME = "elzi_chat_font_scale"
    private const val KEY_SIZE = "font_size"

    private val _fontSize = MutableStateFlow(ChatFontSize.STANDARD)
    val fontSize: StateFlow<ChatFontSize> = _fontSize.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _fontSize.value = ChatFontSize.fromId(prefs.getString(KEY_SIZE, null))
    }

    fun setFontSize(context: Context, size: ChatFontSize) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SIZE, size.id).apply()
        _fontSize.value = size
    }
}

data class PinnedMessageSummary(
    val messageId: String,
    val senderName: String,
    val snippet: String,
)

/**
 * Persists a quick-jump pinned message banner per chat room.
 */
object PinnedMessageStore {
    private const val PREFS_NAME = "elzi_pinned_messages"

    private val _pins = MutableStateFlow<Map<String, PinnedMessageSummary>>(emptyMap())
    val pins: StateFlow<Map<String, PinnedMessageSummary>> = _pins.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = mutableMapOf<String, PinnedMessageSummary>()
        prefs.all.forEach { (chatId, raw) ->
            if (raw is String) {
                decode(raw)?.let { loaded[chatId] = it }
            }
        }
        _pins.value = loaded
    }

    fun pinMessage(context: Context, chatId: String, messageId: String, senderName: String, snippet: String) {
        val clean = PinnedMessageSummary(
            messageId = messageId,
            senderName = senderName.replace("\n", " ").take(48),
            snippet = snippet.replace("\n", " ").take(120),
        )
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(chatId, encode(clean)).apply()
        _pins.value = _pins.value + (chatId to clean)
    }

    fun unpinMessage(context: Context, chatId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(chatId).apply()
        _pins.value = _pins.value - chatId
    }

    private fun encode(pin: PinnedMessageSummary): String {
        val obj = org.json.JSONObject()
        obj.put("id", pin.messageId)
        obj.put("sender", pin.senderName)
        obj.put("snippet", pin.snippet)
        return obj.toString()
    }

    private fun decode(raw: String): PinnedMessageSummary? {
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val id = obj.optString("id")
            if (id.isBlank()) null
            else PinnedMessageSummary(
                messageId = id,
                senderName = obj.optString("sender", "Message"),
                snippet = obj.optString("snippet", ""),
            )
        }.getOrNull()
    }
}

data class ScheduledMessage(
    val id: String,
    val chatId: String,
    val text: String,
    val sendAtMs: Long,
)

/**
 * Persists Send-Later scheduled messages locally so Elzi can dispatch them automatically on time.
 */
object ScheduledMessageStore {
    private const val PREFS_NAME = "elzi_scheduled_messages"
    private const val KEY_QUEUE = "scheduled_queue_json"

    private val _scheduled = MutableStateFlow<List<ScheduledMessage>>(emptyList())
    val scheduled: StateFlow<List<ScheduledMessage>> = _scheduled.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_QUEUE, null)
        if (raw.isNullOrBlank()) {
            _scheduled.value = emptyList()
            return
        }
        val parsed = runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    val chatId = obj.optString("chatId")
                    val text = obj.optString("text")
                    val sendAtMs = obj.optLong("sendAtMs", 0L)
                    if (id.isNotBlank() && chatId.isNotBlank() && text.isNotBlank() && sendAtMs > 0L) {
                        add(ScheduledMessage(id, chatId, text, sendAtMs))
                    }
                }
            }.sortedBy { it.sendAtMs }
        }.getOrElse { emptyList() }
        _scheduled.value = parsed
    }

    fun schedule(context: Context, chatId: String, text: String, sendAtMs: Long): ScheduledMessage {
        val cleanText = text.trim().take(3000)
        val item = ScheduledMessage(
            id = "sched_${System.currentTimeMillis()}_${(1000..9999).random()}",
            chatId = chatId,
            text = cleanText,
            sendAtMs = sendAtMs,
        )
        val next = (_scheduled.value + item).sortedBy { it.sendAtMs }
        persist(context, next)
        return item
    }

    fun remove(context: Context, scheduleId: String) {
        val next = _scheduled.value.filterNot { it.id == scheduleId }
        persist(context, next)
    }

    fun dueMessages(nowMs: Long = System.currentTimeMillis()): List<ScheduledMessage> {
        return _scheduled.value.filter { it.sendAtMs <= nowMs }
    }

    fun forChat(chatId: String): List<ScheduledMessage> {
        return _scheduled.value.filter { it.chatId == chatId }.sortedBy { it.sendAtMs }
    }

    private fun persist(context: Context, items: List<ScheduledMessage>) {
        val arr = org.json.JSONArray()
        items.forEach { msg ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", msg.id)
                    put("chatId", msg.chatId)
                    put("text", msg.text)
                    put("sendAtMs", msg.sendAtMs)
                }
            )
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_QUEUE, arr.toString()).apply()
        _scheduled.value = items
    }
}
