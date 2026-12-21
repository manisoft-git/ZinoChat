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

enum class ChatFolder(val id: String, val label: String) {
    VIP("vip", "VIP"),
    WORK("work", "Work"),
    FAMILY("family", "Family");

    companion object {
        fun fromId(id: String?): ChatFolder? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Persists custom chat folders (VIP, Work, Family) and archived chat IDs per device.
 */
object ChatFolderStore {
    private const val PREFS_NAME = "elzi_chat_folders_and_archive"
    private const val KEY_ARCHIVED = "archived_chat_ids"
    private const val KEY_FOLDERS_JSON = "chat_folder_assignments"

    private val _folders = MutableStateFlow<Map<String, ChatFolder>>(emptyMap())
    val folders: StateFlow<Map<String, ChatFolder>> = _folders.asStateFlow()

    private val _archivedIds = MutableStateFlow<Set<String>>(emptySet())
    val archivedIds: StateFlow<Set<String>> = _archivedIds.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _archivedIds.value = prefs.getStringSet(KEY_ARCHIVED, emptySet()).orEmpty().toSet()
        val rawFolders = prefs.getString(KEY_FOLDERS_JSON, null)
        val loaded = mutableMapOf<String, ChatFolder>()
        if (!rawFolders.isNullOrBlank()) {
            runCatching {
                val obj = org.json.JSONObject(rawFolders)
                obj.keys().forEach { chatId ->
                    ChatFolder.fromId(obj.optString(chatId))?.let { folder ->
                        loaded[chatId] = folder
                    }
                }
            }
        }
        _folders.value = loaded
    }

    fun assignFolder(context: Context, chatId: String, folder: ChatFolder?) {
        val next = _folders.value.toMutableMap()
        if (folder == null) next.remove(chatId) else next[chatId] = folder
        val obj = org.json.JSONObject()
        next.forEach { (id, f) -> obj.put(id, f.id) }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_FOLDERS_JSON, obj.toString()).apply()
        _folders.value = next
    }

    fun setArchived(context: Context, chatId: String, archived: Boolean) {
        val next = _archivedIds.value.toMutableSet()
        if (archived) next.add(chatId) else next.remove(chatId)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_ARCHIVED, next).apply()
        _archivedIds.value = next
    }
}

/**
 * Tracks View-Once self-destructing photos that have already been opened on this device.
 */
object ViewOnceStore {
    private const val PREFS_NAME = "elzi_view_once_store"
    private const val KEY_OPENED_IDS = "opened_ids"

    private val _openedIds = MutableStateFlow<Set<String>>(emptySet())
    val openedIds: StateFlow<Set<String>> = _openedIds.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _openedIds.value = prefs.getStringSet(KEY_OPENED_IDS, emptySet()).orEmpty().toSet()
    }

    fun markOpened(context: Context, messageId: String) {
        if (messageId.isBlank()) return
        val next = _openedIds.value + messageId
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_OPENED_IDS, next).apply()
        _openedIds.value = next
    }

    fun isOpened(messageId: String): Boolean = messageId in _openedIds.value
}

data class ChatNicknameNote(
    val nickname: String = "",
    val note: String = "",
)

/**
 * Stores private per-chat custom nicknames and personal memo notes locally on device.
 */
object ChatNicknameStore {
    private const val PREFS_NAME = "elzi_chat_nicknames"
    private const val KEY_JSON = "nicknames_json"

