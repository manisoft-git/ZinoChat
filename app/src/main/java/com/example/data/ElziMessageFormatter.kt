package com.example.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val POLL_PREFIX = "[ELZI_POLL_V1]"
private const val CHECKLIST_PREFIX = "[ELZI_TODO_V1]"
private const val EVENT_PREFIX = "[ELZI_EVENT_V1]"
private const val STICKER_PREFIX = "[ELZI_STICKER_V1]|"
private const val TTT_PREFIX = "[ELZI_TTT_V1]|"
private const val SPLIT_PREFIX = "[ELZI_SPLIT_V1]|"
private const val COUNTDOWN_PREFIX = "[ELZI_COUNTDOWN_V1]|"
private const val QUIZ_PREFIX = "[ELZI_QUIZ_V1]"
private const val VIEWONCE_PREFIX = "[ELZI_VIEWONCE_V1]|"
private const val BURN_PREFIX = "[ELZI_BURN_V1]|"
private const val WHISPER_PREFIX = "[ELZI_WHISPER_V1]|"
private const val CONTACT_CARD_PREFIX = "[ELZI_CONTACT_V1]|"
private const val POLL_VOTE_PREFIX = "poll:"
private const val RSVP_PREFIX = "rsvp:"
private const val QUIZ_ANS_PREFIX = "quiz:"
private const val BILL_PAID_TOKEN = "paid:1"
private const val HYPE_TOKEN = "hype:1"
private const val CHECKLIST_KEY_PREFIX = "chk_"
private const val TTT_KEY_PREFIX = "ttt_"

data class ElziPoll(
    val question: String,
    val options: List<String>,
)

data class ElziChecklist(
    val title: String,
    val items: List<String>,
)

data class ElziEvent(
    val title: String,
    val dateTime: String,
    val location: String,
    val note: String,
)

data class ElziEventRsvps(
    val goingUids: Set<String>,
    val maybeUids: Set<String>,
    val cantGoUids: Set<String>,
)

data class ElziSticker(
    val id: String,
    val emoji: String,
    val label: String,
    val accentHex: Long,
)

data class ElziTicTacToe(
    val creatorUid: String,
    val creatorName: String,
)

data class TicTacToeState(
    val board: List<String>,
    val nextSymbol: String,
    val winnerSymbol: String?,
    val winningCells: Set<Int>,
    val isDraw: Boolean,
)

data class ElziBillSplit(
    val title: String,
    val currency: String,
    val totalAmount: Double,
    val splitCount: Int,
) {
    val perPerson: Double
        get() = totalAmount / splitCount.coerceAtLeast(1)
}

data class ElziCountdown(
    val title: String,
    val targetEpochMs: Long,
)

data class ElziQuiz(
    val question: String,
    val correctIndex: Int,
    val options: List<String>,
)

data class ElziBurnMessage(
    val durationSec: Int,
    val secretText: String,
)

data class ElziContactCard(
    val userId: String,
    val displayName: String,
    val handle: String,
    val avatarColor: Int,
    val keyFingerprint: String,
    val statusBio: String,
)

val ElziStickerCatalog: List<ElziSticker> = listOf(
    ElziSticker("love", "💖", "Love you!", 0xFFE6397A),
    ElziSticker("hugs", "🤗", "Big hugs!", 0xFFFF6B9D),
    ElziSticker("omw", "🏃‍♀️", "On my way!", 0xFF9C27B0),
    ElziSticker("yaaas", "✨", "Yaaas!", 0xFFF06292),
    ElziSticker("gm", "🌸", "Good morning", 0xFFFF8A65),
    ElziSticker("coffee", "☕", "Coffee time", 0xFF8D6E63),
    ElziSticker("miss", "🥺", "Miss you!", 0xFFEC407A),
    ElziSticker("thanks", "🎀", "Thank you!", 0xFFAB47BC),
    ElziSticker("congrats", "🎉", "Congrats!", 0xFFFFA726),
    ElziSticker("gn", "🌙", "Good night", 0xFF5C6BC0),
    ElziSticker("lol", "😂", "So funny!", 0xFF26A69A),
    ElziSticker("pink", "💅", "Elzi vibes", 0xFFD81B60),
)

object ElziMessageFormatter {

    // --- ENCRYPTED POLLS ---

