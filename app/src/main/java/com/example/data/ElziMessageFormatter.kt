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
private const val WHISPER_PREFIX = "[ELZI_WHISPER_V1]|"
private const val POLL_VOTE_PREFIX = "poll:"
private const val RSVP_PREFIX = "rsvp:"
private const val CHECKLIST_KEY_PREFIX = "chk_"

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
            value.startsWith(POLL_VOTE_PREFIX) ||
            value.startsWith(RSVP_PREFIX) ||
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

    // --- URL EXTRACTION FOR CHAT MEDIA HUB ---

    private val urlOnlyRegex = Regex("""https?://[^\s<>()]+""")

    fun extractUrls(text: String): List<String> {
        return urlOnlyRegex.findAll(text).map { it.value }.distinct().toList()
    }

    // --- ON-DEVICE CONTEXTUAL QUICK REPLIES ---

    fun suggestQuickReplies(plaintext: String, messageType: String): List<String> {
        if (parseEvent(plaintext) != null) return listOf("Count me in! 🎉", "I'll check my schedule", "Can't wait! ✨")
        if (parseSticker(plaintext) != null) return listOf("Aww! 💖", "Haha love that! ✨", "Right back at you! 🌸")
        if (parsePoll(plaintext) != null) return listOf("Voted! ✅", "Great options", "Let's decide soon")
        if (parseChecklist(plaintext) != null) return listOf("On it! ✅", "Added mine", "All done!")
        if (parseWhisper(plaintext) != null) return listOf("Ooh! 🤫", "Got it 👀", "Haha love this")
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

    // --- RICH MARKDOWN + CLICKABLE LINKS + SEARCH HIGHLIGHT ---

    private val tokenRegex = Regex(
        """(https?://[^\s<>()]+)|`([^`\n]+)`|\*([^*\n]+)\*|_([^_\n]+)_|~([^~\n]+)~"""
    )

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
}