    private val _entries = MutableStateFlow<Map<String, ChatNicknameNote>>(emptyMap())
    val entries: StateFlow<Map<String, ChatNicknameNote>> = _entries.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null)
        val loaded = mutableMapOf<String, ChatNicknameNote>()
        if (!raw.isNullOrBlank()) {
            runCatching {
                val obj = org.json.JSONObject(raw)
                obj.keys().forEach { chatId ->
                    val item = obj.optJSONObject(chatId) ?: return@forEach
                    val nick = item.optString("nickname").trim()
                    val note = item.optString("note").trim()
                    if (nick.isNotEmpty() || note.isNotEmpty()) {
                        loaded[chatId] = ChatNicknameNote(nickname = nick, note = note)
                    }
                }
            }
        }
        _entries.value = loaded
    }

    fun save(context: Context, chatId: String, nickname: String, note: String) {
        val cleanNick = nickname.trim().take(48)
        val cleanNote = note.trim().take(240)
        val next = _entries.value.toMutableMap()
        if (cleanNick.isEmpty() && cleanNote.isEmpty()) {
            next.remove(chatId)
        } else {
            next[chatId] = ChatNicknameNote(nickname = cleanNick, note = cleanNote)
        }
        val obj = org.json.JSONObject()
        next.forEach { (id, entry) ->
            obj.put(
                id,
                org.json.JSONObject().apply {
                    put("nickname", entry.nickname)
                    put("note", entry.note)
                }
            )
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_JSON, obj.toString()).apply()
        _entries.value = next
    }

    fun resolveTitle(chatId: String, fallback: String): String {
        return _entries.value[chatId]?.nickname?.takeIf { it.isNotBlank() } ?: fallback
    }
}

/**
 * Tracks per-chat last-read timestamps locally so the Chats list shows instant WhatsApp-style
 * unread indicators whenever a new encrypted message arrives while a chat is not open.
 */
object ChatReadCursorStore {
    private const val PREFS_NAME = "elzi_chat_read_cursors"

    private val _cursors = MutableStateFlow<Map<String, Long>>(emptyMap())
    val cursors: StateFlow<Map<String, Long>> = _cursors.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = mutableMapOf<String, Long>()
        prefs.all.forEach { (k, v) ->
            if (v is Long && v > 0L) loaded[k] = v
        }
        _cursors.value = loaded
    }

    fun markRead(context: Context, chatId: String, timestampMs: Long = System.currentTimeMillis()) {
        if (chatId.isBlank()) return
        val existing = _cursors.value[chatId] ?: 0L
        val nextTs = maxOf(existing, timestampMs)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(chatId, nextTs).apply()
        _cursors.value = _cursors.value + (chatId to nextTs)
    }

    fun hasUnread(
        chatId: String,
        lastSenderUid: String,
        lastMessageAtMs: Long,
        currentUserId: String,
        cursorsSnapshot: Map<String, Long> = _cursors.value,
    ): Boolean {
        if (chatId.isBlank() || lastMessageAtMs <= 0L) return false
        if (lastSenderUid.isBlank() || lastSenderUid == currentUserId) return false
        val readAt = cursorsSnapshot[chatId] ?: 0L
        return lastMessageAtMs > readAt
    }
}

/**
 * Persists Burn-After-Reading expiration timestamps locally so once a secret message is revealed,
 * its countdown ticks deterministically and stays incinerated even across app restarts.
 */
object BurnMessageStore {
    private const val PREFS_NAME = "elzi_burn_messages"

    private val _expirations = MutableStateFlow<Map<String, Long>>(emptyMap())
    val expirations: StateFlow<Map<String, Long>> = _expirations.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = mutableMapOf<String, Long>()
        prefs.all.forEach { (k, v) ->
            if (v is Long && v > 0L) loaded[k] = v
        }
        _expirations.value = loaded
    }

    fun startTimer(
        context: Context,
        messageId: String,
        durationSeconds: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        if (messageId.isBlank()) return nowMs
        val existing = _expirations.value[messageId]
        if (existing != null) return existing
        val safeSec = durationSeconds.coerceIn(5, 300)
        val expireAt = nowMs + safeSec * 1000L
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(messageId, expireAt).apply()
        _expirations.value = _expirations.value + (messageId to expireAt)
        return expireAt
    }

    fun expireNow(context: Context, messageId: String, nowMs: Long = System.currentTimeMillis()) {
        if (messageId.isBlank()) return
        val expiredTs = nowMs - 1000L
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(messageId, expiredTs).apply()
        _expirations.value = _expirations.value + (messageId to expiredTs)
    }

    fun getExpireAt(messageId: String): Long? = _expirations.value[messageId]
}

data class MessageReminder(
    val id: String,
    val chatId: String,
    val chatTitle: String,
    val messageId: String,
    val senderName: String,
    val snippet: String,
    val note: String,
    val triggerAtMs: Long,
)

/**
 * Persists personal per-message reminders ("Remind Me") locally on device so users never lose
 * follow-ups on important encrypted messages.
 */