    fun encodePoll(question: String, options: List<String>): String {
        val cleanQ = question.trim().replace("\n", " ").take(240)
        val cleanOpts = options
            .map { it.trim().replace("\n", " ").take(120) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(6)
        return buildString {
            append(POLL_PREFIX)
            append('\n')
            append(cleanQ)
            cleanOpts.forEach { opt ->
                append('\n')
                append(opt)
            }
        }
    }

    fun parsePoll(plaintext: String): ElziPoll? {
        if (!plaintext.startsWith("$POLL_PREFIX\n")) return null
        val lines = plaintext.split('\n')
        if (lines.size < 4) return null
        val question = lines[1].trim()
        val options = lines.drop(2).map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        if (question.isEmpty() || options.size < 2) return null
        return ElziPoll(question = question, options = options)
    }

    fun pollVoteToken(optionIndex: Int): String = "$POLL_VOTE_PREFIX$optionIndex"

    fun isPollVoteValue(value: String): Boolean = value.startsWith(POLL_VOTE_PREFIX)

    fun extractPollVotes(
        reactions: Map<String, String>,
        optionCount: Int,
    ): List<Set<String>> {
        val buckets = List(optionCount) { mutableSetOf<String>() }
        reactions.forEach { (uid, value) ->
            if (value.startsWith(POLL_VOTE_PREFIX)) {
                val idx = value.removePrefix(POLL_VOTE_PREFIX).toIntOrNull()
                if (idx != null && idx in 0 until optionCount) {
                    buckets[idx].add(uid)
                }
            }
        }
        return buckets
    }

    // --- WHISPER / TAP-TO-REVEAL SECRET MESSAGES ---

    fun encodeWhisper(secretText: String): String {
        return "$WHISPER_PREFIX${secretText.trim()}"
    }

    fun parseWhisper(plaintext: String): String? {
        if (plaintext.startsWith(WHISPER_PREFIX)) {
            val content = plaintext.removePrefix(WHISPER_PREFIX).trim()
            return content.ifEmpty { null }
        }
        val trimmed = plaintext.trim()
        if (trimmed.length > 4 && trimmed.startsWith("||") && trimmed.endsWith("||")) {
            val inner = trimmed.substring(2, trimmed.length - 2).trim()
            if (inner.isNotEmpty()) return inner
        }
        return null
    }

    // --- ENCRYPTED SHARED CHECKLISTS ---

    fun encodeChecklist(title: String, items: List<String>): String {
        val cleanTitle = title.trim().replace("\n", " ").take(160)
        val cleanItems = items
            .map { it.trim().replace("\n", " ").take(120) }
            .filter { it.isNotEmpty() }
            .take(10)
        return buildString {
            append(CHECKLIST_PREFIX)
            append('\n')
            append(cleanTitle)
            cleanItems.forEach { item ->
                append('\n')
                append(item)
            }
        }
    }

    fun parseChecklist(plaintext: String): ElziChecklist? {
        if (!plaintext.startsWith("$CHECKLIST_PREFIX\n")) return null
        val lines = plaintext.split('\n')
        if (lines.size < 3) return null
        val title = lines[1].trim()
        val items = lines.drop(2).map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        if (title.isEmpty() || items.isEmpty()) return null
        return ElziChecklist(title = title, items = items)
    }

    fun checklistReactionKey(index: Int): String = "$CHECKLIST_KEY_PREFIX$index"

    fun isInternalReactionEntry(key: String, value: String): Boolean {
        return key.startsWith(CHECKLIST_KEY_PREFIX) ||
            key.startsWith(TTT_KEY_PREFIX) ||
            value.startsWith(POLL_VOTE_PREFIX) ||
            value.startsWith(RSVP_PREFIX) ||
            value.startsWith(QUIZ_ANS_PREFIX) ||
            value == BILL_PAID_TOKEN ||
            value == HYPE_TOKEN ||
            value == "checked"
    }

    fun extractCheckedIndices(reactions: Map<String, String>, itemCount: Int): Set<Int> {
        val result = mutableSetOf<Int>()
        reactions.forEach { (key, value) ->
            if (key.startsWith(CHECKLIST_KEY_PREFIX) && value == "checked") {
                val idx = key.removePrefix(CHECKLIST_KEY_PREFIX).toIntOrNull()
                if (idx != null && idx in 0 until itemCount) {
                    result.add(idx)
                }
            }
        }
        return result
    }

    // --- ENCRYPTED EVENT & RSVP CARDS ---

    fun encodeEvent(title: String, dateTime: String, location: String, note: String): String {
        val cleanTitle = title.trim().replace("\n", " ").take(140)
        val cleanWhen = dateTime.trim().replace("\n", " ").take(100)
        val cleanWhere = location.trim().replace("\n", " ").take(120)
        val cleanNote = note.trim().replace("\n", " ").take(240)
        return buildString {
            append(EVENT_PREFIX).append('\n')
            append(cleanTitle).append('\n')
            append(cleanWhen).append('\n')
            append(cleanWhere).append('\n')
            append(cleanNote)
        }
    }

    fun parseEvent(plaintext: String): ElziEvent? {
        if (!plaintext.startsWith("$EVENT_PREFIX\n")) return null
        val lines = plaintext.split('\n')
        if (lines.size < 3) return null
        val title = lines.getOrNull(1)?.trim().orEmpty()
        val dateTime = lines.getOrNull(2)?.trim().orEmpty()
        val location = lines.getOrNull(3)?.trim().orEmpty()
        val note = lines.getOrNull(4)?.trim().orEmpty()
        if (title.isEmpty() || dateTime.isEmpty()) return null
        return ElziEvent(title = title, dateTime = dateTime, location = location, note = note)
    }

    fun rsvpReactionToken(choice: String): String = "$RSVP_PREFIX$choice"

    fun extractEventRsvps(reactions: Map<String, String>): ElziEventRsvps {
        val going = mutableSetOf<String>()
        val maybe = mutableSetOf<String>()
        val cantGo = mutableSetOf<String>()
        reactions.forEach { (uid, value) ->
            when (value) {
                "${RSVP_PREFIX}yes" -> going.add(uid)
                "${RSVP_PREFIX}maybe" -> maybe.add(uid)
                "${RSVP_PREFIX}no" -> cantGo.add(uid)
            }
        }
        return ElziEventRsvps(goingUids = going, maybeUids = maybe, cantGoUids = cantGo)
    }

    // --- EXPRESSIVE ELZI STICKERS ---

    fun encodeSticker(sticker: ElziSticker): String {
        return "$STICKER_PREFIX${sticker.id}|${sticker.emoji}|${sticker.label}"
    }

    fun parseSticker(plaintext: String): ElziSticker? {
        if (!plaintext.startsWith(STICKER_PREFIX)) return null
        val parts = plaintext.removePrefix(STICKER_PREFIX).split('|')
        if (parts.size < 3) return null
        val id = parts[0].trim()
        val catalogMatch = ElziStickerCatalog.firstOrNull { it.id == id }
        if (catalogMatch != null) return catalogMatch
        val emoji = parts[1].trim().ifEmpty { "🌸" }
        val label = parts[2].trim().ifEmpty { "Sticker" }
        return ElziSticker(id = id, emoji = emoji, label = label, accentHex = 0xFFE6397A)
    }

    // --- LIVE IN-CHAT ENCRYPTED TIC-TAC-TOE ---

    private val tttWinLines = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6),
    )

    fun encodeTicTacToe(creatorUid: String, creatorName: String): String {
        val cleanName = creatorName.trim().replace("|", " ").replace("\n", " ").take(40).ifBlank { "Player" }
        return "$TTT_PREFIX$creatorUid|$cleanName"
    }

    fun parseTicTacToe(plaintext: String): ElziTicTacToe? {
        if (!plaintext.startsWith(TTT_PREFIX)) return null
        val parts = plaintext.removePrefix(TTT_PREFIX).split('|')
        if (parts.size < 2) return null
        val uid = parts[0].trim()
        val name = parts[1].trim().ifEmpty { "Player" }
        if (uid.isEmpty()) return null
        return ElziTicTacToe(creatorUid = uid, creatorName = name)
    }

    fun ticTacToeCellKey(cellIndex: Int): String = "$TTT_KEY_PREFIX$cellIndex"

    fun evaluateTicTacToe(reactions: Map<String, String>): TicTacToeState {
        val board = MutableList(9) { "" }
        for (i in 0 until 9) {
            val raw = reactions[ticTacToeCellKey(i)] ?: continue
            val sym = raw.substringBefore(':')
            if (sym == "X" || sym == "O") {
                board[i] = sym
            }
        }
        val xCount = board.count { it == "X" }
        val oCount = board.count { it == "O" }
        val nextSymbol = if (xCount <= oCount) "X" else "O"

        var winner: String? = null
        var winCells = emptySet<Int>()
        for (line in tttWinLines) {
            val a = board[line[0]]
            if (a.isNotEmpty() && a == board[line[1]] && a == board[line[2]]) {
                winner = a
                winCells = line.toSet()
                break
            }
        }
        val isDraw = winner == null && board.all { it.isNotEmpty() }
        return TicTacToeState(
            board = board,
            nextSymbol = nextSymbol,
            winnerSymbol = winner,
            winningCells = winCells,
            isDraw = isDraw,
        )
    }

    // --- ENCRYPTED EXPENSE / BILL SPLITTER ---

    fun encodeBillSplit(title: String, currency: String, totalAmount: Double, splitCount: Int): String {
        val cleanTitle = title.trim().replace("|", " ").replace("\n", " ").take(80)
        val cleanCur = currency.trim().take(4).ifEmpty { "$" }
        val cleanAmt = String.format(Locale.US, "%.2f", totalAmount.coerceAtLeast(0.01))
        val cleanCount = splitCount.coerceIn(2, 12)
        return "$SPLIT_PREFIX$cleanTitle|$cleanCur|$cleanAmt|$cleanCount"
    }

    fun parseBillSplit(plaintext: String): ElziBillSplit? {
        if (!plaintext.startsWith(SPLIT_PREFIX)) return null
        val parts = plaintext.removePrefix(SPLIT_PREFIX).split('|')
        if (parts.size < 4) return null
        val title = parts[0].trim()
        val currency = parts[1].trim().ifEmpty { "$" }
        val amount = parts[2].toDoubleOrNull() ?: return null
        val count = parts[3].toIntOrNull()?.coerceIn(2, 12) ?: return null
        if (title.isEmpty() || amount <= 0.0) return null
        return ElziBillSplit(title = title, currency = currency, totalAmount = amount, splitCount = count)
    }

    fun billPaidToken(): String = BILL_PAID_TOKEN

    fun extractPaidUids(reactions: Map<String, String>): Set<String> {
        return reactions.entries
            .filter { (_, v) -> v == BILL_PAID_TOKEN }
            .map { it.key }
            .toSet()
    }

    // --- LIVE ENCRYPTED COUNTDOWN CARDS ---

    fun encodeCountdown(title: String, targetEpochMs: Long): String {
        val cleanTitle = title.trim().replace("|", " ").replace("\n", " ").take(80).ifBlank { "Countdown" }
        return "$COUNTDOWN_PREFIX$cleanTitle|$targetEpochMs"
    }

    fun parseCountdown(plaintext: String): ElziCountdown? {
        if (!plaintext.startsWith(COUNTDOWN_PREFIX)) return null
        val parts = plaintext.removePrefix(COUNTDOWN_PREFIX).split('|')
        if (parts.size < 2) return null
        val title = parts[0].trim()
        val epoch = parts[1].trim().toLongOrNull() ?: return null
        if (title.isEmpty() || epoch <= 0L) return null
        return ElziCountdown(title = title, targetEpochMs = epoch)
    }

    fun hypeToken(): String = HYPE_TOKEN

    fun extractHypeUids(reactions: Map<String, String>): Set<String> {
        return reactions.entries
            .filter { (_, v) -> v == HYPE_TOKEN }
            .map { it.key }
            .toSet()
    }

    fun formatCountdownParts(targetEpochMs: Long, nowMs: Long = System.currentTimeMillis()): List<Pair<String, String>> {
        val diffSec = ((targetEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
        val days = diffSec / 86_400L
        val hours = (diffSec % 86_400L) / 3_600L
        val mins = (diffSec % 3_600L) / 60L
        val secs = diffSec % 60L
        return listOf(
            String.format(Locale.US, "%02d", days) to "DAYS",
            String.format(Locale.US, "%02d", hours) to "HRS",
            String.format(Locale.US, "%02d", mins) to "MIN",
            String.format(Locale.US, "%02d", secs) to "SEC",
        )
    }

    // --- ENCRYPTED TRIVIA QUIZ CARDS ---

    fun encodeQuiz(question: String, options: List<String>, correctIndex: Int): String {
        val cleanQ = question.trim().replace("\n", " ").take(200)
        val cleanOpts = options.map { it.trim().replace("\n", " ").take(100) }.filter { it.isNotEmpty() }.take(4)
        val safeIdx = correctIndex.coerceIn(0, (cleanOpts.size - 1).coerceAtLeast(0))
        return buildString {
            append(QUIZ_PREFIX).append('\n')
            append(cleanQ).append('\n')
            append(safeIdx)
            cleanOpts.forEach { opt ->
                append('\n').append(opt)
            }
        }
    }

    fun parseQuiz(plaintext: String): ElziQuiz? {
        if (!plaintext.startsWith("$QUIZ_PREFIX\n")) return null
        val lines = plaintext.split('\n')
        if (lines.size < 5) return null
        val question = lines[1].trim()
        val correctIdx = lines[2].trim().toIntOrNull() ?: return null
        val options = lines.drop(3).map { it.trim() }.filter { it.isNotEmpty() }.take(4)
        if (question.isEmpty() || options.size < 2 || correctIdx !in options.indices) return null
        return ElziQuiz(question = question, correctIndex = correctIdx, options = options)
    }

    fun quizAnswerToken(optionIndex: Int): String = "$QUIZ_ANS_PREFIX$optionIndex"

    fun extractQuizAnswers(reactions: Map<String, String>, optionCount: Int): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        reactions.forEach { (uid, value) ->
            if (value.startsWith(QUIZ_ANS_PREFIX)) {
                val idx = value.removePrefix(QUIZ_ANS_PREFIX).toIntOrNull()
                if (idx != null && idx in 0 until optionCount) {
                    result[uid] = idx
                }
            }
        }
        return result
    }

    // --- VIEW-ONCE SELF-DESTRUCTING PHOTOS ---

    fun encodeViewOnceCaption(caption: String): String {
        return "$VIEWONCE_PREFIX${caption.trim()}"
    }

    fun isViewOnceCaption(plaintext: String): Boolean = plaintext.startsWith(VIEWONCE_PREFIX)

    fun parseViewOnceCaption(plaintext: String): String? {
        if (!plaintext.startsWith(VIEWONCE_PREFIX)) return null
        return plaintext.removePrefix(VIEWONCE_PREFIX).trim()
    }

    // --- BURN-AFTER-READING EPHEMERAL SELF-DESTRUCT MESSAGES ---

    fun encodeBurnMessage(durationSec: Int, secretText: String): String {
        val safeSec = durationSec.coerceIn(5, 300)
        return "$BURN_PREFIX$safeSec|${secretText.trim()}"
    }

    fun parseBurnMessage(plaintext: String): ElziBurnMessage? {
        if (!plaintext.startsWith(BURN_PREFIX)) return null
        val rest = plaintext.removePrefix(BURN_PREFIX)
        val sep = rest.indexOf('|')
        if (sep <= 0) return null
        val duration = rest.substring(0, sep).trim().toIntOrNull()?.coerceIn(5, 300) ?: return null
        val secret = rest.substring(sep + 1).trim()
        if (secret.isEmpty()) return null
        return ElziBurnMessage(durationSec = duration, secretText = secret)
    }

    // --- ENCRYPTED VERIFIED CONTACT CARDS (ZERO RAW PHONE / EMAIL PII) ---

    fun encodeContactCard(
        userId: String,
        displayName: String,
        handle: String,
        avatarColor: Int,
        keyFingerprint: String,
        statusBio: String = "",
    ): String {
        fun clean(s: String, max: Int) = s.replace("|", " ").replace("\n", " ").trim().take(max)
        val safeUid = clean(userId, 128)
        val safeName = clean(displayName, 60).ifBlank { "Elzi Contact" }
        val safeHandle = clean(handle.removePrefix("@"), 32).ifBlank { "elzi_user" }
        val safeColor = avatarColor.coerceIn(0, 7)
        val safeFp = clean(keyFingerprint, 64)
        val safeBio = clean(statusBio, 120)
        return "$CONTACT_CARD_PREFIX$safeUid|$safeName|$safeHandle|$safeColor|$safeFp|$safeBio"
    }

    fun parseContactCard(plaintext: String): ElziContactCard? {
        if (!plaintext.startsWith(CONTACT_CARD_PREFIX)) return null
        val parts = plaintext.removePrefix(CONTACT_CARD_PREFIX).split("|", limit = 6)
        if (parts.size < 5) return null
        val uid = parts[0].trim()
        val name = parts[1].trim()
        val handle = parts[2].trim().removePrefix("@")
        val color = parts[3].trim().toIntOrNull()?.coerceIn(0, 7) ?: 0
        val fp = parts[4].trim()
        val bio = parts.getOrNull(5)?.trim().orEmpty()
        if (uid.isEmpty() || name.isEmpty()) return null
        return ElziContactCard(
            userId = uid,
            displayName = name,
            handle = handle.ifBlank { "elzi_user" },
            avatarColor = color,
            keyFingerprint = fp,
            statusBio = bio,
        )
    }

    // --- CHAT TRANSCRIPT EXPORT ---

    fun formatExportTranscript(chatTitle: String, messages: List<DecryptedMessage>): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return buildString {
            appendLine("Elzi Encrypted Chat Export — $chatTitle")
            appendLine("Exported on ${dateFmt.format(Date())}")
            appendLine("----------------------------------------")
            messages.filter { !it.deleted }.forEach { msg ->
                val ts = if (msg.createdAtMs > 0L) dateFmt.format(Date(msg.createdAtMs)) else ""
                val body = when (msg.messageType) {
                    "image" -> when {
                        isViewOnceCaption(msg.plaintext) -> "[View-Once Photo]"
                        msg.plaintext.isNotBlank() -> "[Photo] ${msg.plaintext}"
                        else -> "[Photo]"
                    }
                    "audio" -> "[Voice note ${msg.mediaDurationSec}s]"
                    "file" -> "[File: ${msg.mediaFileName.ifBlank { "Document" }}]"
                    else -> formatChatListPreview(msg.plaintext)
                }
                appendLine("[$ts] ${msg.senderName}: $body")
            }
        }
    }

    // --- URL EXTRACTION FOR CHAT MEDIA HUB ---

    private val urlOnlyRegex = Regex("""https?://[^\s<>()]+""")

    fun extractUrls(text: String): List<String> {
        return urlOnlyRegex.findAll(text).map { it.value }.distinct().toList()
    }

    // --- ON-DEVICE CONTEXTUAL QUICK REPLIES ---

    fun suggestQuickReplies(plaintext: String, messageType: String): List<String> {
        if (parseCountdown(plaintext) != null) return listOf("So hyped! 🔥", "Can't wait! 🎉", "Counting down! ⏳")
        if (parseQuiz(plaintext) != null) return listOf("Got it! 🧠", "Tricky one 😂", "Send another quiz!")
        if (isViewOnceCaption(plaintext)) return listOf("Whoa! 👀", "Love it! 🔥", "Secret safe 🤫")
        if (parseTicTacToe(plaintext) != null) return listOf("Your move! 🎮", "Good game! 🏆", "Rematch? 🔥")
        if (parseBillSplit(plaintext) != null) return listOf("Just paid! ✅", "Sending now 💸", "Thanks for splitting!")
        if (parseEvent(plaintext) != null) return listOf("Count me in! 🎉", "I'll check my schedule", "Can't wait! ✨")
        if (parseSticker(plaintext) != null) return listOf("Aww! 💖", "Haha love that! ✨", "Right back at you! 🌸")
        if (parsePoll(plaintext) != null) return listOf("Voted! ✅", "Great options", "Let's decide soon")
        if (parseChecklist(plaintext) != null) return listOf("On it! ✅", "Added mine", "All done!")
        if (parseWhisper(plaintext) != null) return listOf("Ooh! 🤫", "Got it 👀", "Haha love this")
        if (parseContactCard(plaintext) != null) return listOf("Thanks for sharing! 🙌", "Messaging them now 💬", "Saved! ✨")
        when (messageType) {
            "image" -> return listOf("Love this! ❤️", "So cute! ✨", "Amazing shot!")
            "audio" -> return listOf("Listening now 🎧", "Got it! 👍", "Haha 😂")
            "file" -> return listOf("Got the file 👍", "Thanks! Checking now", "Saved it ✅")
        }
        val lower = plaintext.trim().lowercase()
        if (lower.isEmpty()) return emptyList()
        return when {
            lower.endsWith("?") || lower.startsWith("are you") || lower.startsWith("can you") || lower.startsWith("do you") ->
                listOf("Yes! 👍", "On my way", "Let me check")
            lower.contains("thank") || lower.contains("thx") ->
                listOf("You're welcome! 🌸", "Anytime! ❤️", "No problem!")
            lower.contains("sorry") || lower.contains("my bad") ->
                listOf("No worries! ❤️", "All good!", "It's totally fine")
            lower.startsWith("hi") || lower.startsWith("hey") || lower.startsWith("hello") || lower.contains("good morning") ->
                listOf("Hey! 👋", "How are you? 🌸", "What's up?")
            lower.contains("miss you") || lower.contains("love you") ->
                listOf("Miss you too! ❤️", "Aww 🥰", "Love you! 💕")
            else -> listOf("Got it 👍", "Sounds good! ✨", "Haha 😂")
        }
    }

    // --- CHAT LIST & REPLY SNIPPET PREVIEW ---

    fun formatChatListPreview(decryptedText: String): String {
        if (isViewOnceCaption(decryptedText)) {
            return "\uD83D\uDCA3 View-once photo"
        }
        parseCountdown(decryptedText)?.let { cd ->
            return "\u23F3 Countdown: ${cd.title}"
        }
        parseQuiz(decryptedText)?.let { q ->
            return "\uD83E\uDDE0 Quiz: ${q.question}"
        }
        parseTicTacToe(decryptedText)?.let {
            return "\uD83C\uDFAE Tic-Tac-Toe Game"
        }
        parseBillSplit(decryptedText)?.let { split ->
            return "\uD83D\uDCB8 Split: ${split.title} (${split.currency}${String.format(Locale.US, "%.2f", split.perPerson)}/ea)"
        }
        parseEvent(decryptedText)?.let { event ->
            return "\uD83D\uDCC5 Event: ${event.title}"
        }
        parseSticker(decryptedText)?.let { sticker ->
            return "${sticker.emoji} Sticker: ${sticker.label}"
        }
        parsePoll(decryptedText)?.let { poll ->
            return "\uD83D\uDCCA Poll: ${poll.question}"
        }
        parseChecklist(decryptedText)?.let { list ->
            return "\u2611\uFE0F Checklist: ${list.title}"
        }
        parseBurnMessage(decryptedText)?.let { burn ->
            return "\uD83D\uDD25 Self-destructing message (${burn.durationSec}s)"
        }
        parseContactCard(decryptedText)?.let { card ->
            return "\uD83D\uDC64 Contact: ${card.displayName} (@${card.handle})"
        }
        if (parseWhisper(decryptedText) != null) {
            return "\uD83E\uDD2B Secret whisper (tap to reveal)"
        }
        return decryptedText
            .replace(Regex("\\*([^*\n]+)\\*"), "$1")
            .replace(Regex("_([^_\n]+)_"), "$1")
            .replace(Regex("~([^~\n]+)~"), "$1")
            .replace(Regex("`([^`\n]+)`"), "$1")
    }

    // --- CALENDAR DATE DIVIDERS ---

    fun isSameCalendarDay(tsA: Long, tsB: Long): Boolean {
        if (tsA <= 0L || tsB <= 0L) return true
        val calA = Calendar.getInstance().apply { timeInMillis = tsA }
        val calB = Calendar.getInstance().apply { timeInMillis = tsB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun formatDateHeader(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return "Today"
        if (isSameCalendarDay(timestampMs, nowMs)) return "Today"
        val yesterdayMs = nowMs - 86_400_000L
        if (isSameCalendarDay(timestampMs, yesterdayMs)) return "Yesterday"
        val calMsg = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val pattern = if (calMsg.get(Calendar.YEAR) == calNow.get(Calendar.YEAR)) {
            "EEE, MMM d"
        } else {
            "MMM d, yyyy"
        }
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestampMs))
    }

    fun formatMessageTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs))
    }

    // --- RICH MARKDOWN + CLICKABLE LINKS + @MENTIONS + SEARCH HIGHLIGHT ---

    private val tokenRegex = Regex(
        """(https?://[^\s<>()]+)|`([^`\n]+)`|\*([^*\n]+)\*|_([^_\n]+)_|~([^~\n]+)~|(?<![A-Za-z0-9_.])(@[A-Za-z0-9_.-]{2,32})"""
    )

    private val activeMentionRegex = Regex("""(?:^|\s)@([A-Za-z0-9_.-]{0,24})$""")

    /**
     * If the user is currently typing an @mention at the end of [draft], returns the query token
     * after '@' (empty string when just "@" was typed); otherwise null.
     */
    fun extractActiveMentionQuery(draft: String): String? {
        val match = activeMentionRegex.find(draft) ?: return null
        return match.groupValues[1]
    }

    /**
     * Replaces the active trailing "@query" token in [draft] with "@cleanToken ".
     */
    fun applyMentionToDraft(draft: String, rawToken: String): String {
        val cleanToken = rawToken.trim()
            .removePrefix("@")
            .replace(Regex("""\s+"""), "_")
            .replace(Regex("""[^A-Za-z0-9_.-]"""), "")
            .take(32)
        if (cleanToken.isEmpty()) return draft
        val match = activeMentionRegex.find(draft) ?: return "$draft@$cleanToken "
        val atIndex = draft.lastIndexOf('@')
        if (atIndex < 0) return "$draft@$cleanToken "
        return draft.substring(0, atIndex) + "@$cleanToken "
    }

    /**
     * Formats remaining pin expiry duration into a crisp human label (e.g. "23h left", "6d left", "Pinned").
     */
    fun formatPinExpiryLabel(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (expiresAtMs <= 0L) return "Pinned"
        val remainingMs = expiresAtMs - nowMs
        if (remainingMs <= 0L) return "Expired"
        val hours = remainingMs / 3_600_000L
        return when {
            hours >= 48L -> "${hours / 24L}d left"
            hours >= 1L -> "${hours}h left"
            else -> "${((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)}m left"
        }
    }

    fun formatRichMessageText(
        rawText: String,
        linkColor: Color,
        codeBackground: Color,
        searchQuery: String = "",
        highlightBackground: Color = Color(0xFFFFD54F),
        highlightTextColor: Color = Color(0xFF2B0E1D),
    ): AnnotatedString {
        val formatted = buildAnnotatedString {
            var cursor = 0
            for (match in tokenRegex.findAll(rawText)) {
                if (match.range.first > cursor) {
                    append(rawText.substring(cursor, match.range.first))
                }
                val url = match.groups[1]?.value
                val code = match.groups[2]?.value
                val bold = match.groups[3]?.value
                val italic = match.groups[4]?.value
                val strike = match.groups[5]?.value
                val mention = match.groups[6]?.value

                when {
                    url != null -> {
                        val start = length
                        append(url)
                        addLink(
                            url = LinkAnnotation.Url(
                                url = url,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = linkColor,
                                        textDecoration = TextDecoration.Underline,
                                        fontWeight = FontWeight.Medium,
                                    )
                                ),
                            ),
                            start = start,
                            end = length,
                        )
                    }
                    code != null -> {
                        val start = length
                        append(" $code ")
                        addStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = codeBackground,
                            ),
                            start = start,
                            end = length,
                        )
                    }
                    bold != null -> {
                        val start = length
                        append(bold)
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
                    }
                    italic != null -> {
                        val start = length
                        append(italic)
                        addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
                    }
                    strike != null -> {
                        val start = length
                        append(strike)
                        addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, length)
                    }
                    mention != null -> {
                        val start = length
                        append(mention)
                        addStyle(
                            SpanStyle(
                                color = linkColor,
                                background = codeBackground,
                                fontWeight = FontWeight.Bold,
                            ),
                            start = start,
                            end = length,
                        )
                    }
                }
                cursor = match.range.last + 1
            }
            if (cursor < rawText.length) {
                append(rawText.substring(cursor))
            }
        }

        val cleanQuery = searchQuery.trim()
        if (cleanQuery.isEmpty()) return formatted

        val rendered = formatted.text
        return buildAnnotatedString {
            append(formatted)
            var searchIndex = rendered.indexOf(cleanQuery, startIndex = 0, ignoreCase = true)
            while (searchIndex >= 0) {
                addStyle(
                    SpanStyle(
                        background = highlightBackground,
                        color = highlightTextColor,
                        fontWeight = FontWeight.Bold,
                    ),
                    start = searchIndex,
                    end = searchIndex + cleanQuery.length,
                )
                searchIndex = rendered.indexOf(
                    cleanQuery,
                    startIndex = searchIndex + cleanQuery.length,
                    ignoreCase = true,
                )
            }
        }
    }

    // --- ON-DEVICE ZERO-KNOWLEDGE CHAT ANALYTICS ---

    fun computeChatInsights(
        messages: List<DecryptedMessage>,
        currentUserId: String,
    ): ChatThreadInsights {
        val active = messages.filter { !it.deleted }
        if (active.isEmpty()) return ChatThreadInsights()

        var sentByMe = 0
        var receivedFromPeer = 0
        var photoCount = 0
        var voiceCount = 0
        var fileCount = 0
        var interactiveCount = 0
        var totalWords = 0
        val emojiCounts = mutableMapOf<String, Int>()
        val hourBuckets = IntArray(24)
        val cal = Calendar.getInstance()

        active.forEach { msg ->
            if (msg.senderUid == currentUserId) sentByMe++ else receivedFromPeer++
            when (msg.messageType) {
                "image" -> photoCount++
                "audio" -> voiceCount++
                "file" -> fileCount++
                else -> {
                    val isSpecial = parsePoll(msg.plaintext) != null ||
                        parseChecklist(msg.plaintext) != null ||
                        parseEvent(msg.plaintext) != null ||
                        parseTicTacToe(msg.plaintext) != null ||
                        parseBillSplit(msg.plaintext) != null ||
                        parseCountdown(msg.plaintext) != null ||
                        parseQuiz(msg.plaintext) != null ||
                        parseBurnMessage(msg.plaintext) != null
                    if (isSpecial) {
                        interactiveCount++
                    } else if (parseWhisper(msg.plaintext) == null && parseSticker(msg.plaintext) == null) {
                        totalWords += msg.plaintext.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                    }
                }
            }
            msg.reactions.forEach { (key, value) ->
                if (!isInternalReactionEntry(key, value) && value.isNotBlank()) {
                    emojiCounts[value] = (emojiCounts[value] ?: 0) + 1
                }
            }
            if (msg.createdAtMs > 0L) {
                cal.timeInMillis = msg.createdAtMs
                hourBuckets[cal.get(Calendar.HOUR_OF_DAY)]++
            }
        }

        val peakHourIdx = hourBuckets.indices.maxByOrNull { hourBuckets[it] } ?: -1
        val peakHourLabel = if (peakHourIdx >= 0 && hourBuckets[peakHourIdx] > 0) {
            when {
                peakHourIdx == 0 -> "12 AM"
                peakHourIdx < 12 -> "$peakHourIdx AM"
                peakHourIdx == 12 -> "12 PM"
                else -> "${peakHourIdx - 12} PM"
            }
        } else "—"

        val topEmojis = emojiCounts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        return ChatThreadInsights(
            totalMessages = active.size,
            sentByMe = sentByMe,
            receivedFromPeer = receivedFromPeer,
            photoCount = photoCount,
            voiceCount = voiceCount,
            fileCount = fileCount,
            interactiveCount = interactiveCount,
            totalWords = totalWords,
            peakHourLabel = peakHourLabel,
            topEmojis = topEmojis,
        )
    }
}

data class ChatThreadInsights(
    val totalMessages: Int = 0,
    val sentByMe: Int = 0,
    val receivedFromPeer: Int = 0,
    val photoCount: Int = 0,
    val voiceCount: Int = 0,
    val fileCount: Int = 0,
    val interactiveCount: Int = 0,
    val totalWords: Int = 0,
    val peakHourLabel: String = "—",
    val topEmojis: List<Pair<String, Int>> = emptyList(),
)

