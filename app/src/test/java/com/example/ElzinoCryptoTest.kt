package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.graphics.Color
import com.example.auth.isSha1ConfigError
import com.example.crypto.ElziCryptoManager
import com.example.data.AdminAuditEvent
import com.example.data.AppAppearanceMode
import com.example.data.AppAppearanceStore
import com.example.data.BurnMessageStore
import com.example.data.ChatDraftStore
import com.example.data.ChatFolder
import com.example.data.ChatFolderStore
import com.example.data.ChatFontScaleStore
import com.example.data.ChatFontSize
import com.example.data.ChatLockStore
import com.example.data.ChatMoodTheme
import com.example.data.ChatNicknameStore
import com.example.data.ChatReadCursorStore
import com.example.data.ChatThemeStore
import com.example.data.DecryptedMessage
import com.example.data.ElziMessageFormatter
import com.example.data.ElziStickerCatalog
import com.example.data.GhostPrivacyStore
import com.example.data.GlobalSearchMatch
import com.example.data.MessageReminderStore
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.PinnedMessageStore
import com.example.data.PlatformConfig
import com.example.data.QuickReplySnippetStore
import com.example.data.ScheduledMessageStore
import com.example.data.ViewOnceStore
import com.example.data.sanitizeLegacyBrandText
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

    @Test
    fun `live encrypted tic tac toe tracks turns, wins, draws, and internal reaction keys`() {
        val phoneA = newManager()
        val phoneB = newManager()
        val keyA = phoneA.deriveChatSessionKey("dm_game", listOf("alice", "bob"))
        val keyB = phoneB.deriveChatSessionKey("dm_game", listOf("bob", "alice"))

        val encoded = ElziMessageFormatter.encodeTicTacToe("alice", "Alice")
        val encrypted = phoneA.encryptText(encoded, keyA)
        val decrypted = phoneB.decryptText(encrypted.ciphertextBase64, encrypted.ivBase64, keyB)!!
        val game = ElziMessageFormatter.parseTicTacToe(decrypted)!!
        assertEquals("alice", game.creatorUid)
        assertEquals("Alice", game.creatorName)
        assertTrue(ElziMessageFormatter.formatChatListPreview(decrypted).contains("Tic-Tac-Toe"))

        // Initial turn is X
        val startState = ElziMessageFormatter.evaluateTicTacToe(emptyMap())
        assertEquals("X", startState.nextSymbol)
        assertNull(startState.winnerSymbol)
        assertFalse(startState.isDraw)

        // X wins top row (0, 1, 2)
        val winReactions = mapOf(
            ElziMessageFormatter.ticTacToeCellKey(0) to "X:alice",
            ElziMessageFormatter.ticTacToeCellKey(3) to "O:bob",
            ElziMessageFormatter.ticTacToeCellKey(1) to "X:alice",
            ElziMessageFormatter.ticTacToeCellKey(4) to "O:bob",
            ElziMessageFormatter.ticTacToeCellKey(2) to "X:alice",
        )
        val winState = ElziMessageFormatter.evaluateTicTacToe(winReactions)
        assertEquals("X", winState.winnerSymbol)
        assertEquals(setOf(0, 1, 2), winState.winningCells)
        assertFalse(winState.isDraw)
        assertTrue(ElziMessageFormatter.isInternalReactionEntry(ElziMessageFormatter.ticTacToeCellKey(0), "X:alice"))

        // Draw board
        val drawReactions = mapOf(
            "ttt_0" to "X:a", "ttt_1" to "O:b", "ttt_2" to "X:a",
            "ttt_3" to "X:a", "ttt_4" to "O:b", "ttt_5" to "O:b",
            "ttt_6" to "O:b", "ttt_7" to "X:a", "ttt_8" to "X:a",
        )
        val drawState = ElziMessageFormatter.evaluateTicTacToe(drawReactions)
        assertNull(drawState.winnerSymbol)
        assertTrue(drawState.isDraw)
    }

    @Test
    fun `encrypted bill split, chat transcript export, and chat folder archive store work end to end`() {
        val encoded = ElziMessageFormatter.encodeBillSplit("Friday Pizza", "$", 90.0, 3)
        val split = ElziMessageFormatter.parseBillSplit(encoded)!!
        assertEquals("Friday Pizza", split.title)
        assertEquals("$", split.currency)
        assertEquals(90.0, split.totalAmount, 0.001)
        assertEquals(3, split.splitCount)
        assertEquals(30.0, split.perPerson, 0.001)
        assertTrue(ElziMessageFormatter.formatChatListPreview(encoded).contains("Friday Pizza"))

        val paidToken = ElziMessageFormatter.billPaidToken()
        assertTrue(ElziMessageFormatter.isInternalReactionEntry("u1", paidToken))
        val paidUids = ElziMessageFormatter.extractPaidUids(mapOf("u1" to paidToken, "u2" to "❤️", "u3" to paidToken))
        assertEquals(setOf("u1", "u3"), paidUids)

        // Export chat transcript excludes deleted messages and formats text + polls cleanly
        val msg1 = DecryptedMessage(
            id = "m1", chatId = "dm_1", senderUid = "u1", senderName = "Alice",
            messageType = "text", plaintext = "Hello *Elzi*!", decryptedMediaBytes = null,
            mediaWidth = 0, mediaHeight = 0, mediaMimeType = "", mediaFileName = "",
            mediaDurationSec = 0, replyToSender = null, replyToSnippet = null,
            reactions = emptyMap(), edited = false, forwarded = false, readBy = emptyList(),
            deleted = false, pendingSync = false, encryptedVerified = true, createdAtMs = 1_700_000_000_000L,
        )
        val msgDeleted = msg1.copy(id = "m2", plaintext = "Should not export", deleted = true)
        val msgPoll = msg1.copy(
            id = "m3",
            senderName = "Bob",
            plaintext = ElziMessageFormatter.encodePoll("Dinner?", listOf("Tacos", "Sushi")),
        )
        val transcript = ElziMessageFormatter.formatExportTranscript("Alice & Bob", listOf(msg1, msgDeleted, msgPoll))
        assertTrue(transcript.contains("Alice & Bob"))
        assertTrue(transcript.contains("Alice: Hello Elzi!"))
        assertTrue(transcript.contains("Poll: Dinner?"))
        assertFalse(transcript.contains("Should not export"))

        // Custom Chat Folders + Archive persistence
        val context = ApplicationProvider.getApplicationContext<Context>()
        ChatFolderStore.init(context)
        ChatFolderStore.assignFolder(context, "dm_vip", ChatFolder.VIP)
        ChatFolderStore.setArchived(context, "dm_old", true)
        assertEquals(ChatFolder.VIP, ChatFolderStore.folders.value["dm_vip"])
        assertTrue("dm_old" in ChatFolderStore.archivedIds.value)

        ChatFolderStore.init(context)
        assertEquals(ChatFolder.VIP, ChatFolderStore.folders.value["dm_vip"])
        assertTrue("dm_old" in ChatFolderStore.archivedIds.value)

        ChatFolderStore.assignFolder(context, "dm_vip", null)
        ChatFolderStore.setArchived(context, "dm_old", false)
        assertNull(ChatFolderStore.folders.value["dm_vip"])
        assertFalse("dm_old" in ChatFolderStore.archivedIds.value)
    }

    @Test
    fun `encrypted countdown, trivia quiz, view-once, nicknames, unread cursors, and brand sanitizer work cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Encrypted Countdown + Hype
        val futureEpoch = System.currentTimeMillis() + 3_600_000L
        val encodedCountdown = ElziMessageFormatter.encodeCountdown("Elzi Launch Party", futureEpoch)
        val countdown = ElziMessageFormatter.parseCountdown(encodedCountdown)!!
        assertEquals("Elzi Launch Party", countdown.title)
        assertEquals(futureEpoch, countdown.targetEpochMs)
        assertTrue(ElziMessageFormatter.formatChatListPreview(encodedCountdown).contains("Countdown: Elzi Launch Party"))
        val hypeToken = ElziMessageFormatter.hypeToken()
        assertTrue(ElziMessageFormatter.isInternalReactionEntry("u1", hypeToken))
        assertEquals(setOf("u1"), ElziMessageFormatter.extractHypeUids(mapOf("u1" to hypeToken, "u2" to "❤️")))

        // Encrypted Trivia Quiz
        val encodedQuiz = ElziMessageFormatter.encodeQuiz("Fastest messenger?", listOf("Elzi", "Other"), 0)
        val quiz = ElziMessageFormatter.parseQuiz(encodedQuiz)!!
        assertEquals("Fastest messenger?", quiz.question)
        assertEquals(0, quiz.correctIndex)
        assertTrue(ElziMessageFormatter.formatChatListPreview(encodedQuiz).contains("Quiz: Fastest messenger?"))
        val quizToken = ElziMessageFormatter.quizAnswerToken(0)
        assertTrue(ElziMessageFormatter.isInternalReactionEntry("u1", quizToken))
        assertEquals(mapOf("u1" to 0), ElziMessageFormatter.extractQuizAnswers(mapOf("u1" to quizToken), 2))

        // View-Once Photo + Local Store
        val voCaption = ElziMessageFormatter.encodeViewOnceCaption("Secret note")
        assertTrue(ElziMessageFormatter.isViewOnceCaption(voCaption))
        assertEquals("Secret note", ElziMessageFormatter.parseViewOnceCaption(voCaption))
        ViewOnceStore.init(context)
        assertFalse(ViewOnceStore.isOpened("msg_vo_1"))
        ViewOnceStore.markOpened(context, "msg_vo_1")
        assertTrue(ViewOnceStore.isOpened("msg_vo_1"))

        // Private Contact Nicknames & Memo Notes
        ChatNicknameStore.init(context)
        ChatNicknameStore.save(context, "dm_bestie", "Bestie", "Prefers voice notes")
        assertEquals("Bestie", ChatNicknameStore.resolveTitle("dm_bestie", "Original Name"))
        assertEquals("Prefers voice notes", ChatNicknameStore.entries.value["dm_bestie"]?.note)
        ChatNicknameStore.save(context, "dm_bestie", "", "")
        assertEquals("Original Name", ChatNicknameStore.resolveTitle("dm_bestie", "Original Name"))

        // Unread Indicator Cursor Store
        ChatReadCursorStore.init(context)
        assertTrue(
            ChatReadCursorStore.hasUnread(
                chatId = "dm_unread_1",
                lastSenderUid = "peer_uid",
                lastMessageAtMs = 5000L,
                currentUserId = "me_uid",
            )
        )
        assertFalse(
            ChatReadCursorStore.hasUnread(
                chatId = "dm_unread_1",
                lastSenderUid = "me_uid",
                lastMessageAtMs = 5000L,
                currentUserId = "me_uid",
            )
        )
        ChatReadCursorStore.markRead(context, "dm_unread_1", 6000L)
        assertFalse(
            ChatReadCursorStore.hasUnread(
                chatId = "dm_unread_1",
                lastSenderUid = "peer_uid",
                lastMessageAtMs = 5000L,
                currentUserId = "me_uid",
            )
        )

        // Official Sender Constant & Legacy Brand Sanitization
        assertEquals("ELZI| • |MANI\$OFT", OFFICIAL_ADMIN_SENDER)
        assertEquals("Hey there! I am using Elzi.", sanitizeLegacyBrandText("Hey there! I am using Elzino."))
        assertEquals("Welcome to Elzi!", sanitizeLegacyBrandText("Welcome to Elo Zino!"))
    }

    @Test
    fun `burn-after-reading codec, persistent timer store, preview masking, and platform config defaults work cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Burn-After-Reading encode/parse & clamping
        val encodedBurn = ElziMessageFormatter.encodeBurnMessage(30, "Top secret Wi-Fi pass: pink-elzi-99")
        val parsedBurn = ElziMessageFormatter.parseBurnMessage(encodedBurn)!!
        assertEquals(30, parsedBurn.durationSec)
        assertEquals("Top secret Wi-Fi pass: pink-elzi-99", parsedBurn.secretText)

        // Masking in chat list preview & transcript export
        val preview = ElziMessageFormatter.formatChatListPreview(encodedBurn)
        assertTrue(preview.contains("Self-destructing message (30s)"))
        assertFalse(preview.contains("pink-elzi-99"))

        val burnMsg = DecryptedMessage(
            id = "burn_1", chatId = "dm_1", senderUid = "u1", senderName = "Alice",
            messageType = "text", plaintext = encodedBurn, decryptedMediaBytes = null,
            mediaWidth = 0, mediaHeight = 0, mediaMimeType = "", mediaFileName = "",
            mediaDurationSec = 0, replyToSender = null, replyToSnippet = null,
            reactions = emptyMap(), edited = false, forwarded = false, readBy = emptyList(),
            deleted = false, pendingSync = false, encryptedVerified = true, createdAtMs = 1_700_000_000_000L,
        )
        val transcript = ElziMessageFormatter.formatExportTranscript("Secret Chat", listOf(burnMsg))
        assertFalse(transcript.contains("pink-elzi-99"))

        // Persistent BurnMessageStore lifecycle
        BurnMessageStore.init(context)
        assertNull(BurnMessageStore.getExpireAt("burn_msg_42"))
        val expireAt = BurnMessageStore.startTimer(context, "burn_msg_42", 15)
        assertTrue(expireAt > System.currentTimeMillis())
        // Subsequent startTimer returns same expiry without extending
        assertEquals(expireAt, BurnMessageStore.startTimer(context, "burn_msg_42", 60))
        // Persists across re-init
        BurnMessageStore.init(context)
        assertEquals(expireAt, BurnMessageStore.getExpireAt("burn_msg_42"))
        // Manual instant burn sets expiry in the past and persists across restarts
        BurnMessageStore.expireNow(context, "burn_msg_42")
        val burnedTs = BurnMessageStore.getExpireAt("burn_msg_42")!!
        assertTrue(burnedTs > 0L && burnedTs <= System.currentTimeMillis())
        BurnMessageStore.init(context)
        assertEquals(burnedTs, BurnMessageStore.getExpireAt("burn_msg_42"))

        // PlatformConfig defaults
        val defaults = PlatformConfig()
        assertTrue(defaults.allowBurnMessages)
        assertTrue(defaults.allowStories)
        assertTrue(defaults.allowCalls)
        assertTrue(defaults.allowBroadcasts)
        assertFalse(defaults.maintenanceMode)
        assertEquals("", defaults.bannerText)
    }

    @Test
    fun `message reminders store lifecycle, global search match, and admin audit event work cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()

        MessageReminderStore.init(context)
        val created = MessageReminderStore.schedule(
            context = context,
            chatId = "dm_alice_bob",
            chatTitle = "Alice",
            messageId = "msg_rem_1",
            senderName = "Alice",
            snippet = "Don't forget the gate code",
            note = "Reply before 5pm",
            triggerAtMs = now - 5_000L, // already due
        )
        assertEquals(1, MessageReminderStore.dueCount(now))
        assertEquals("Reply before 5pm", MessageReminderStore.reminders.value.first().note)

        // Persists across app restart
        MessageReminderStore.init(context)
        assertTrue(MessageReminderStore.reminders.value.any { it.id == created.id })

        // Snooze pushes reminder into the future
        MessageReminderStore.snooze(context, created.id, 30L * 60_000L)
        assertEquals(0, MessageReminderStore.dueCount(now))

        // Complete removes reminder cleanly
        MessageReminderStore.complete(context, created.id)
        assertFalse(MessageReminderStore.reminders.value.any { it.id == created.id })

        // GlobalSearchMatch & AdminAuditEvent models
        val match = GlobalSearchMatch(
            chatId = "dm_1",
            chatTitle = "Alice",
            messageId = "msg_1",
            senderName = "Alice",
            snippet = "Gate code is 4412",
            createdAtMs = now,
            avatarColorIndex = 1,
            isGroup = false,
            isVault = false,
        )
        assertEquals("msg_1", match.messageId)

        val audit = AdminAuditEvent(
            id = "evt_1",
            action = "UPDATE_PLATFORM_CONFIG",
            category = "controls",
            severity = "info",
            actorUid = "owner_1",
            actorName = OFFICIAL_ADMIN_SENDER,
            targetLabel = "Global Config",
            summary = "Updated banner",
        )
        assertEquals(OFFICIAL_ADMIN_SENDER, audit.actorName)
        assertEquals("controls", audit.category)
    }

    @Test
    fun `quick reply slash snippets store persists custom triggers and platformConfig tracks suspended users`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        QuickReplySnippetStore.init(context)
        assertTrue(QuickReplySnippetStore.matching("/om").any { it.trigger == "omw" })
        assertTrue(QuickReplySnippetStore.matching("hello").isEmpty())
        assertEquals("my_addr1", QuickReplySnippetStore.normalizeTrigger(" /My_Addr1!! "))

        assertTrue(QuickReplySnippetStore.upsert(context, "/office", "123 Sapphire Way, Suite 4B"))
        assertTrue(QuickReplySnippetStore.matching("/off").any { it.trigger == "office" })

        // Persists across restart
        QuickReplySnippetStore.init(context)
        assertEquals("123 Sapphire Way, Suite 4B", QuickReplySnippetStore.snippets.value.first { it.trigger == "office" }.text)

        // Delete removes cleanly
        QuickReplySnippetStore.delete(context, "office")
        assertFalse(QuickReplySnippetStore.snippets.value.any { it.trigger == "office" })

        // PlatformConfig suspendedUids defaults empty and supports freeze list
        val defaultCfg = PlatformConfig()
        assertTrue(defaultCfg.suspendedUids.isEmpty())
        val frozenCfg = defaultCfg.copy(suspendedUids = listOf("uid_bad_1", "uid_bad_2"))
        assertEquals(2, frozenCfg.suspendedUids.size)
        assertTrue("uid_bad_1" in frozenCfg.suspendedUids)
    }

    @Test
    fun `zero knowledge chat insights computes balance, media, top emojis, and ignores deleted messages`() {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 20)
            set(java.util.Calendar.MINUTE, 15)
        }
        val ts = cal.timeInMillis

        fun makeMsg(
            id: String,
            sender: String,
            type: String = "text",
            text: String = "hello world",
            reactions: Map<String, String> = emptyMap(),
            deleted: Boolean = false,
        ) = DecryptedMessage(
            id = id,
            chatId = "dm_1",
            senderUid = sender,
            senderName = if (sender == "me") "Me" else "Alex",
            messageType = type,
            plaintext = text,
            decryptedMediaBytes = null,
            mediaWidth = 0,
            mediaHeight = 0,
            mediaMimeType = "",
            mediaFileName = "",
            mediaDurationSec = 0,
            replyToSender = null,
            replyToSnippet = null,
            reactions = reactions,
            edited = false,
            forwarded = false,
            readBy = listOf(sender),
            deleted = deleted,
            pendingSync = false,
            encryptedVerified = true,
            createdAtMs = ts,
        )

        val msgs = listOf(
            makeMsg("m1", "me", text = "Hey how are you", reactions = mapOf("u2" to "❤️", "u3" to "❤️")),
            makeMsg("m2", "alex", text = "Doing great thanks", reactions = mapOf("me" to "🔥", "chk_0" to "checked")),
            makeMsg("m3", "me", type = "image", text = ""),
            makeMsg("m4", "alex", type = "audio", text = ""),
            makeMsg("m5", "me", type = "file", text = ""),
            makeMsg("m6", "me", text = ElziMessageFormatter.encodeBurnMessage(15, "top secret")),
            makeMsg("m7", "alex", text = "recalled text", deleted = true),
        )

        val insights = ElziMessageFormatter.computeChatInsights(msgs, "me")
        assertEquals(6, insights.totalMessages)
        assertEquals(4, insights.sentByMe)
        assertEquals(2, insights.receivedFromPeer)
        assertEquals(1, insights.photoCount)
        assertEquals(1, insights.voiceCount)
        assertEquals(1, insights.fileCount)
        assertEquals(1, insights.interactiveCount)
        assertEquals(7, insights.totalWords) // "Hey how are you" (4) + "Doing great thanks" (3); burn/media excluded
        assertEquals("8 PM", insights.peakHourLabel)
        assertEquals("❤️" to 2, insights.topEmojis.first())
        assertFalse(insights.topEmojis.any { it.first == "checked" })
    }

    @Test
    fun `ghost privacy store toggles hide-typing, ghost-read, and appear-offline with persistence`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        GhostPrivacyStore.init(context)
        GhostPrivacyStore.setHideTyping(context, false)
        GhostPrivacyStore.setGhostRead(context, false)
        GhostPrivacyStore.setAppearOffline(context, false)
        assertFalse(GhostPrivacyStore.settings.value.isAnyActive)

        GhostPrivacyStore.setHideTyping(context, true)
        GhostPrivacyStore.setGhostRead(context, true)
        assertTrue(GhostPrivacyStore.settings.value.hideTypingIndicator)
        assertTrue(GhostPrivacyStore.settings.value.ghostReadMode)
        assertFalse(GhostPrivacyStore.settings.value.appearOffline)
        assertTrue(GhostPrivacyStore.settings.value.isAnyActive)

        // Persists across app restart
        GhostPrivacyStore.init(context)
        assertTrue(GhostPrivacyStore.settings.value.hideTypingIndicator)
        assertTrue(GhostPrivacyStore.settings.value.ghostReadMode)
        assertFalse(GhostPrivacyStore.settings.value.appearOffline)

        // Appear offline toggle persists and disabling all clears isAnyActive
        GhostPrivacyStore.setAppearOffline(context, true)
        GhostPrivacyStore.init(context)
        assertTrue(GhostPrivacyStore.settings.value.appearOffline)

        GhostPrivacyStore.setHideTyping(context, false)
        GhostPrivacyStore.setGhostRead(context, false)
        GhostPrivacyStore.setAppearOffline(context, false)
        assertFalse(GhostPrivacyStore.settings.value.isAnyActive)
    }

    @Test
    fun `encrypted sub-thread replyToId grouping and platform slow-mode config work cleanly`() {
        val now = System.currentTimeMillis()
        fun msg(id: String, sender: String, text: String, replyToId: String? = null, deleted: Boolean = false) =
            DecryptedMessage(
                id = id,
                chatId = "grp_1",
                senderUid = sender,
                senderName = sender,
                messageType = "text",
                plaintext = text,
                decryptedMediaBytes = null,
                mediaWidth = 0,
                mediaHeight = 0,
                mediaMimeType = "",
                mediaFileName = "",
                mediaDurationSec = 0,
                replyToSender = if (replyToId != null) "alice" else null,
                replyToSnippet = if (replyToId != null) "Root topic" else null,
                reactions = emptyMap(),
                edited = false,
                forwarded = false,
                readBy = listOf(sender),
                deleted = deleted,
                pendingSync = false,
                encryptedVerified = true,
                createdAtMs = now,
                replyToId = replyToId,
            )

        val feed = listOf(
            msg("m_root", "alice", "Root topic"),
            msg("m_r1", "bob", "First sub-reply", replyToId = "m_root"),
            msg("m_r2", "carol", "Second sub-reply", replyToId = "m_root"),
            msg("m_r3", "bob", "Recalled reply", replyToId = "m_root", deleted = true),
            msg("m_other", "dave", "Unrelated message"),
        )
        val grouped = feed
            .filter { !it.deleted && !it.replyToId.isNullOrBlank() }
            .groupBy { it.replyToId!! }

        assertEquals(2, grouped["m_root"]?.size)
        assertEquals(listOf("m_r1", "m_r2"), grouped["m_root"]?.map { it.id })
        assertNull(grouped["m_other"])

        val defaultCfg = PlatformConfig()
        assertEquals(0L, defaultCfg.slowModeSeconds)
        val slowCfg = defaultCfg.copy(slowModeSeconds = 15L)
        assertEquals(15L, slowCfg.slowModeSeconds)
    }

    @Test
    fun `group governance helpers resolve admins, locks, slow mode, and historical membership keys`() {
        val legacyGroup = com.example.data.ChatThread(
            id = "grp_legacy",
            chatType = "group",
            creatorUid = "alice",
            participantUids = listOf("alice", "bob", "carol"),
            adminUids = null,
            adminOnlyPosting = true,
            groupSlowModeSeconds = 15L,
            groupDescription = "Weekly release announcements",
        )
        assertTrue(legacyGroup.isUserGroupAdmin("alice"))
        assertFalse(legacyGroup.isUserGroupAdmin("bob"))
        assertTrue(legacyGroup.isAdminOnlyPosting)
        assertEquals(15L, legacyGroup.effectiveGroupSlowModeSeconds)

        val promotedGroup = legacyGroup.copy(adminUids = listOf("alice", "bob"))
        assertTrue(promotedGroup.isUserGroupAdmin("alice"))
        assertTrue(promotedGroup.isUserGroupAdmin("bob"))
        assertFalse(promotedGroup.isUserGroupAdmin("carol"))

        val crypto = newManager()
        val oldKey = crypto.deriveChatSessionKey("grp_legacy", listOf("alice", "bob", "carol"))
        val newKey = crypto.deriveChatSessionKey("grp_legacy", listOf("alice", "bob", "carol", "dave"))
        val encryptedBeforeJoin = crypto.encryptText("Welcome to Elzi!", oldKey)
        assertNull(crypto.decryptText(encryptedBeforeJoin.ciphertextBase64, encryptedBeforeJoin.ivBase64, newKey))
        assertEquals(
            "Welcome to Elzi!",
            crypto.decryptText(encryptedBeforeJoin.ciphertextBase64, encryptedBeforeJoin.ivBase64, oldKey),
        )
    }

    @Test
    fun `notification preferences persist, mask previews in stealth mode, and route deep links`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.data.NotificationPrefStore.init(context)
        assertTrue(com.example.data.NotificationPrefStore.prefs.value.messagesEnabled)

        com.example.data.NotificationPrefStore.setShowPreviews(context, false)
        assertEquals(
            "New encrypted message",
            com.example.data.NotificationPrefStore.resolveNotificationBody(
                rawPreview = "Meet at 9pm",
                showPreviews = false,
                stealthMode = false,
            ),
        )
        assertEquals(
            "New encrypted message",
            com.example.data.NotificationPrefStore.resolveNotificationBody(
                rawPreview = "Meet at 9pm",
                showPreviews = true,
                stealthMode = true,
            ),
        )
        assertEquals(
            "Meet at 9pm",
            com.example.data.NotificationPrefStore.resolveNotificationBody(
                rawPreview = "  Meet at 9pm\n",
                showPreviews = true,
                stealthMode = false,
            ),
        )

        val intent = android.content.Intent().apply {
            putExtra(com.example.data.ElziNotificationManager.EXTRA_OPEN_CHAT_ID, "dm_alice_bob")
            putExtra(com.example.data.ElziNotificationManager.EXTRA_OPEN_TAB, "chats")
        }
        com.example.data.NotificationDeepLinkBus.publishFromIntent(intent)
        val link = com.example.data.NotificationDeepLinkBus.pending.value
        org.junit.Assert.assertNotNull(link)
        assertEquals("dm_alice_bob", link?.chatId)
        assertEquals("chats", link?.tab)
        com.example.data.NotificationDeepLinkBus.consume(link!!.eventId)
        assertNull(com.example.data.NotificationDeepLinkBus.pending.value)
    }

    @Test
    fun `app personalization persists theme color, bubble style, enter-to-send, and compact list`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.data.AppPersonalizationStore.init(context)
        assertEquals(com.example.data.AppColorTheme.BLUSH_PINK, com.example.data.AppPersonalizationStore.prefs.value.colorTheme)

        com.example.data.AppPersonalizationStore.setColorTheme(context, com.example.data.AppColorTheme.OCEAN_SAPPHIRE)
        com.example.data.AppPersonalizationStore.setBubbleStyle(context, com.example.data.BubbleShapeStyle.CRISP)
        com.example.data.AppPersonalizationStore.setEnterKeySends(context, true)
        com.example.data.AppPersonalizationStore.setCompactChatList(context, true)

        // Re-initialize to confirm SharedPreferences persistence
        com.example.data.AppPersonalizationStore.init(context)
        val loaded = com.example.data.AppPersonalizationStore.prefs.value
        assertEquals(com.example.data.AppColorTheme.OCEAN_SAPPHIRE, loaded.colorTheme)
        assertEquals(com.example.data.BubbleShapeStyle.CRISP, loaded.bubbleStyle)
        assertTrue(loaded.enterKeySends)
        assertTrue(loaded.compactChatList)
    }

    @Test
    fun `platform lifecycle gate warns outdated builds, blocks retired builds, obeys kill switch, and exempts owner`() {
        val warnConfig = PlatformConfig(
            latestVersionCode = 3L,
            minRequiredVersionCode = 1L,
            updateUrl = "https://elzi.manisoft.app/update",
        )
        assertEquals(
            com.example.data.AppLifecycleGateState.OUTDATED_WARNING,
            warnConfig.evaluateLifecycleGate(installedVersionCode = 1, isOwnerAdmin = false),
        )
        assertEquals(
            com.example.data.AppLifecycleGateState.ACTIVE,
            warnConfig.evaluateLifecycleGate(installedVersionCode = 3, isOwnerAdmin = false),
        )
        assertEquals("https://elzi.manisoft.app/update", warnConfig.safeHttpsUpdateUrl)

        val blockedConfig = warnConfig.copy(
            minRequiredVersionCode = 2L,
            updateUrl = "javascript:alert(1)",
        )
        assertEquals(
            com.example.data.AppLifecycleGateState.VERSION_BLOCKED,
            blockedConfig.evaluateLifecycleGate(installedVersionCode = 1, isOwnerAdmin = false),
        )
        assertNull(blockedConfig.safeHttpsUpdateUrl)
        // Owner admin is never locked out by version gate
        assertEquals(
            com.example.data.AppLifecycleGateState.ACTIVE,
            blockedConfig.evaluateLifecycleGate(installedVersionCode = 1, isOwnerAdmin = true),
        )

        val killedConfig = PlatformConfig(appKillSwitch = true, killSwitchMessage = "Stopped by owner")
        assertEquals(
            com.example.data.AppLifecycleGateState.KILL_SWITCHED,
            killedConfig.evaluateLifecycleGate(installedVersionCode = 99, isOwnerAdmin = false),
        )
        // Owner admin stays unlocked even when kill switch is engaged
        assertEquals(
            com.example.data.AppLifecycleGateState.ACTIVE,
            killedConfig.evaluateLifecycleGate(installedVersionCode = 1, isOwnerAdmin = true),
        )
    }

    @Test
    fun `ima adpcm voice codec compresses 4x, reconstructs speech waveform across E2EE, and computes RMS`() {
        // Generate 2800-sample (350ms @ 8kHz) 440Hz sine wave mimicking speech energy
        val sampleCount = 2800
        val pcm = ShortArray(sampleCount) { i ->
            (kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * i / 8000.0) * 14000.0).toInt().toShort()
        }
        val rms = com.example.data.ImaAdpcmCodec.computeNormalizedRms(pcm)
        assertTrue("Speech RMS should be clearly active: $rms", rms > 0.35f)
        assertEquals(0f, com.example.data.ImaAdpcmCodec.computeNormalizedRms(ShortArray(sampleCount)), 0.0001f)

        val encoded = com.example.data.ImaAdpcmCodec.encode(pcm)
        // Raw PCM16 would be 5600 bytes; 4-bit IMA-ADPCM + 5-byte header should be ~1405 bytes (~4:1 compression)
        assertTrue("Expected ~4:1 compression, got ${encoded.size}", encoded.size in 1400..1410)

        // Encrypt & decrypt across two independent phones using call session key
        val phoneA = newManager()
        val phoneB = newManager()
        val callKeyA = phoneA.deriveChatSessionKey("call_live_1", listOf("alice", "bob"))
        val callKeyB = phoneB.deriveChatSessionKey("call_live_1", listOf("bob", "alice"))
        val encryptedPacket = phoneA.encryptBytes(encoded, callKeyA)
        val decryptedPacket = phoneB.decryptBytes(encryptedPacket.ciphertextBase64, encryptedPacket.ivBase64, callKeyB)!!

        val decoded = com.example.data.ImaAdpcmCodec.decode(decryptedPacket)
        assertEquals(sampleCount, decoded.size)
        val decodedRms = com.example.data.ImaAdpcmCodec.computeNormalizedRms(decoded)
        assertTrue("Reconstructed RMS should match closely (orig=$rms, dec=$decodedRms)", kotlin.math.abs(rms - decodedRms) < 0.15f)

        // PlatformConfig call governance defaults
        val defaults = PlatformConfig()
        assertTrue(defaults.allowCalls)
        assertTrue(defaults.allowVideoCalls)
        assertEquals(0L, defaults.maxCallMinutes)
    }

    @Test
    fun `offline outbox store persists queued messages across restarts and tracks failed retry lifecycle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.data.OfflineOutboxStore.clearAll(context)

        val m1 = com.example.data.QueuedOutboxMessage(
            id = "msg_outbox_1",
            ownerUid = "user_alpha",
            chatId = "dm_alpha_beta",
            plaintext = "Sent while in airplane mode",
            replyToId = "orig_99",
            replyToSender = "Beta",
            replyToSnippet = "Where are you?",
            forwarded = false,
            createdAtMs = 1_700_000_001_000L,
        )
        val m2 = com.example.data.QueuedOutboxMessage(
            id = "msg_outbox_2",
            ownerUid = "user_other",
            chatId = "dm_other_beta",
            plaintext = "Other user message",
            createdAtMs = 1_700_000_002_000L,
        )

        com.example.data.OfflineOutboxStore.enqueue(context, m1)
        com.example.data.OfflineOutboxStore.enqueue(context, m2)
        assertEquals(1, com.example.data.OfflineOutboxStore.forOwner("user_alpha").size)

        // Mark failed & verify persisted across cold restart (init)
        com.example.data.OfflineOutboxStore.markFailed(context, "msg_outbox_1", "Socket timeout")
        com.example.data.OfflineOutboxStore.init(context)
        val reloaded = com.example.data.OfflineOutboxStore.forOwner("user_alpha").single()
        assertTrue(reloaded.failed)
        assertEquals("Socket timeout", reloaded.errorMessage)
        assertEquals("orig_99", reloaded.replyToId)
        assertEquals("Sent while in airplane mode", reloaded.plaintext)

        // Retry resets failure state
        com.example.data.OfflineOutboxStore.markRetrying(context, "msg_outbox_1")
        assertFalse(com.example.data.OfflineOutboxStore.forOwner("user_alpha").single().failed)

        // Removal clears delivered message without touching other owners
        com.example.data.OfflineOutboxStore.remove(context, "msg_outbox_1")
        assertTrue(com.example.data.OfflineOutboxStore.forOwner("user_alpha").isEmpty())
        assertEquals(1, com.example.data.OfflineOutboxStore.forOwner("user_other").size)

        com.example.data.OfflineOutboxStore.clearAll(context)
    }

    @Test
    fun `adaptive call quality state and failed message equality work cleanly and identity keys survive cold start`() {
        val live = com.example.data.CallLiveState()
        assertEquals("HD", live.networkQuality)
        assertEquals(0, live.packetIntervalMs)
        assertFalse(live.adaptiveDataSaver)

        val degraded = live.copy(networkQuality = "WEAK", packetIntervalMs = 2100, adaptiveDataSaver = true)
        assertTrue(degraded.adaptiveDataSaver)
        assertEquals("WEAK", degraded.networkQuality)

        val base = DecryptedMessage(
            id = "m1",
            chatId = "c1",
            senderUid = "u1",
            senderName = "Alice",
            messageType = "text",
            plaintext = "Hi",
            decryptedMediaBytes = null,
            mediaWidth = 0,
            mediaHeight = 0,
            mediaMimeType = "",
            mediaFileName = "",
            mediaDurationSec = 0,
            replyToSender = null,
            replyToSnippet = null,
            reactions = emptyMap(),
            edited = false,
            forwarded = false,
            readBy = listOf("u1"),
            deleted = false,
            pendingSync = true,
            encryptedVerified = true,
            createdAtMs = 1000L,
            sendFailed = false,
            sendError = null,
        )
        val failedCopy = base.copy(pendingSync = false, sendFailed = true, sendError = "Offline")
        assertNotEquals(base, failedCopy)
        assertTrue(failedCopy.sendFailed)

        // Verify hardened ElziCryptoManager identity key generation & reload never throws
        val manager = newManager()
        val firstBundle = manager.getOrCreateIdentityKeys("uid_crash_regression_test")
        val secondBundle = manager.getOrCreateIdentityKeys("uid_crash_regression_test")
        assertEquals(firstBundle.publicKeyBase64, secondBundle.publicKeyBase64)
        assertEquals(firstBundle.fingerprint, secondBundle.fingerprint)
    }

    @Test
    fun `viewModel init block is strictly ordered after all StateFlow declarations to prevent startup NPE`() {
        // Static structural guard ensuring Kotlin constructor order never regresses to the sign-in crash
        val vmFile = java.io.File("src/main/java/com/example/viewmodel/ElzinoViewModel.kt")
        assertTrue("ElzinoViewModel.kt should exist at ${vmFile.absolutePath}", vmFile.exists())
        val source = vmFile.readText()
        val initIdx = source.indexOf("\n    init {")
        assertTrue("ElziViewModel must contain an init block", initIdx > 0)
        listOf(
            "val isOnline: StateFlow",
            "val userAccount: StateFlow",
            "val userReports: StateFlow",
            "val activeCallSession: StateFlow",
            "val chatsState: StateFlow",
            "val activeMessagesState: StateFlow",
            "val queuedOutboxCount: StateFlow",
            "val isRecordingPaused: StateFlow",
            "val recordingAmplitudes: StateFlow",
            "val voicePlaybackProgress: StateFlow",
            "val activeVoicePlayback: StateFlow",
            "val matchedContactsOnElzi: StateFlow",
            "val contactsToInvite: StateFlow",
            "val isSyncingContacts: StateFlow",
            "val hasSyncedContacts: StateFlow",
        ).forEach { decl ->
            val declIdx = source.indexOf(decl)
            assertTrue("Missing $decl in ElzinoViewModel.kt", declIdx > 0)
            assertTrue(
                "CRITICAL: '$decl' must be declared BEFORE init { } (found at $declIdx vs init at $initIdx)",
                declIdx < initIdx,
            )
        }
    }

    @Test
    fun `voice waveform generator, voice playback speed cycle, and media governance defaults work cleanly`() {
        val barsA1 = com.example.data.VoiceWaveformGenerator.barsForMessage("msg_voice_alpha", 20)
        val barsA2 = com.example.data.VoiceWaveformGenerator.barsForMessage("msg_voice_alpha", 20)
        val barsB = com.example.data.VoiceWaveformGenerator.barsForMessage("msg_voice_beta", 20)

        assertEquals(20, barsA1.size)
        assertEquals(barsA1, barsA2)
        assertNotEquals(barsA1, barsB)
        assertTrue(barsA1.all { it in 0.20f..1.0f })

        val context = ApplicationProvider.getApplicationContext<Context>()
        val voiceMgr = com.example.data.VoiceNoteManager(context)
        assertEquals(1.0f, voiceMgr.playbackSpeed.value, 0.001f)
        assertEquals(1.5f, voiceMgr.cyclePlaybackSpeed(), 0.001f)
        assertEquals(2.0f, voiceMgr.cyclePlaybackSpeed(), 0.001f)
        assertEquals(1.0f, voiceMgr.cyclePlaybackSpeed(), 0.001f)
        assertFalse(voiceMgr.isRecordingPaused.value)
        assertNull(voiceMgr.activeVoiceMeta.value)

        val meta = com.example.data.ActiveVoicePlayback(
            messageId = "msg_v1",
            chatId = "dm_a_b",
            chatTitle = "Alice",
            senderName = "Alice",
            durationSec = 18,
        )
        assertEquals("dm_a_b", meta.chatId)
        assertEquals(18, meta.durationSec)

        val defaults = PlatformConfig()
        assertTrue(defaults.allowVoiceNotes)
        assertTrue(defaults.allowMediaUploads)
        assertTrue(defaults.allowContactDiscovery)
        val restricted = defaults.copy(
            allowVoiceNotes = false,
            allowMediaUploads = false,
            allowContactDiscovery = false,
        )
        assertFalse(restricted.allowVoiceNotes)
        assertFalse(restricted.allowMediaUploads)
        assertFalse(restricted.allowContactDiscovery)
    }

    @Test
    fun `phone normalization, deterministic SHA-256 hashing across formats, masking, and invite copy work cleanly`() {
        val e164 = com.example.data.PhoneContactsManager.normalizePhoneNumber("+1 (555) 123-4567")
        val local = com.example.data.PhoneContactsManager.normalizePhoneNumber("555.123.4567")
        val intl00 = com.example.data.PhoneContactsManager.normalizePhoneNumber("001 555 123 4567")

        assertEquals("+15551234567", e164)
        assertEquals("5551234567", local)
        assertEquals("+15551234567", intl00)
        assertEquals("", com.example.data.PhoneContactsManager.normalizePhoneNumber("123"))

        val fullHashA = com.example.data.PhoneContactsManager.computeFullPhoneHash(e164)!!
        val fullHashIntl = com.example.data.PhoneContactsManager.computeFullPhoneHash(intl00)!!
        assertEquals(64, fullHashA.length)
        assertEquals(fullHashA, fullHashIntl)

        // Short 10-digit hash matches regardless of whether country code was saved
        val shortHashE164 = com.example.data.PhoneContactsManager.computeShortPhoneHash(e164)!!
        val shortHashLocal = com.example.data.PhoneContactsManager.computeShortPhoneHash(local)!!
        assertEquals(64, shortHashE164.length)
        assertEquals(shortHashE164, shortHashLocal)
        assertNotEquals(fullHashA, shortHashE164)

        val masked = com.example.data.PhoneContactsManager.maskPhoneForDisplay(e164)
        assertTrue(masked.endsWith("4567"))
        assertFalse(masked.contains("123"))

        val inviteWithLink = com.example.data.PhoneContactsManager.buildInviteText(
            contactName = "Jordan Lee",
            senderHandle = "elzi_star",
            downloadUrl = "https://elzi.manisoft.app/download",
        )
        assertTrue(inviteWithLink.contains("Hey Jordan!"))
        assertTrue(inviteWithLink.contains("@elzi_star"))
        assertTrue(inviteWithLink.contains("https://elzi.manisoft.app/download"))
    }

    @Test
    fun `all Firestore model classes pass CustomClassMapper without conflicting getters`() {
        val mapperClass = Class.forName("com.google.firebase.firestore.util.CustomClassMapper")
        val convertMethod = mapperClass.getMethod("convertToPlainJavaTypes", Any::class.java)

        val models = listOf<Any>(
            com.example.data.UserAccount(
                phoneNumber = "+15551234567",
                privacyPromptDone = true,
                blockedUids = listOf("uid_spam_1", "uid_spam_2"),
                silenceUnknownCallers = true,
            ),
            com.example.data.StarredMessage(),
            com.example.data.DirectoryProfile(phoneHash = "a".repeat(64), phoneShortHash = "b".repeat(64)),
            com.example.data.PhoneDirectoryEntry(userId = "u1", displayName = "Alice", handle = "alice"),
            com.example.data.ChatThread(
                chatType = "group",
                adminOnlyPosting = true,
                groupSlowModeSeconds = 15L,
                inviteCode = "AB23CD45",
                pinnedMessages = listOf(
                    com.example.data.SharedPinnedMessage(
                        messageId = "msg_pin_1",
                        senderName = "Alice",
                        pinnedByUid = "u1",
                        pinnedByName = "Alice",
                        ciphertext = "ZW5jcnlwdGVkX3Bpbg==",
                        iv = "MTIzNDU2Nzg5MDEy",
                        pinnedAtMs = 1_700_000_000_000L,
                        expiresAtMs = 0L,
                    )
                ),
            ),
            com.example.data.GroupInvite(
                code = "AB23CD45",
                chatId = "grp_1",
                groupName = "Elzi Builders",
                groupColor = 2L,
                groupDescription = "Private E2EE group",
                createdByUid = "u1",
                createdByName = "Alice",
                memberCount = 4L,
                usesCount = 1L,
                maxUses = 15L,
                expiresAtMs = 1_800_000_000_000L,
                active = true,
            ),
            com.example.data.SharedPinnedMessage(
                messageId = "msg_pin_2",
                senderName = "Bob",
                pinnedByUid = "u2",
                pinnedByName = "Bob",
                ciphertext = "ZW5jcnlwdGVkX3Bpbg==",
                iv = "MTIzNDU2Nzg5MDEy",
            ),
            com.example.data.EncryptedMessage(
                messageType = "video",
                mediaChunkCount = 3L,
                mediaSizeBytes = 1_200_000L,
            ),
            com.example.data.EncryptedVideoChunk(
                chatId = "dm_u1_u2",
                messageId = "msg_1",
                senderUid = "u1",
                participantUids = listOf("u1", "u2"),
                chunkIndex = 0L,
                ciphertext = "AAAA",
                iv = "BBBB",
            ),
            com.example.data.StatusUpdate(
                userId = "u1",
                authorName = "Alice",
                statusType = "video",
                text = "Live video story",
                videoDurationSec = 24L,
                videoChunkCount = 2L,
                videoMimeType = "video/mp4",
                videoSizeBytes = 740_000L,
                reactions = mapOf("u2" to "❤️", "u3" to "🔥"),
                durationHours = 48L,
                fontStyle = "bold",
                audience = "contacts",
            ),
            com.example.data.StatusVideoChunk(
                chunkIndex = 0L,
                dataBase64 = "AAAA",
                ownerUid = "u1",
            ),
            com.example.data.CallSession(),
            com.example.data.CallMediaPacket(),
            com.example.data.UserReport(),
            PlatformConfig(
                enforceAntiSpamShield = true,
                allowVideoStories = true,
                maxVideoStorySeconds = 60L,
                allowCallLinks = true,
                allowVideoMessages = true,
                maxVideoMessageSeconds = 60L,
                allowGroupInvites = true,
                allowChannels = true,
                allowSharedPins = true,
                maxPinnedMessagesPerChat = 5L,
            ),
            com.example.data.CallInvite(
                code = "CALL7K9M",
                hostUid = "u1",
                hostName = "Alice",
                hostColor = 2L,
                callType = "video",
                topic = "Weekly Sync",
                usesCount = 1L,
                expiresAtMs = 1_800_000_000_000L,
                active = true,
            ),
            com.example.data.BroadcastChannel(
                id = "ch_official_1",
                name = "Elzi Official Updates",
                handle = "elzi_official",
                description = "Verified product releases from ELZI| • |MANI\$OFT",
                category = "Official",
                accentColor = 1L,
                ownerUid = "owner_1",
                ownerName = OFFICIAL_ADMIN_SENDER,
                verified = true,
                official = true,
                suspended = false,
                followerUids = listOf("owner_1", "u2"),
                pinnedPostId = "post_1",
                pinnedPostPreview = "Elzi v2.3 is live!",
                lastPostPreview = "Elzi v2.3 is live!",
                postCount = 1L,
            ),
            com.example.data.ChannelPost(
                id = "post_1",
                channelId = "ch_official_1",
                authorUid = "owner_1",
                authorName = OFFICIAL_ADMIN_SENDER,
                text = "Elzi v2.3 Broadcast Channels are live!",
                reactions = mapOf("u2" to "🔥", "u3" to "❤️"),
                viewerUids = listOf("owner_1", "u2", "u3"),
            ),
            AdminAuditEvent(),
        )
        models.forEach { model ->
            val mapped = convertMethod.invoke(null, model)
            assertTrue("Expected map output for ${model::class.simpleName}", mapped is Map<*, *>)
        }
    }

    @Test
    fun `StatusUpdate custom TTL, reactionCounts, fontStyle, audience, and MutedStoriesStore work reliably`() {
        val baseTs = com.google.firebase.Timestamp(1_700_000_000L, 0)
        val story48 = com.example.data.StatusUpdate(
            id = "st_48",
            userId = "alice",
            authorName = "Alice",
            text = "Road trip!",
            reactions = mapOf("bob" to "🔥", "carol" to "🔥", "dave" to "❤️"),
            durationHours = 48L,
            fontStyle = "mono",
            audience = "contacts",
            createdAt = baseTs,
        )
        assertEquals(48L, story48.effectiveDurationHours)
        assertEquals(baseTs.toDate().time + 48L * 3_600_000L, story48.expiresAtMs)
        assertEquals(3, story48.totalReactions)
        assertEquals(2, story48.reactionCounts["🔥"])
        assertEquals(1, story48.reactionCounts["❤️"])
        assertEquals("mono", story48.effectiveFontStyle)
        assertEquals("contacts", story48.effectiveAudience)

        val fallbackStory = com.example.data.StatusUpdate(
            durationHours = 999L,
            fontStyle = "unknown",
            audience = "everyone",
        )
        assertEquals(24L, fallbackStory.effectiveDurationHours)
        assertEquals("classic", fallbackStory.effectiveFontStyle)
        assertEquals("public", fallbackStory.effectiveAudience)

        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.data.MutedStoriesStore.clearAll(context)
        assertFalse(com.example.data.MutedStoriesStore.isMuted("noisy_uid"))
        assertTrue(com.example.data.MutedStoriesStore.toggleMute(context, "noisy_uid"))
        assertTrue(com.example.data.MutedStoriesStore.isMuted("noisy_uid"))
        com.example.data.MutedStoriesStore.init(context)
        assertTrue(com.example.data.MutedStoriesStore.isMuted("noisy_uid"))
        assertFalse(com.example.data.MutedStoriesStore.toggleMute(context, "noisy_uid"))
        assertFalse(com.example.data.MutedStoriesStore.isMuted("noisy_uid"))
    }

    @Test
    fun `contact blocking and Stranger Call Shield accurately suppress spam while preserving known and outgoing calls`() {
        val incomingFromBlocked = com.example.data.CallSession(
            id = "call_1",
            callerUid = "spammer_uid",
            calleeUid = "me_uid",
            callerName = "Spammer",
            calleeName = "Me",
            status = "ringing",
        )
        assertTrue(
            com.example.data.shouldSuppressIncomingCall(
                call = incomingFromBlocked,
                currentUserId = "me_uid",
                blockedUids = setOf("spammer_uid"),
                silenceUnknownCallers = false,
                knownContactUids = setOf("spammer_uid"),
            )
        )

        val incomingFromStranger = incomingFromBlocked.copy(id = "call_2", callerUid = "stranger_uid", callerName = "Unknown")
        // Allowed when Stranger Call Shield is OFF
        assertFalse(
            com.example.data.shouldSuppressIncomingCall(
                call = incomingFromStranger,
                currentUserId = "me_uid",
                blockedUids = emptySet(),
                silenceUnknownCallers = false,
                knownContactUids = setOf("friend_uid"),
            )
        )
        // Suppressed when Stranger Call Shield is ON
        assertTrue(
            com.example.data.shouldSuppressIncomingCall(
                call = incomingFromStranger,
                currentUserId = "me_uid",
                blockedUids = emptySet(),
                silenceUnknownCallers = true,
                knownContactUids = setOf("friend_uid"),
            )
        )

        // Known contact is allowed even when Stranger Call Shield is ON
        val incomingFromFriend = incomingFromStranger.copy(id = "call_3", callerUid = "friend_uid", callerName = "Alice")
        assertFalse(
            com.example.data.shouldSuppressIncomingCall(
                call = incomingFromFriend,
                currentUserId = "me_uid",
                blockedUids = emptySet(),
                silenceUnknownCallers = true,
                knownContactUids = setOf("friend_uid"),
            )
        )

        // Official Mani$oft admin call is never silenced by Stranger Shield
        val incomingOfficial = incomingFromStranger.copy(
            id = "call_4",
            callerUid = "admin_uid",
            callerName = OFFICIAL_ADMIN_SENDER,
        )
        assertFalse(
            com.example.data.shouldSuppressIncomingCall(
                call = incomingOfficial,
                currentUserId = "me_uid",
                blockedUids = emptySet(),
                silenceUnknownCallers = true,
                knownContactUids = emptySet(),
            )
        )

        // Outgoing or already-connected calls are never suppressed
        val outgoingCall = incomingFromStranger.copy(id = "call_5", callerUid = "me_uid", calleeUid = "stranger_uid")
        assertFalse(
            com.example.data.shouldSuppressIncomingCall(
                call = outgoingCall,
                currentUserId = "me_uid",
                blockedUids = setOf("stranger_uid"),
                silenceUnknownCallers = true,
                knownContactUids = emptySet(),
            )
        )
        val connectedCall = incomingFromStranger.copy(id = "call_6", status = "connected")
        assertFalse(
            com.example.data.shouldSuppressIncomingCall(
                call = connectedCall,
                currentUserId = "me_uid",
                blockedUids = emptySet(),
                silenceUnknownCallers = true,
                knownContactUids = emptySet(),
            )
        )
    }

    @Test
    fun `video story chunk splitter and reassembler round-trip binary MP4 bytes losslessly and clamp clip windows`() {
        val sampleVideoBytes = ByteArray(1_150_000) { idx -> ((idx * 37 + 11) and 0xFF).toByte() }
        val chunks = com.example.data.splitBytesIntoBase64Chunks(sampleVideoBytes, rawChunkSize = 480_000)
        assertEquals(3, chunks.size)
        assertTrue(chunks.all { it.length <= 700_000 })

        val reassembled = com.example.data.reassembleBase64Chunks(chunks)
        assertArrayEquals(sampleVideoBytes, reassembled)

        // Long 120s video trimmed from 45s with 30s max -> [45_000, 75_000]
        val (start1, end1) = com.example.data.computeClampedVideoWindow(
            startMs = 45_000L,
            endMs = 120_000L,
            totalDurationMs = 120_000L,
            maxDurationSec = 30L,
        )
        assertEquals(45_000L, start1)
        assertEquals(75_000L, end1)

        // Short 12s video with 30s max -> full [0, 12_000]
        val (start2, end2) = com.example.data.computeClampedVideoWindow(
            startMs = 0L,
            endMs = 30_000L,
            totalDurationMs = 12_000L,
            maxDurationSec = 30L,
        )
        assertEquals(0L, start2)
        assertEquals(12_000L, end2)

        // PlatformConfig effectiveMaxVideoStorySeconds defaults safely
        assertEquals(30L, PlatformConfig(maxVideoStorySeconds = 99L).effectiveMaxVideoStorySeconds)
        assertEquals(60L, PlatformConfig(maxVideoStorySeconds = 60L).effectiveMaxVideoStorySeconds)
        assertEquals(15L, PlatformConfig(maxVideoStorySeconds = 15L).effectiveMaxVideoStorySeconds)
    }

    @Test
    fun `two-phone AES-256-GCM chunked chat video encrypts, decrypts losslessly, rejects tampering, and enforces config caps`() {
        val phoneA = newManager()
        val phoneB = newManager()
        val phoneEve = newManager()
        val chatId = "dm_alice_bob_video"
        val keyA = phoneA.deriveChatSessionKey(chatId, listOf("alice", "bob"))
        val keyB = phoneB.deriveChatSessionKey(chatId, listOf("bob", "alice"))
        val keyEve = phoneEve.deriveChatSessionKey(chatId, listOf("alice", "eve"))

        // 1.1 MB synthetic MP4 payload sliced into 450 KB raw chunks -> 3 chunks
        val originalMp4 = ByteArray(1_100_000) { idx -> ((idx * 53 + 7) and 0xFF).toByte() }
        val rawSlices = com.example.data.splitBytesIntoRawChunks(originalMp4, rawChunkSize = com.example.data.ENCRYPTED_VIDEO_CHUNK_RAW_BYTES)
        assertEquals(3, rawSlices.size)

        // Encrypt each slice with its own random IV
        val encryptedChunks = rawSlices.map { slice -> phoneA.encryptBytes(slice, keyA) }
        assertEquals(3, encryptedChunks.map { it.ivBase64 }.toSet().size) // every chunk uses a unique IV
        assertTrue(encryptedChunks.all { it.ciphertextBase64.length <= 650_000 })

        // Phone B decrypts all chunks and reassembles byte-for-byte identical MP4
        val decryptedSlices = encryptedChunks.map { enc ->
            phoneB.decryptBytes(enc.ciphertextBase64, enc.ivBase64, keyB)!!
        }
        val reassembled = com.example.data.reassembleRawChunks(decryptedSlices)
        assertArrayEquals(originalMp4, reassembled)

        // Outsider / wrong key CANNOT decrypt any chunk
        assertNull(phoneEve.decryptBytes(encryptedChunks[0].ciphertextBase64, encryptedChunks[0].ivBase64, keyEve))

        // AES-GCM authentication tag rejects even a 1-char tamper in chunk ciphertext
        val tampered = encryptedChunks[1].ciphertextBase64.let { ct ->
            val flipped = if (ct[10] == 'A') 'B' else 'A'
            ct.substring(0, 10) + flipped + ct.substring(11)
        }
        assertNull(phoneB.decryptBytes(tampered, encryptedChunks[1].ivBase64, keyB))

        // PlatformConfig effectiveMaxVideoMessageSeconds & BuildConfig versionCode >= 3
        assertEquals(30L, PlatformConfig(maxVideoMessageSeconds = 77L).effectiveMaxVideoMessageSeconds)
        assertEquals(60L, PlatformConfig(maxVideoMessageSeconds = 60L).effectiveMaxVideoMessageSeconds)
        assertEquals(15L, PlatformConfig(maxVideoMessageSeconds = 15L).effectiveMaxVideoMessageSeconds)
        assertTrue(BuildConfig.VERSION_CODE >= 3)
    }

    @Test
    fun `shared E2EE pinned messages, group @mentions autocomplete, expiry labels, and call audio codec work cleanly`() {
        val phoneA = newManager()
        val phoneB = newManager()
        val chatId = "grp_pins_test"
        val keyA = phoneA.deriveChatSessionKey(chatId, listOf("alice", "bob", "carol"))
        val keyB = phoneB.deriveChatSessionKey(chatId, listOf("carol", "alice", "bob"))

        // 1. Encrypt shared pin snippet on Phone A and decrypt identically on Phone B
        val encryptedPin = phoneA.encryptText("Release meeting moved to 4 PM EST @everyone", keyA)
        val nowMs = System.currentTimeMillis()
        val activePin = com.example.data.SharedPinnedMessage(
            messageId = "msg_101",
            senderName = "Alice",
            pinnedByUid = "alice",
            pinnedByName = "Alice",
            ciphertext = encryptedPin.ciphertextBase64,
            iv = encryptedPin.ivBase64,
            pinnedAtMs = nowMs,
            expiresAtMs = nowMs + 7L * 24L * 3_600_000L,
        )
        val expiredPin = activePin.copy(
            messageId = "msg_expired",
            expiresAtMs = nowMs - 60_000L,
        )
        val thread = com.example.data.ChatThread(
            id = chatId,
            chatType = "group",
            participantUids = listOf("alice", "bob", "carol"),
            pinnedMessages = listOf(activePin, expiredPin),
        )
        assertEquals(1, thread.activeSharedPinsCount)
        assertFalse(activePin.expiresAtMs in 1L..nowMs)
        assertTrue(expiredPin.expiresAtMs in 1L..nowMs)
        assertEquals(
            "Release meeting moved to 4 PM EST @everyone",
            phoneB.decryptText(activePin.ciphertext, activePin.iv, keyB),
        )

        // 2. Pin expiry labels and PlatformConfig pin cap clamping
        assertEquals("Pinned", ElziMessageFormatter.formatPinExpiryLabel(0L, nowMs))
        assertEquals("Expired", ElziMessageFormatter.formatPinExpiryLabel(nowMs - 1000L, nowMs))
        assertTrue(ElziMessageFormatter.formatPinExpiryLabel(nowMs + 3L * 3_600_000L, nowMs).endsWith("h left"))
        assertTrue(ElziMessageFormatter.formatPinExpiryLabel(nowMs + 5L * 86_400_000L, nowMs).endsWith("d left"))
        assertEquals(3, PlatformConfig(maxPinnedMessagesPerChat = 99L).effectiveMaxPinnedMessages)
        assertEquals(5, PlatformConfig(maxPinnedMessagesPerChat = 5L).effectiveMaxPinnedMessages)
        assertEquals(1, PlatformConfig(maxPinnedMessagesPerChat = 1L).effectiveMaxPinnedMessages)

        // 3. @Mention query extraction, application, and rich text span highlighting
        assertEquals("ali", ElziMessageFormatter.extractActiveMentionQuery("Hey @ali"))
        assertEquals("", ElziMessageFormatter.extractActiveMentionQuery("Check @"))
        assertNull(ElziMessageFormatter.extractActiveMentionQuery("email@domain.com"))
        assertNull(ElziMessageFormatter.extractActiveMentionQuery("Hello world"))
        assertEquals(
            "Hey @alice_dev ",
            ElziMessageFormatter.applyMentionToDraft("Hey @ali", "alice_dev"),
        )
        val richMention = ElziMessageFormatter.formatRichMessageText(
            rawText = "Ping @alice_dev and @everyone about release",
            linkColor = Color.Blue,
            codeBackground = Color.LightGray,
        )
        assertTrue(richMention.spanStyles.size >= 2)

        // 4. Call audio IMA-ADPCM codec & engine crash-safety verification (empty/malformed inputs + round-trip)
        val pcm = ShortArray(2800) { i -> ((kotlin.math.sin(i * 0.15) * 14_000.0).toInt()).toShort() }
        val adpcm = com.example.data.ImaAdpcmCodec.encode(pcm)
        val decodedPcm = com.example.data.ImaAdpcmCodec.decode(adpcm)
        assertEquals(pcm.size, decodedPcm.size)
        assertTrue(com.example.data.ImaAdpcmCodec.computeNormalizedRms(decodedPcm) > 0.1f)
        assertEquals(0, com.example.data.ImaAdpcmCodec.decode(ByteArray(2)).size)
        assertNull(com.example.data.CallVideoCodec.decodeJpegToBitmap(ByteArray(0)))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val callAudio = com.example.data.ElziCallAudioEngine(context)
        callAudio.startRinging(isIncoming = false)
        callAudio.stopRinging()
        callAudio.stopRinging() // Idempotent stop must never double-release native ToneGenerator
        callAudio.releaseAll()
        assertFalse(callAudio.isConnectedAudioRunning())
    }

    @Test
    fun `smart group invite pass codes, expiry, seat caps, and unread divider math work deterministically`() {
        // 1. Invite code normalization, validation, formatting, and generation
        assertEquals("A7K9P2QX", com.example.data.normalizeGroupInviteCode("elzi-a7k9-p2qx"))
        assertEquals("A7K9P2QX", com.example.data.normalizeGroupInviteCode("  ELZI A7K9 P2QX "))
        assertTrue(com.example.data.isValidGroupInviteCode("A7K9P2QX"))
        assertFalse(com.example.data.isValidGroupInviteCode("SHORT"))
        assertFalse(com.example.data.isValidGroupInviteCode("TOO_LONG_99"))
        assertEquals("ELZI-A7K9-P2QX", com.example.data.formatGroupInviteCode("a7k9p2qx"))

        val generated1 = com.example.data.generateGroupInviteCode()
        val generated2 = com.example.data.generateGroupInviteCode()
        assertTrue(com.example.data.isValidGroupInviteCode(generated1))
        assertTrue(com.example.data.isValidGroupInviteCode(generated2))
        assertNotEquals(generated1, generated2)

        // 2. GroupInvite expiry, seat cap, and active usability checks
        val nowMs = 1_750_000_000_000L
        val activeInvite = com.example.data.GroupInvite(
            code = "A7K9P2QX",
            chatId = "grp_alpha",
            groupName = "Alpha E2EE",
            usesCount = 3L,
            maxUses = 5L,
            expiresAtMs = nowMs + 3_600_000L,
            active = true,
        )
        assertTrue(activeInvite.isUsableAt(nowMs))
        assertFalse(activeInvite.isExpiredAt(nowMs))
        assertFalse(activeInvite.isSeatCapReached)
        assertEquals(2L, activeInvite.remainingSeats)
        assertEquals("ELZI-A7K9-P2QX", activeInvite.formattedCode)

        val expiredInvite = activeInvite.copy(expiresAtMs = nowMs - 1000L)
        assertTrue(expiredInvite.isExpiredAt(nowMs))
        assertFalse(expiredInvite.isUsableAt(nowMs))

        val exhaustedInvite = activeInvite.copy(usesCount = 5L, maxUses = 5L)
        assertTrue(exhaustedInvite.isSeatCapReached)
        assertEquals(0L, exhaustedInvite.remainingSeats)
        assertFalse(exhaustedInvite.isUsableAt(nowMs))

        val revokedInvite = activeInvite.copy(active = false)
        assertFalse(revokedInvite.isUsableAt(nowMs))

        val unlimitedInvite = activeInvite.copy(maxUses = 0L, expiresAtMs = 0L)
        assertNull(unlimitedInvite.remainingSeats)
        assertTrue(unlimitedInvite.isUsableAt(nowMs))

        // 3. Inline Unread Messages Divider computation
        fun makeDecrypted(
            id: String,
            senderUid: String,
            createdAtMs: Long,
            deleted: Boolean = false,
            pendingSync: Boolean = false,
        ) = com.example.data.DecryptedMessage(
            id = id,
            chatId = "grp_alpha",
            senderUid = senderUid,
            senderName = senderUid,
            messageType = "text",
            plaintext = "Hello",
            decryptedMediaBytes = null,
            mediaWidth = 0,
            mediaHeight = 0,
            mediaMimeType = "",
            mediaFileName = "",
            mediaDurationSec = 0,
            replyToSender = null,
            replyToSnippet = null,
            reactions = emptyMap(),
            edited = false,
            forwarded = false,
            readBy = emptyList(),
            deleted = deleted,
            pendingSync = pendingSync,
            encryptedVerified = true,
            createdAtMs = createdAtMs,
        )

        val messages = listOf(
            makeDecrypted("m1", "bob", 1_000_000L),
            makeDecrypted("m2", "alice", 2_000_000L), // own message skipped
            makeDecrypted("m3", "bob", 3_000_000L),   // index 2: first unread incoming message
            makeDecrypted("m4", "bob", 4_000_000L),   // second unread incoming message
            makeDecrypted("m5", "bob", 5_000_000L, deleted = true), // recalled excluded
            makeDecrypted("m6", "bob", 6_000_000L, pendingSync = true), // pending excluded
        )
        val divider = com.example.data.computeUnreadDividerPosition(
            messages = messages,
            currentUserId = "alice",
            initialReadCursorMs = 1_500_000L,
        )
        assertTrue(divider != null)
        assertEquals(2, divider!!.first) // index of m3
        assertEquals(2, divider.second)  // m3 + m4

        // When cursor is 0 (never opened), returns null to avoid noisy divider on brand-new open
        assertNull(
            com.example.data.computeUnreadDividerPosition(
                messages = messages,
                currentUserId = "alice",
                initialReadCursorMs = 0L,
            )
        )

        // Version check for Elzi v2.2
        assertTrue(BuildConfig.VERSION_CODE >= 4)
    }

    @Test
    fun `broadcast channel handles, follower counts, reactions, compact formatting, and v2_3 config work cleanly`() {
        // 1. Handle normalization & validation
        assertEquals("elzi_official", com.example.data.normalizeChannelHandle("  @Elzi Official!! "))
        assertEquals("mani_oft_2026", com.example.data.normalizeChannelHandle("MANI\$OFT---2026"))
        assertTrue(com.example.data.isValidChannelHandle("elzi_official"))
        assertFalse(com.example.data.isValidChannelHandle("ab"))
        assertFalse(com.example.data.isValidChannelHandle("has space"))
        assertFalse(com.example.data.isValidChannelHandle("UPPER_CASE"))

        // 2. BroadcastChannel derived fields
        val channel = com.example.data.BroadcastChannel(
            id = "ch_1",
            name = "Elzi Official",
            handle = "elzi_official",
            category = "Official",
            ownerUid = "owner_1",
            verified = true,
            official = true,
            followerUids = listOf("owner_1", "u2", "u3", "u4"),
        )
        assertEquals("@elzi_official", channel.formattedHandle)
        assertEquals(4, channel.followerCount)

        // 3. ChannelPost reactions & views aggregation
        val post = com.example.data.ChannelPost(
            id = "post_1",
            channelId = "ch_1",
            authorUid = "owner_1",
            authorName = OFFICIAL_ADMIN_SENDER,
            text = "Welcome to Broadcast Channels!",
            reactions = mapOf("u1" to "🔥", "u2" to "🔥", "u3" to "❤️"),
            viewerUids = listOf("owner_1", "u1", "u2", "u3"),
        )
        assertEquals(4, post.viewCount)
        assertEquals(3, post.totalReactions)
        assertEquals(mapOf("🔥" to 2, "❤️" to 1), post.reactionCounts)

        // 4. Compact count formatting & PlatformConfig default
        assertEquals("42", com.example.ui.formatCompactCount(42))
        assertEquals("1.5K", com.example.ui.formatCompactCount(1_500))
        assertEquals("2.3M", com.example.ui.formatCompactCount(2_300_000))
        assertTrue(PlatformConfig().allowChannels)

        // 5. Version check for Elzi v2.3
        assertTrue(BuildConfig.VERSION_CODE >= 5)
    }

    @Test
    fun `verified contact cards, expiring E2EE call invite links, and v2_4 config work cleanly`() {
        // 1. Verified E2EE Contact Card round-trip & preview formatting (zero raw phone/email PII)
        val encoded = ElziMessageFormatter.encodeContactCard(
            userId = "uid_maya_99",
            displayName = "Maya | Lin",
            handle = "@maya_lin",
            avatarColor = 3,
            keyFingerprint = "A1B2-C3D4-E5F6-7788",
            statusBio = "Encrypted always",
        )
        val parsed = ElziMessageFormatter.parseContactCard(encoded)
        assertTrue(parsed != null)
        assertEquals("uid_maya_99", parsed!!.userId)
        assertEquals("Maya   Lin", parsed.displayName)
        assertEquals("maya_lin", parsed.handle)
        assertEquals(3, parsed.avatarColor)
        assertEquals("A1B2-C3D4-E5F6-7788", parsed.keyFingerprint)
        assertEquals("Encrypted always", parsed.statusBio)
        assertTrue(ElziMessageFormatter.formatChatListPreview(encoded).contains("Contact: Maya   Lin (@maya_lin)"))
        assertTrue(ElziMessageFormatter.suggestQuickReplies(encoded, "text").isNotEmpty())
        assertNull(ElziMessageFormatter.parseContactCard("Plain message"))

        // 2. Call Invite code generation, normalization, validation, and display formatting
        val generated = com.example.data.generateCallInviteCode()
        assertEquals(8, generated.length)
        assertTrue(com.example.data.isValidCallInviteCode(generated))
        assertEquals("ABCD1234", com.example.data.normalizeCallInviteCode("  call-abcd-1234  "))
        assertEquals("WXYZ5678", com.example.data.normalizeCallInviteCode("ELZI-CALL-wxyz-5678"))
        assertEquals("CALL-ABCD-1234", com.example.data.formatCallInviteCode("abcd1234"))
        assertFalse(com.example.data.isValidCallInviteCode("SHORT"))
        assertFalse(com.example.data.isValidCallInviteCode("BAD-CODE"))

        // 3. CallInvite expiry & usability helpers + share text
        val nowMs = 1_750_000_000_000L
        val activeInvite = com.example.data.CallInvite(
            code = "ABCD1234",
            hostUid = "u1",
            hostName = "Alice",
            hostColor = 1L,
            callType = "video",
            topic = "Sprint Review",
            usesCount = 2L,
            expiresAtMs = nowMs + 3_600_000L,
            active = true,
        )
        assertFalse(activeInvite.isExpiredAt(nowMs))
        assertTrue(activeInvite.isUsableAt(nowMs))
        assertEquals("CALL-ABCD-1234", activeInvite.formattedCode)
        assertEquals("Expires in 1h", com.example.ui.formatCallInviteExpiry(activeInvite.expiresAtMs, nowMs))
        assertEquals("No expiry", com.example.ui.formatCallInviteExpiry(0L, nowMs))
        assertEquals("Expired", com.example.ui.formatCallInviteExpiry(nowMs - 1_000L, nowMs))
        val shareText = com.example.ui.buildCallInviteShareText(activeInvite)
        assertTrue(shareText.contains("CALL-ABCD-1234"))
        assertTrue(shareText.contains("Sprint Review"))

        val revokedInvite = activeInvite.copy(active = false)
        assertFalse(revokedInvite.isUsableAt(nowMs))
        val expiredInvite = activeInvite.copy(expiresAtMs = nowMs - 5_000L)
        assertTrue(expiredInvite.isExpiredAt(nowMs))
        assertFalse(expiredInvite.isUsableAt(nowMs))

        // 4. PlatformConfig default & Elzi v2.4 version check
        assertTrue(PlatformConfig().allowCallLinks)
        assertTrue(BuildConfig.VERSION_CODE >= 6)
    }
}