object MessageReminderStore {
    private const val PREFS_NAME = "elzi_message_reminders"
    private const val KEY_JSON = "reminders_json"

    private val _reminders = MutableStateFlow<List<MessageReminder>>(emptyList())
    val reminders: StateFlow<List<MessageReminder>> = _reminders.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null)
        val loaded = mutableListOf<MessageReminder>()
        if (!raw.isNullOrBlank()) {
            runCatching {
                val arr = org.json.JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    val chatId = obj.optString("chatId")
                    val messageId = obj.optString("messageId")
                    if (id.isNotBlank() && chatId.isNotBlank() && messageId.isNotBlank()) {
                        loaded.add(
                            MessageReminder(
                                id = id,
                                chatId = chatId,
                                chatTitle = obj.optString("chatTitle"),
                                messageId = messageId,
                                senderName = obj.optString("senderName"),
                                snippet = obj.optString("snippet"),
                                note = obj.optString("note"),
                                triggerAtMs = obj.optLong("triggerAtMs", 0L),
                            )
                        )
                    }
                }
            }
        }
        _reminders.value = loaded.sortedBy { it.triggerAtMs }
    }

    fun schedule(
        context: Context,
        chatId: String,
        chatTitle: String,
        messageId: String,
        senderName: String,
        snippet: String,
        note: String,
        triggerAtMs: Long,
    ): MessageReminder {
        val reminder = MessageReminder(
            id = "rem_${chatId}_${messageId}_${System.currentTimeMillis()}",
            chatId = chatId,
            chatTitle = chatTitle.take(60),
            messageId = messageId,
            senderName = senderName.take(60),
            snippet = snippet.take(140),
            note = note.trim().take(120),
            triggerAtMs = triggerAtMs,
        )
        // Replace any prior reminder on the same message to keep list crisp
        val next = (_reminders.value.filterNot { it.chatId == chatId && it.messageId == messageId } + reminder)
            .sortedBy { it.triggerAtMs }
        persist(context, next)
        return reminder
    }

    fun complete(context: Context, reminderId: String) {
        val next = _reminders.value.filterNot { it.id == reminderId }
        persist(context, next)
    }

    fun snooze(context: Context, reminderId: String, extraMs: Long = 30L * 60_000L) {
        val now = System.currentTimeMillis()
        val next = _reminders.value.map { r ->
            if (r.id == reminderId) r.copy(triggerAtMs = maxOf(now, r.triggerAtMs) + extraMs) else r
        }.sortedBy { it.triggerAtMs }
        persist(context, next)
    }

    fun dueCount(nowMs: Long = System.currentTimeMillis()): Int =
        _reminders.value.count { it.triggerAtMs <= nowMs }

    private fun persist(context: Context, list: List<MessageReminder>) {
        val arr = org.json.JSONArray()
        list.forEach { r ->
            val obj = org.json.JSONObject()
            obj.put("id", r.id)
            obj.put("chatId", r.chatId)
            obj.put("chatTitle", r.chatTitle)
            obj.put("messageId", r.messageId)
            obj.put("senderName", r.senderName)
            obj.put("snippet", r.snippet)
            obj.put("note", r.note)
            obj.put("triggerAtMs", r.triggerAtMs)
            arr.put(obj)
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_JSON, arr.toString()).apply()
        _reminders.value = list
    }
}

data class QuickReplySnippet(
    val trigger: String, // normalized lowercase without leading '/', e.g. "omw"
    val text: String,
)

/**
 * Persists personal /slash quick-reply macro snippets locally on device (e.g., /omw -> "On my way!").
 */
object QuickReplySnippetStore {
    private const val PREFS_NAME = "elzi_quick_reply_snippets"
    private const val KEY_JSON = "snippets_json"

    private val defaultSnippets = listOf(
        QuickReplySnippet("omw", "On my way! Be there soon ✨"),
        QuickReplySnippet("call", "Can't talk right now — I'll call you back shortly 📞"),
        QuickReplySnippet("thanks", "Thank you so much! Really appreciate it 💖"),
        QuickReplySnippet("busy", "In a quick meeting right now, will reply right after!"),
    )

