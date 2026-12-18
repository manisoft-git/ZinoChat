package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.graphics.Color
import com.example.auth.isSha1ConfigError
import com.example.crypto.ElziCryptoManager
import com.example.data.AppAppearanceMode
import com.example.data.AppAppearanceStore
import com.example.data.ChatDraftStore
import com.example.data.ChatFontScaleStore
import com.example.data.ChatFontSize
import com.example.data.ChatLockStore
import com.example.data.ChatMoodTheme
import com.example.data.ChatThemeStore
import com.example.data.ElziMessageFormatter
import com.example.data.ElziStickerCatalog
import com.example.data.PinnedMessageStore
import com.example.data.ScheduledMessageStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ElziCryptoTest {

    private fun newManager(): ElziCryptoManager {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return ElziCryptoManager(context)
    }

    @Test
    fun `two phones derive identical chat key regardless of participant ordering and decrypt text and emojis`() {
        val phoneA = newManager()
        val phoneB = newManager()

        val uidAlice = "uid_alice_phone_1"
        val uidBob = "uid_bob_phone_2"
        val chatId = "dm_${uidAlice}_${uidBob}"

        val keyOnPhoneA = phoneA.deriveChatSessionKey(chatId, listOf(uidAlice, uidBob))
        val keyOnPhoneB = phoneB.deriveChatSessionKey(chatId, listOf(uidBob, uidAlice))

        assertArrayEquals(keyOnPhoneA.encoded, keyOnPhoneB.encoded)

        val originalMessage = "Hey! Did this arrive cleanly on your phone? \uD83C\uDF38\u2728"
        val encrypted = phoneA.encryptText(originalMessage, keyOnPhoneA)
        val decryptedOnPhoneB = phoneB.decryptText(
            encrypted.ciphertextBase64,
            encrypted.ivBase64,
            keyOnPhoneB,
        )

        assertEquals(originalMessage, decryptedOnPhoneB)
    }

    @Test
    fun `reinstall with fresh device storage still decrypts prior messages and binary media`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val beforeReinstall = ElziCryptoManager(context)

        val chatId = "dm_userA_userB"
        val participants = listOf("userA", "userB")

        val keyBefore = beforeReinstall.deriveChatSessionKey(chatId, participants)
        val encryptedMsg = beforeReinstall.encryptText("Saved before reinstall", keyBefore)
        val mediaBytes = ByteArray(1024) { idx -> ((idx * 31) and 0xFF).toByte() }
        val encryptedMedia = beforeReinstall.encryptBytes(mediaBytes, keyBefore)

        // Wipe local prefs to simulate complete uninstall + reinstall on a new phone
        context.getSharedPreferences("elzino_e2ee_keystore_vault", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val afterReinstall = ElziCryptoManager(context)
        val keyAfter = afterReinstall.deriveChatSessionKey(chatId, participants.reversed())

        assertEquals(
            "Saved before reinstall",
            afterReinstall.decryptText(encryptedMsg.ciphertextBase64, encryptedMsg.ivBase64, keyAfter),
        )
        assertArrayEquals(
            mediaBytes,
            afterReinstall.decryptBytes(encryptedMedia.ciphertextBase64, encryptedMedia.ivBase64, keyAfter),
        )
    }

    @Test
    fun `three phone group chat decrypts identically across all members`() {
        val phone1 = newManager()
        val phone2 = newManager()
        val phone3 = newManager()

        val groupId = "grp_manisoft_squad_01"
        val key1 = phone1.deriveChatSessionKey(groupId, listOf("u1", "u2", "u3"))
        val key2 = phone2.deriveChatSessionKey(groupId, listOf("u3", "u1", "u2"))
        val key3 = phone3.deriveChatSessionKey(groupId, listOf("u2", "u3", "u1", "u2"))

        val payload = phone1.encryptText("Group check-in from phone 1", key1)

        assertEquals(
            "Group check-in from phone 1",
            phone2.decryptText(payload.ciphertextBase64, payload.ivBase64, key2),
        )
        assertEquals(
            "Group check-in from phone 1",
            phone3.decryptText(payload.ciphertextBase64, payload.ivBase64, key3),
        )
    }

    @Test
    fun `identical plaintexts use fresh random IVs and different ciphertexts`() {
        val manager = newManager()
        val key = manager.deriveChatSessionKey("dm_a_b", listOf("a", "b"))

        val first = manager.encryptText("Hello Elzi", key)
        val second = manager.encryptText("Hello Elzi", key)

        assertNotEquals(first.ivBase64, second.ivBase64)
        assertNotEquals(first.ciphertextBase64, second.ciphertextBase64)
        assertEquals("Hello Elzi", manager.decryptText(first.ciphertextBase64, first.ivBase64, key))
        assertEquals("Hello Elzi", manager.decryptText(second.ciphertextBase64, second.ivBase64, key))
    }

    @Test
    fun `different chatId or participants cannot decrypt another chats ciphertext`() {
        val manager = newManager()
        val realKey = manager.deriveChatSessionKey("dm_alice_bob", listOf("alice", "bob"))
        val wrongChatKey = manager.deriveChatSessionKey("dm_alice_charlie", listOf("alice", "bob"))
        val wrongMemberKey = manager.deriveChatSessionKey("dm_alice_bob", listOf("alice", "eve"))

        val encrypted = manager.encryptText("Private note", realKey)

        assertNull(manager.decryptText(encrypted.ciphertextBase64, encrypted.ivBase64, wrongChatKey))
        assertNull(manager.decryptText(encrypted.ciphertextBase64, encrypted.ivBase64, wrongMemberKey))
    }

    @Test
    fun `sha1 error detection flags keystore and developer errors without false positives`() {
        assertTrue(isSha1ConfigError("DEVELOPER_ERROR (10): SHA-1 mismatch"))
        assertTrue(isSha1ConfigError("Register your keystore SHA-1 in Firebase Console"))
        assertTrue(isSha1ConfigError("16: Account reauth failed."))
        assertFalse(isSha1ConfigError("Network timeout while signing in"))
        assertFalse(isSha1ConfigError(null))
    }

    @Test
    fun `encrypted poll round trips across two phones and aggregates votes cleanly`() {
        val phoneA = newManager()
        val phoneB = newManager()
        val keyA = phoneA.deriveChatSessionKey("grp_party", listOf("u1", "u2", "u3"))
        val keyB = phoneB.deriveChatSessionKey("grp_party", listOf("u3", "u1", "u2"))

        val encoded = ElziMessageFormatter.encodePoll("Movie night?", listOf("Action", "Rom-Com", "Sci-Fi"))
        val encrypted = phoneA.encryptText(encoded, keyA)
        val decrypted = phoneB.decryptText(encrypted.ciphertextBase64, encrypted.ivBase64, keyB)

        val poll = ElziMessageFormatter.parsePoll(decrypted!!)!!
        assertEquals("Movie night?", poll.question)
        assertEquals(listOf("Action", "Rom-Com", "Sci-Fi"), poll.options)
        assertTrue(ElziMessageFormatter.formatChatListPreview(decrypted).contains("Poll: Movie night?"))

        val reactions = mapOf(
            "u1" to ElziMessageFormatter.pollVoteToken(0),
            "u2" to ElziMessageFormatter.pollVoteToken(2),
            "u3" to ElziMessageFormatter.pollVoteToken(0),
        )
        val votes = ElziMessageFormatter.extractPollVotes(reactions, poll.options.size)
        assertEquals(setOf("u1", "u3"), votes[0])
        assertEquals(emptySet<String>(), votes[1])
        assertEquals(setOf("u2"), votes[2])
        assertTrue(ElziMessageFormatter.isPollVoteValue(ElziMessageFormatter.pollVoteToken(1)))
        assertFalse(ElziMessageFormatter.isPollVoteValue("❤️"))
    }

    @Test
    fun `secret whisper hides preview text and parses both encoded and double-pipe spoilers`() {
        val encoded = ElziMessageFormatter.encodeWhisper("Meet at 8pm!")
        assertEquals("Meet at 8pm!", ElziMessageFormatter.parseWhisper(encoded))
        assertEquals("Surprise gift", ElziMessageFormatter.parseWhisper("||Surprise gift||"))
        assertNull(ElziMessageFormatter.parseWhisper("Regular message"))

        val preview = ElziMessageFormatter.formatChatListPreview(encoded)
        assertFalse(preview.contains("8pm"))
        assertTrue(preview.contains("whisper", ignoreCase = true))
    }

    @Test
    fun `rich markdown formatter renders styles, links, and per-chat mood themes persist`() {
        val formatted = ElziMessageFormatter.formatRichMessageText(
            rawText = "Hello *Elzi* _world_ ~old~ `code` https://elzi.app",
            linkColor = Color.Blue,
            codeBackground = Color.LightGray,
            searchQuery = "Elzi",
        )
        assertTrue(formatted.text.contains("Hello Elzi world old  code  https://elzi.app"))
        assertTrue(formatted.spanStyles.isNotEmpty())

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ChatThemeStore(context)
        assertEquals(ChatMoodTheme.ROSE_SILK, store.getTheme("chat_123"))
        store.setTheme("chat_123", ChatMoodTheme.MIDNIGHT_VELVET)
        assertEquals(ChatMoodTheme.MIDNIGHT_VELVET, store.getTheme("chat_123"))
        assertEquals("Today", ElziMessageFormatter.formatDateHeader(System.currentTimeMillis()))
    }

    @Test
    fun `encrypted shared checklist round trips across phones and tracks checked items cleanly`() {
        val phoneA = newManager()
        val phoneB = newManager()
        val keyA = phoneA.deriveChatSessionKey("dm_plan", listOf("alice", "bob"))
        val keyB = phoneB.deriveChatSessionKey("dm_plan", listOf("bob", "alice"))

        val encoded = ElziMessageFormatter.encodeChecklist("Trip Packing", listOf("Passport", "Chargers", "Snacks"))
        val encrypted = phoneA.encryptText(encoded, keyA)
        val decrypted = phoneB.decryptText(encrypted.ciphertextBase64, encrypted.ivBase64, keyB)!!

        val checklist = ElziMessageFormatter.parseChecklist(decrypted)!!
        assertEquals("Trip Packing", checklist.title)
        assertEquals(listOf("Passport", "Chargers", "Snacks"), checklist.items)
        assertTrue(ElziMessageFormatter.formatChatListPreview(decrypted).contains("Checklist: Trip Packing"))

        val reactions = mapOf(
            ElziMessageFormatter.checklistReactionKey(0) to "checked",
            ElziMessageFormatter.checklistReactionKey(2) to "checked",
            "alice" to "❤️",
        )
        assertEquals(setOf(0, 2), ElziMessageFormatter.extractCheckedIndices(reactions, checklist.items.size))
        assertTrue(ElziMessageFormatter.isInternalReactionEntry("chk_0", "checked"))
        assertTrue(ElziMessageFormatter.isInternalReactionEntry("alice", "poll:1"))
        assertFalse(ElziMessageFormatter.isInternalReactionEntry("alice", "❤️"))
    }

    @Test
    fun `url extractor and contextual smart quick replies handle links, questions, and media`() {
        val urls = ElziMessageFormatter.extractUrls("Check https://elzi.app and http://manisoft.dev/docs now!")
        assertEquals(listOf("https://elzi.app", "http://manisoft.dev/docs"), urls)

        val questionReplies = ElziMessageFormatter.suggestQuickReplies("Are you free tonight?", "text")
        assertTrue(questionReplies.isNotEmpty())
        assertTrue(questionReplies.any { it.contains("Yes", ignoreCase = true) })

        val photoReplies = ElziMessageFormatter.suggestQuickReplies("", "image")
        assertTrue(photoReplies.size >= 2)
    }

    @Test
    fun `appearance, drafts, and pin chat lock stores persist and enforce security`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Appearance Mode
        AppAppearanceStore.init(context)
        AppAppearanceStore.setMode(context, AppAppearanceMode.DARK)
        assertEquals(AppAppearanceMode.DARK, AppAppearanceStore.mode.value)
        AppAppearanceStore.init(context)
        assertEquals(AppAppearanceMode.DARK, AppAppearanceStore.mode.value)

        // Auto-saved Drafts
        ChatDraftStore.init(context)
        ChatDraftStore.saveDraft(context, "chat_abc", "See you at 7")
        assertEquals("See you at 7", ChatDraftStore.getDraft(context, "chat_abc"))
        ChatDraftStore.saveDraft(context, "chat_abc", "   ")
        assertEquals("", ChatDraftStore.getDraft(context, "chat_abc"))

        // PIN Chat Lock
        ChatLockStore.clearPinAndUnlockAll(context)
        assertFalse(ChatLockStore.setPin(context, "12")) // too short
        assertFalse(ChatLockStore.setPin(context, "abcd")) // non-digits
        assertTrue(ChatLockStore.setPin(context, "2580"))
        assertTrue(ChatLockStore.hasPin.value)
        assertTrue(ChatLockStore.verifyPin(context, "2580"))
        assertFalse(ChatLockStore.verifyPin(context, "9999"))

        ChatLockStore.setChatLocked(context, "dm_secret", true)
        assertTrue(ChatLockStore.isChatLocked("dm_secret"))
        ChatLockStore.clearPinAndUnlockAll(context)
        assertFalse(ChatLockStore.hasPin.value)
        assertFalse(ChatLockStore.isChatLocked("dm_secret"))
    }

    @Test
    fun `encrypted event with RSVPs and expressive stickers round trip cleanly across phones`() {
        val phoneA = newManager()
        val phoneB = newManager()
        val keyA = phoneA.deriveChatSessionKey("grp_brunch", listOf("u1", "u2"))
        val keyB = phoneB.deriveChatSessionKey("grp_brunch", listOf("u2", "u1"))

        val encodedEvent = ElziMessageFormatter.encodeEvent(
            title = "Sunday Brunch",
            dateTime = "Sunday, 11:00 AM",
            location = "Blossom Cafe",
            note = "Bring sunglasses!",
        )
        val encryptedEvent = phoneA.encryptText(encodedEvent, keyA)
        val decryptedEvent = phoneB.decryptText(encryptedEvent.ciphertextBase64, encryptedEvent.ivBase64, keyB)!!
        val event = ElziMessageFormatter.parseEvent(decryptedEvent)!!

        assertEquals("Sunday Brunch", event.title)
        assertEquals("Sunday, 11:00 AM", event.dateTime)
        assertEquals("Blossom Cafe", event.location)
        assertEquals("Bring sunglasses!", event.note)
        assertTrue(ElziMessageFormatter.formatChatListPreview(decryptedEvent).contains("Event: Sunday Brunch"))

        val rsvpReactions = mapOf(
            "u1" to ElziMessageFormatter.rsvpReactionToken("yes"),
            "u2" to ElziMessageFormatter.rsvpReactionToken("maybe"),
            "u3" to ElziMessageFormatter.rsvpReactionToken("no"),
        )
        val rsvps = ElziMessageFormatter.extractEventRsvps(rsvpReactions)
        assertEquals(setOf("u1"), rsvps.goingUids)
        assertEquals(setOf("u2"), rsvps.maybeUids)
        assertEquals(setOf("u3"), rsvps.cantGoUids)
        assertTrue(ElziMessageFormatter.isInternalReactionEntry("u1", ElziMessageFormatter.rsvpReactionToken("yes")))

        // Expressive Sticker round-trip
        val sticker = ElziStickerCatalog.first()
        val encodedSticker = ElziMessageFormatter.encodeSticker(sticker)
        val parsedSticker = ElziMessageFormatter.parseSticker(encodedSticker)!!
        assertEquals(sticker.id, parsedSticker.id)
        assertEquals(sticker.label, parsedSticker.label)
        assertTrue(ElziMessageFormatter.formatChatListPreview(encodedSticker).contains("Sticker:"))
    }

    @Test
    fun `font scale, pinned message, and scheduled message stores persist and trigger on time`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Chat Font Scale
        ChatFontScaleStore.init(context)
        ChatFontScaleStore.setFontSize(context, ChatFontSize.LARGE)
        assertEquals(ChatFontSize.LARGE, ChatFontScaleStore.fontSize.value)
        ChatFontScaleStore.init(context)
        assertEquals(ChatFontSize.LARGE, ChatFontScaleStore.fontSize.value)

        // Pinned Message Store
        PinnedMessageStore.init(context)
        PinnedMessageStore.pinMessage(context, "dm_1", "msg_42", "Alice", "Wi-Fi password is rose")
        assertEquals("msg_42", PinnedMessageStore.pins.value["dm_1"]?.messageId)
        PinnedMessageStore.init(context)
        assertEquals("Alice", PinnedMessageStore.pins.value["dm_1"]?.senderName)
        PinnedMessageStore.unpinMessage(context, "dm_1")
        assertNull(PinnedMessageStore.pins.value["dm_1"])

        // Scheduled Message Store
        ScheduledMessageStore.init(context)
        val now = 1_000_000L
        val dueItem = ScheduledMessageStore.schedule(context, "dm_1", "Happy birthday!", now - 1000L)
        val futureItem = ScheduledMessageStore.schedule(context, "dm_1", "See you tomorrow!", now + 60_000L)

        assertEquals(2, ScheduledMessageStore.forChat("dm_1").size)
        val due = ScheduledMessageStore.dueMessages(nowMs = now)
        assertEquals(listOf(dueItem.id), due.map { it.id })

        ScheduledMessageStore.remove(context, dueItem.id)
        ScheduledMessageStore.remove(context, futureItem.id)
        assertTrue(ScheduledMessageStore.forChat("dm_1").isEmpty())
    }
}