    private val _snippets = MutableStateFlow<List<QuickReplySnippet>>(defaultSnippets)
    val snippets: StateFlow<List<QuickReplySnippet>> = _snippets.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null)
        if (raw == null) {
            _snippets.value = defaultSnippets
            return
        }
        val loaded = mutableListOf<QuickReplySnippet>()
        runCatching {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val trig = normalizeTrigger(obj.optString("trigger"))
                val body = obj.optString("text").trim()
                if (trig.isNotBlank() && body.isNotBlank()) {
                    loaded.add(QuickReplySnippet(trig, body.take(400)))
                }
            }
        }
        _snippets.value = loaded.sortedBy { it.trigger }
    }

    fun upsert(context: Context, rawTrigger: String, rawText: String): Boolean {
        val trigger = normalizeTrigger(rawTrigger)
        val text = rawText.trim().take(400)
        if (trigger.isBlank() || text.isBlank()) return false
        val next = (_snippets.value.filterNot { it.trigger == trigger } + QuickReplySnippet(trigger, text))
            .sortedBy { it.trigger }
        persist(context, next)
        return true
    }

    fun delete(context: Context, trigger: String) {
        val clean = normalizeTrigger(trigger)
        val next = _snippets.value.filterNot { it.trigger == clean }
        persist(context, next)
    }

    fun matching(draft: String): List<QuickReplySnippet> {
        if (!draft.startsWith("/")) return emptyList()
        val token = draft.removePrefix("/").trim().lowercase()
        if (token.contains(" ")) return emptyList()
        if (token.isEmpty()) return _snippets.value
        return _snippets.value.filter {
            it.trigger.startsWith(token) || it.text.lowercase().contains(token)
        }
    }

    fun normalizeTrigger(raw: String): String {
        return raw.trim()
            .removePrefix("/")
            .lowercase()
            .replace(Regex("[^a-z0-9_-]"), "")
            .take(20)
    }

    private fun persist(context: Context, list: List<QuickReplySnippet>) {
        val arr = org.json.JSONArray()
        list.forEach { s ->
            val obj = org.json.JSONObject()
            obj.put("trigger", s.trigger)
            obj.put("text", s.text)
            arr.put(obj)
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_JSON, arr.toString()).apply()
        _snippets.value = list
    }
}

data class GhostPrivacySettings(
    val hideTypingIndicator: Boolean = false,
    val ghostReadMode: Boolean = false,
    val appearOffline: Boolean = false,
) {
    val isAnyActive: Boolean
        get() = hideTypingIndicator || ghostReadMode || appearOffline
}

/**
 * Granular Ghost Privacy controls that go beyond WhatsApp:
 * independently hide live typing status, read messages incognito, or appear offline.
 */
object GhostPrivacyStore {
    private const val PREFS_NAME = "elzi_ghost_privacy"
    private const val KEY_HIDE_TYPING = "hide_typing"
    private const val KEY_GHOST_READ = "ghost_read"
    private const val KEY_APPEAR_OFFLINE = "appear_offline"

    private val _settings = MutableStateFlow(GhostPrivacySettings())
    val settings: StateFlow<GhostPrivacySettings> = _settings.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _settings.value = GhostPrivacySettings(
            hideTypingIndicator = prefs.getBoolean(KEY_HIDE_TYPING, false),
            ghostReadMode = prefs.getBoolean(KEY_GHOST_READ, false),
            appearOffline = prefs.getBoolean(KEY_APPEAR_OFFLINE, false),
        )
    }

    fun setHideTyping(context: Context, enabled: Boolean) {
        update(context, _settings.value.copy(hideTypingIndicator = enabled))
    }

    fun setGhostRead(context: Context, enabled: Boolean) {
        update(context, _settings.value.copy(ghostReadMode = enabled))
    }

    fun setAppearOffline(context: Context, enabled: Boolean) {
        update(context, _settings.value.copy(appearOffline = enabled))
    }

    private fun update(context: Context, next: GhostPrivacySettings) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_HIDE_TYPING, next.hideTypingIndicator)
            .putBoolean(KEY_GHOST_READ, next.ghostReadMode)
            .putBoolean(KEY_APPEAR_OFFLINE, next.appearOffline)
            .apply()
        _settings.value = next
    }
}

data class NotificationPreferences(
    val messagesEnabled: Boolean = true,
    val callsEnabled: Boolean = true,
    val showPreviews: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val officialAlertsEnabled: Boolean = true,
)

/**
 * Persists WhatsApp-style notification preferences locally on device and resolves
 * privacy-safe notification preview strings (respecting Stealth Mode & preview toggle).
 */
object NotificationPrefStore {
    private const val PREFS_NAME = "elzi_notification_prefs"
    private const val KEY_MESSAGES = "notif_messages"
    private const val KEY_CALLS = "notif_calls"
    private const val KEY_PREVIEWS = "notif_previews"
    private const val KEY_VIBRATE = "notif_vibrate"
    private const val KEY_OFFICIAL = "notif_official"

    private val _prefs = MutableStateFlow(NotificationPreferences())
    val prefs: StateFlow<NotificationPreferences> = _prefs.asStateFlow()

    fun init(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _prefs.value = NotificationPreferences(
            messagesEnabled = sp.getBoolean(KEY_MESSAGES, true),
            callsEnabled = sp.getBoolean(KEY_CALLS, true),
            showPreviews = sp.getBoolean(KEY_PREVIEWS, true),
            vibrateEnabled = sp.getBoolean(KEY_VIBRATE, true),
            officialAlertsEnabled = sp.getBoolean(KEY_OFFICIAL, true),
        )
    }

    fun setMessagesEnabled(context: Context, enabled: Boolean) {
        update(context, _prefs.value.copy(messagesEnabled = enabled))
    }

    fun setCallsEnabled(context: Context, enabled: Boolean) {
        update(context, _prefs.value.copy(callsEnabled = enabled))
    }

    fun setShowPreviews(context: Context, enabled: Boolean) {
        update(context, _prefs.value.copy(showPreviews = enabled))
    }

    fun setVibrateEnabled(context: Context, enabled: Boolean) {
        update(context, _prefs.value.copy(vibrateEnabled = enabled))
    }

    fun setOfficialAlertsEnabled(context: Context, enabled: Boolean) {
        update(context, _prefs.value.copy(officialAlertsEnabled = enabled))
    }

    fun resolveNotificationBody(
        rawPreview: String,
        showPreviews: Boolean,
        stealthMode: Boolean,
    ): String {
        if (stealthMode || !showPreviews) return "New encrypted message"
        val clean = rawPreview.trim().replace("\n", " ")
        return if (clean.isBlank()) "New encrypted message" else clean.take(140)
    }

    private fun update(context: Context, next: NotificationPreferences) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putBoolean(KEY_MESSAGES, next.messagesEnabled)
            .putBoolean(KEY_CALLS, next.callsEnabled)
            .putBoolean(KEY_PREVIEWS, next.showPreviews)
            .putBoolean(KEY_VIBRATE, next.vibrateEnabled)
            .putBoolean(KEY_OFFICIAL, next.officialAlertsEnabled)
            .apply()
        _prefs.value = next
    }
}

enum class AppColorTheme(val id: String, val label: String, val swatchHex: Long) {
    BLUSH_PINK("blush_pink", "Blush Pink", 0xFFE91E78L),
    OCEAN_SAPPHIRE("ocean_sapphire", "Ocean Blue", 0xFF1D4ED8L),
    EMERALD_FOREST("emerald_forest", "Emerald Green", 0xFF059669L),
    ROYAL_AMETHYST("royal_amethyst", "Royal Purple", 0xFF7C3AEDL),
    SUNSET_AMBER("sunset_amber", "Sunset Coral", 0xFFEA580CL),
    OBSIDIAN_SLATE("obsidian_slate", "Obsidian Mono", 0xFF334155L);

    companion object {
        fun fromId(id: String?): AppColorTheme =
            entries.firstOrNull { it.id == id } ?: BLUSH_PINK
    }
}

enum class BubbleShapeStyle(val id: String, val label: String, val cornerDp: Int) {
    ROUNDED("rounded", "Classic Rounded", 20),
    PILL("pill", "Soft Pill", 26),
    CRISP("crisp", "Crisp Modern", 10);

    companion object {
        fun fromId(id: String?): BubbleShapeStyle =
            entries.firstOrNull { it.id == id } ?: ROUNDED
    }
}

data class UserUiPreferences(
    val colorTheme: AppColorTheme = AppColorTheme.BLUSH_PINK,
    val bubbleStyle: BubbleShapeStyle = BubbleShapeStyle.ROUNDED,
    val enterKeySends: Boolean = false,
    val compactChatList: Boolean = false,
)

/**
 * Persists user-chosen global color palette (Pink, Ocean Blue, Emerald, Purple, Sunset, Obsidian),
 * message bubble style, Enter-to-send behavior, and compact chat list density.
 */
object AppPersonalizationStore {
    private const val PREFS_NAME = "elzi_app_personalization"
    private const val KEY_COLOR_THEME = "color_theme"
    private const val KEY_BUBBLE_STYLE = "bubble_style"
    private const val KEY_ENTER_SENDS = "enter_sends"
    private const val KEY_COMPACT_LIST = "compact_list"

    private val _prefs = MutableStateFlow(UserUiPreferences())
    val prefs: StateFlow<UserUiPreferences> = _prefs.asStateFlow()

    fun init(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _prefs.value = UserUiPreferences(
            colorTheme = AppColorTheme.fromId(sp.getString(KEY_COLOR_THEME, null)),
            bubbleStyle = BubbleShapeStyle.fromId(sp.getString(KEY_BUBBLE_STYLE, null)),
            enterKeySends = sp.getBoolean(KEY_ENTER_SENDS, false),
            compactChatList = sp.getBoolean(KEY_COMPACT_LIST, false),
        )
    }

    fun setColorTheme(context: Context, theme: AppColorTheme) {
        update(context, _prefs.value.copy(colorTheme = theme))
    }

    fun setBubbleStyle(context: Context, style: BubbleShapeStyle) {
        update(context, _prefs.value.copy(bubbleStyle = style))
    }

    fun setEnterKeySends(context: Context, enabled: Boolean) {
        update(context, _prefs.value.copy(enterKeySends = enabled))
    }

    fun setCompactChatList(context: Context, enabled: Boolean) {
        update(context, _prefs.value.copy(compactChatList = enabled))
    }

    private fun update(context: Context, next: UserUiPreferences) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putString(KEY_COLOR_THEME, next.colorTheme.id)
            .putString(KEY_BUBBLE_STYLE, next.bubbleStyle.id)
            .putBoolean(KEY_ENTER_SENDS, next.enterKeySends)
            .putBoolean(KEY_COMPACT_LIST, next.compactChatList)
            .apply()
        _prefs.value = next
    }
}

data class QueuedOutboxMessage(
    val id: String,
    val ownerUid: String,
    val chatId: String,
    val plaintext: String,
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToSnippet: String? = null,
    val forwarded: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val failed: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Durable on-device Offline Outbox Queue so messages composed offline or during transient drops
 * survive app restarts, remain visible inline with Retry/Discard controls, and auto-flush FIFO
 * the instant network connectivity returns.
 */
object OfflineOutboxStore {
    private const val PREFS_NAME = "elzi_offline_outbox_queue"
    private const val KEY_JSON = "outbox_json"

    private val _items = MutableStateFlow<List<QueuedOutboxMessage>>(emptyList())
    val items: StateFlow<List<QueuedOutboxMessage>> = _items.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null)
        if (raw.isNullOrBlank()) {
            _items.value = emptyList()
            return
        }
        val loaded = mutableListOf<QueuedOutboxMessage>()
        runCatching {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id")
                val ownerUid = obj.optString("ownerUid")
                val chatId = obj.optString("chatId")
                val text = obj.optString("plaintext")
                if (id.isNotBlank() && ownerUid.isNotBlank() && chatId.isNotBlank() && text.isNotBlank()) {
                    loaded.add(
                        QueuedOutboxMessage(
                            id = id,
                            ownerUid = ownerUid,
                            chatId = chatId,
                            plaintext = text,
                            replyToId = obj.optString("replyToId").takeIf { it.isNotBlank() },
                            replyToSender = obj.optString("replyToSender").takeIf { it.isNotBlank() },
                            replyToSnippet = obj.optString("replyToSnippet").takeIf { it.isNotBlank() },
                            forwarded = obj.optBoolean("forwarded", false),
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                            failed = obj.optBoolean("failed", false),
                            errorMessage = obj.optString("errorMessage").takeIf { it.isNotBlank() },
                        )
                    )
                }
            }
        }
        _items.value = loaded.sortedBy { it.createdAtMs }
    }

    fun enqueue(context: Context?, item: QueuedOutboxMessage) {
        val next = (_items.value.filterNot { it.id == item.id } + item)
            .sortedBy { it.createdAtMs }
            .takeLast(80)
        persist(context, next)
    }

    fun markFailed(context: Context?, messageId: String, errorMessage: String?) {
        val next = _items.value.map { item ->
            if (item.id == messageId) {
                item.copy(failed = true, errorMessage = errorMessage?.take(140) ?: "Could not deliver")
            } else item
        }
        persist(context, next)
    }

    fun markRetrying(context: Context?, messageId: String) {
        val next = _items.value.map { item ->
            if (item.id == messageId) item.copy(failed = false, errorMessage = null) else item
        }
        persist(context, next)
    }

    fun remove(context: Context?, messageId: String) {
        val next = _items.value.filterNot { it.id == messageId }
        persist(context, next)
    }

    fun forOwner(ownerUid: String): List<QueuedOutboxMessage> =
        _items.value.filter { it.ownerUid == ownerUid }

    fun clearAll(context: Context?) {
        persist(context, emptyList())
    }

    private fun persist(context: Context?, list: List<QueuedOutboxMessage>) {
        if (context != null) {
            runCatching {
                val arr = org.json.JSONArray()
                list.forEach { item ->
                    val obj = org.json.JSONObject()
                    obj.put("id", item.id)
                    obj.put("ownerUid", item.ownerUid)
                    obj.put("chatId", item.chatId)
                    obj.put("plaintext", item.plaintext)
                    if (!item.replyToId.isNullOrBlank()) obj.put("replyToId", item.replyToId)
                    if (!item.replyToSender.isNullOrBlank()) obj.put("replyToSender", item.replyToSender)
                    if (!item.replyToSnippet.isNullOrBlank()) obj.put("replyToSnippet", item.replyToSnippet)
                    obj.put("forwarded", item.forwarded)
                    obj.put("createdAtMs", item.createdAtMs)
                    obj.put("failed", item.failed)
                    if (!item.errorMessage.isNullOrBlank()) obj.put("errorMessage", item.errorMessage)
                    arr.put(obj)
                }
                val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                sp.edit().putString(KEY_JSON, arr.toString()).apply()
            }
        }
        _items.value = list
    }
}

/**
 * Persists muted story authors locally on device so users can silence noisy status reels
 * without blocking or removing the contact (matching and improving upon WhatsApp's Muted Updates).
 */
object MutedStoriesStore {
    private const val PREFS_NAME = "elzi_muted_story_authors"
    private const val KEY_MUTED_IDS = "muted_author_uids"

    private val _mutedAuthorIds = MutableStateFlow<Set<String>>(emptySet())
    val mutedAuthorIds: StateFlow<Set<String>> = _mutedAuthorIds.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _mutedAuthorIds.value = prefs.getStringSet(KEY_MUTED_IDS, emptySet()).orEmpty().toSet()
    }

    fun toggleMute(context: Context?, authorUid: String): Boolean {
        if (authorUid.isBlank()) return false
        val next = _mutedAuthorIds.value.toMutableSet()
        val nowMuted = if (authorUid in next) {
            next.remove(authorUid)
            false
        } else {
            next.add(authorUid)
            true
        }
        persist(context, next)
        return nowMuted
    }

    fun setMuted(context: Context?, authorUid: String, muted: Boolean) {
        if (authorUid.isBlank()) return
        val next = _mutedAuthorIds.value.toMutableSet()
        if (muted) next.add(authorUid) else next.remove(authorUid)
        persist(context, next)
    }

    fun isMuted(authorUid: String): Boolean = authorUid in _mutedAuthorIds.value

    fun clearAll(context: Context?) {
        persist(context, emptySet())
    }

    private fun persist(context: Context?, next: Set<String>) {
        if (context != null) {
            runCatching {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putStringSet(KEY_MUTED_IDS, next).apply()
            }
        }
        _mutedAuthorIds.value = next
    }
}






