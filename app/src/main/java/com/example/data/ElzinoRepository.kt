package com.example.data

import android.util.Base64
import com.example.crypto.ElzinoCryptoManager
import com.example.crypto.IdentityKeyBundle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.crypto.SecretKey

/**
 * Self-contained Room-backed repository for Elzino (Powered by Mani$oft).
 * Zero Firebase / cloud dependencies — every message, voice note, photo, and file is encrypted
 * on-device with ECDH P-256 + AES-256-GCM before being stored in SQLite.
 */
class ElzinoRepository(
    private val dao: ElzinoDao,
) {
    fun observePrimaryAccount(): Flow<UserAccount?> =
        dao.observePrimaryAccount().map { it?.toDomain() }

    fun observeUserAccount(uid: String): Flow<UserAccount?> =
        dao.observeAccount(uid).map { it?.toDomain() }

    fun observeOwnDirectory(uid: String): Flow<DirectoryProfile?> =
        dao.observeProfile(uid).map { it?.toDomain() }

    fun observeDirectory(): Flow<List<DirectoryProfile>> =
        dao.observeAllProfiles().map { list -> list.map { it.toDomain() } }

    fun observeChats(): Flow<List<ChatThread>> =
        dao.observeAllChats().map { list -> list.map { it.toDomain() } }

    fun observeMessages(chatId: String): Flow<List<EncryptedMessage>> =
        dao.observeMessages(chatId).map { list -> list.map { it.toDomain() } }

    fun observeRecentRawCipherRecords(): Flow<List<RawCipherRecord>> =
        dao.observeRecentEncryptedMessages().map { list ->
            list.map { msg ->
                RawCipherRecord(
                    messageId = msg.id,
                    chatId = msg.chatId,
                    senderName = msg.senderName,
                    messageType = msg.messageType,
                    ciphertextPreview = msg.ciphertext.take(44) + if (msg.ciphertext.length > 44) "…" else "",
                    ivPreview = msg.iv.take(20),
                    hasEncryptedMedia = !msg.mediaCiphertext.isNullOrBlank(),
                    createdAtMs = msg.createdAtMs,
                )
            }
        }

    fun observeMessageCount(): Flow<Int> = dao.observeMessageCount()

    fun observeStarredMessages(): Flow<List<StarredMessage>> =
        dao.observeStarred().map { list -> list.map { it.toDomain() } }

    fun observeActiveStatuses(): Flow<List<StatusUpdate>> {
        val cutoff = System.currentTimeMillis() - 86_400_000L
        return dao.observeActiveStatuses(cutoff).map { list -> list.map { it.toDomain() } }
    }

    fun observeCalls(): Flow<List<CallSession>> =
        dao.observeCalls().map { list -> list.map { it.toDomain() } }

    // --- ONBOARDING & LOCAL IDENTITY ---

    suspend fun createOrUnlockLocalProfile(
        displayName: String,
        handle: String,
        secretPin: String,
        cryptoManager: ElzinoCryptoManager,
    ): Result<String> = runCatching {
        val uid = "elzino_owner"
        val now = System.currentTimeMillis()
        val cleanName = displayName.trim().ifBlank { "Elo Zino" }.take(60)
        val cleanHandle = sanitizeHandle(handle.ifBlank { cleanName })
        val cleanPin = secretPin.filter { it.isDigit() }.ifBlank { "2025" }.take(6)
        val keys = cryptoManager.getOrCreateIdentityKeys(uid)

        val existingAccount = dao.getAccount(uid)
        dao.upsertAccount(
            UserAccountEntity(
                userId = uid,
                email = "Local Private Vault • Mani\$oft",
                secretPin = existingAccount?.secretPin ?: cleanPin,
                stealthMode = existingAccount?.stealthMode ?: false,
                dataSaverEnabled = existingAccount?.dataSaverEnabled ?: false,
                readReceiptsEnabled = existingAccount?.readReceiptsEnabled ?: true,
                pinnedChatIdsCsv = existingAccount?.pinnedChatIdsCsv ?: "",
                mutedChatIdsCsv = existingAccount?.mutedChatIdsCsv ?: "",
                createdAtMs = existingAccount?.createdAtMs ?: now,
                updatedAtMs = now,
            )
        )

        val existingProfile = dao.getProfile(uid)
        dao.upsertProfile(
            ProfileEntity(
                userId = uid,
                displayName = cleanName,
                handle = cleanHandle,
                statusBio = existingProfile?.statusBio ?: "Protected by Elzino E2EE • Mani\$oft",
                avatarColor = existingProfile?.avatarColor ?: 0L,
                publicKey = keys.publicKeyBase64,
                keyFingerprint = keys.fingerprint,
                discoverable = true,
                online = true,
                lastSeenMs = now,
                createdAtMs = existingProfile?.createdAtMs ?: now,
                updatedAtMs = now,
            )
        )

        // Ensure personal Elo Zino Vault exists
        val vaultId = "vault_$uid"
        if (dao.getChat(vaultId) == null) {
            val sessionKey = cryptoManager.deriveSessionKey(keys.keyPair.private, keys.publicKeyBase64, vaultId)
            val welcome = sessionKey?.let {
                cryptoManager.encryptText("Welcome to Elo Zino Vault — AES-256-GCM locked locally by Mani\$oft.", it)
            }
            dao.upsertChat(
                ChatEntity(
                    id = vaultId,
                    participantUidsCsv = listOf(uid).toCsv(),
                    creatorUid = uid,
                    peerUid = uid,
                    creatorName = cleanName,
                    peerName = "Elo Zino Vault",
                    creatorPublicKey = keys.publicKeyBase64,
                    peerPublicKey = keys.publicKeyBase64,
                    chatType = "vault",
                    groupName = null,
                    groupColor = null,
                    encryptedGroupKeysJson = null,
                    disappearingSeconds = 0L,
                    typingUid = null,
                    typingName = null,
                    typingAtMs = null,
                    lastCiphertext = welcome?.ciphertextBase64 ?: "",
                    lastIv = welcome?.ivBase64 ?: "",
                    lastMessageType = if (welcome != null) "text" else "none",
                    lastSenderUid = if (welcome != null) uid else "",
                    lastMessageAtMs = now,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )
            if (welcome != null) {
                dao.upsertMessage(
                    MessageEntity(
                        id = "msg_welcome_${UUID.randomUUID().toString().take(8)}",
                        chatId = vaultId,
                        senderUid = uid,
                        senderName = cleanName,
                        participantUidsCsv = listOf(uid).toCsv(),
                        messageType = "text",
                        ciphertext = welcome.ciphertextBase64,
                        iv = welcome.ivBase64,
                        mediaCiphertext = null,
                        mediaIv = null,
                        mediaWidth = null,
                        mediaHeight = null,
                        mediaMimeType = null,
                        mediaFileName = null,
                        mediaDurationSec = null,
                        replyToId = null,
                        replyToSender = null,
                        replyToCiphertext = null,
                        replyToIv = null,
                        reactionsJson = null,
                        edited = false,
                        forwarded = false,
                        senderPublicKey = keys.publicKeyBase64,
                        readByCsv = listOf(uid).toCsv(),
                        deleted = false,
                        createdAtMs = now,
                        updatedAtMs = now,
                    )
                )
            }
        }
        uid
    }

    suspend fun addLocalContact(
        displayName: String,
        handle: String,
        statusBio: String,
        avatarColor: Int,
        cryptoManager: ElzinoCryptoManager,
    ): Result<DirectoryProfile> = runCatching {
        val now = System.currentTimeMillis()
        val cleanName = displayName.trim().take(60)
        require(cleanName.isNotEmpty()) { "Contact name cannot be empty" }
        val peerUid = "peer_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val peerKeys = cryptoManager.getOrCreateIdentityKeys(peerUid)
        val entity = ProfileEntity(
            userId = peerUid,
            displayName = cleanName,
            handle = sanitizeHandle(handle.ifBlank { cleanName }),
            statusBio = statusBio.trim().ifBlank { "Encrypted Elzino Contact" }.take(140),
            avatarColor = avatarColor.coerceIn(0, 7).toLong(),
            publicKey = peerKeys.publicKeyBase64,
            keyFingerprint = peerKeys.fingerprint,
            discoverable = true,
            online = true,
            lastSeenMs = now,
            createdAtMs = now,
            updatedAtMs = now,
        )
        dao.upsertProfile(entity)
        entity.toDomain()
    }

    suspend fun toggleContactOnline(peerUid: String): Result<Unit> = runCatching {
        val p = dao.getProfile(peerUid) ?: return@runCatching
        val now = System.currentTimeMillis()
        dao.upsertProfile(p.copy(online = !p.online, lastSeenMs = now, updatedAtMs = now))
    }

    // --- CHATS & E2EE GROUPS ---

    suspend fun startOrGetDirectChat(
        me: DirectoryProfile,
        peer: DirectoryProfile,
    ): Result<ChatThread> = runCatching {
        val now = System.currentTimeMillis()
        val isVault = me.userId == peer.userId
        val chatId = if (isVault) {
            "vault_${me.userId}"
        } else {
            val pair = listOf(me.userId, peer.userId).sorted()
            "dm_${pair[0]}_${pair[1]}"
        }
        val existing = dao.getChat(chatId)
        if (existing != null) {
            return@runCatching existing.toDomain()
        }
        val entity = ChatEntity(
            id = chatId,
            participantUidsCsv = if (isVault) listOf(me.userId).toCsv() else listOf(me.userId, peer.userId).toCsv(),
            creatorUid = me.userId,
            peerUid = peer.userId,
            creatorName = me.displayName,
            peerName = if (isVault) "Elo Zino Vault" else peer.displayName,
            creatorPublicKey = me.publicKey,
            peerPublicKey = peer.publicKey,
            chatType = if (isVault) "vault" else "direct",
            groupName = null,
            groupColor = null,
            encryptedGroupKeysJson = null,
            disappearingSeconds = 0L,
            typingUid = null,
            typingName = null,
            typingAtMs = null,
            lastCiphertext = "",
            lastIv = "",
            lastMessageType = "none",
            lastSenderUid = "",
            lastMessageAtMs = now,
            createdAtMs = now,
            updatedAtMs = now,
        )
        dao.upsertChat(entity)
        entity.toDomain()
    }

    suspend fun createGroupChat(
        groupName: String,
        groupColor: Int,
        me: DirectoryProfile,
        members: List<DirectoryProfile>,
        identityKeys: IdentityKeyBundle,
        cryptoManager: ElzinoCryptoManager,
    ): Result<ChatThread> = runCatching {
        val cleanName = groupName.trim().take(60)
        require(cleanName.isNotEmpty()) { "Group name cannot be empty" }
        val allMembers = (listOf(me) + members).distinctBy { it.userId }.take(20)
        val chatId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val groupKey = cryptoManager.generateGroupSessionKey()

        val wrappedKeys = mutableMapOf<String, String>()
        allMembers.forEach { member ->
            val wrapped = cryptoManager.wrapGroupKeyForPeer(
                groupKey = groupKey,
                myPrivateKey = identityKeys.keyPair.private,
                peerPublicKeyBase64 = member.publicKey,
                chatId = chatId,
            )
            if (wrapped != null) {
                wrappedKeys[member.userId] = wrapped
            }
        }

        val entity = ChatEntity(
            id = chatId,
            participantUidsCsv = allMembers.map { it.userId }.toCsv(),
            creatorUid = me.userId,
            peerUid = me.userId,
            creatorName = me.displayName,
            peerName = cleanName,
            creatorPublicKey = me.publicKey,
            peerPublicKey = me.publicKey,
            chatType = "group",
            groupName = cleanName,
            groupColor = groupColor.coerceIn(0, 7).toLong(),
            encryptedGroupKeysJson = wrappedKeys.toJsonString(),
            disappearingSeconds = 0L,
            typingUid = null,
            typingName = null,
            typingAtMs = null,
            lastCiphertext = "",
            lastIv = "",
            lastMessageType = "none",
            lastSenderUid = "",
            lastMessageAtMs = now,
            createdAtMs = now,
            updatedAtMs = now,
        )
        dao.upsertChat(entity)
        entity.toDomain()
    }

    // --- ENCRYPTED MESSAGES (TEXT, PHOTO, VOICE, DOCUMENT) ---

    suspend fun sendEncryptedText(
        chat: ChatThread,
        sender: DirectoryProfile,
        plaintext: String,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
        replyTo: ReplyContext? = null,
        forwarded: Boolean = false,
    ): Result<Unit> = runCatching {
        val trimmed = plaintext.trim()
        require(trimmed.isNotEmpty()) { "Message cannot be empty" }
        val now = System.currentTimeMillis()
        val encrypted = cryptoManager.encryptText(trimmed, sessionKey)
        val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

        dao.upsertMessage(
            MessageEntity(
                id = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                chatId = chat.id,
                senderUid = sender.userId,
                senderName = sender.displayName,
                participantUidsCsv = chat.participantUids.toCsv(),
                messageType = "text",
                ciphertext = encrypted.ciphertextBase64,
                iv = encrypted.ivBase64,
                mediaCiphertext = null,
                mediaIv = null,
                mediaWidth = null,
                mediaHeight = null,
                mediaMimeType = null,
                mediaFileName = null,
                mediaDurationSec = null,
                replyToId = replyTo?.messageId,
                replyToSender = replyTo?.senderName,
                replyToCiphertext = replyEncrypted?.ciphertextBase64,
                replyToIv = replyEncrypted?.ivBase64,
                reactionsJson = null,
                edited = false,
                forwarded = forwarded,
                senderPublicKey = sender.publicKey,
                readByCsv = listOf(sender.userId).toCsv(),
                deleted = false,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        updateChatPreview(chat.id, encrypted.ciphertextBase64, encrypted.ivBase64, "text", sender.userId, now)
    }

    suspend fun sendEncryptedImage(
        chat: ChatThread,
        sender: DirectoryProfile,
        media: PreparedMedia,
        caption: String,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
        replyTo: ReplyContext? = null,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val cleanCaption = caption.trim()
        val encryptedCaption = cryptoManager.encryptText(cleanCaption, sessionKey)
        val encryptedMedia = cryptoManager.encryptBytes(media.jpegBytes, sessionKey)
        val previewLabel = if (cleanCaption.isNotEmpty()) "Photo: $cleanCaption" else "Encrypted photo"
        val encryptedPreview = cryptoManager.encryptText(previewLabel, sessionKey)
        val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

        dao.upsertMessage(
            MessageEntity(
                id = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                chatId = chat.id,
                senderUid = sender.userId,
                senderName = sender.displayName,
                participantUidsCsv = chat.participantUids.toCsv(),
                messageType = "image",
                ciphertext = encryptedCaption.ciphertextBase64,
                iv = encryptedCaption.ivBase64,
                mediaCiphertext = encryptedMedia.ciphertextBase64,
                mediaIv = encryptedMedia.ivBase64,
                mediaWidth = media.width.toLong(),
                mediaHeight = media.height.toLong(),
                mediaMimeType = "image/jpeg",
                mediaFileName = null,
                mediaDurationSec = null,
                replyToId = replyTo?.messageId,
                replyToSender = replyTo?.senderName,
                replyToCiphertext = replyEncrypted?.ciphertextBase64,
                replyToIv = replyEncrypted?.ivBase64,
                reactionsJson = null,
                edited = false,
                forwarded = false,
                senderPublicKey = sender.publicKey,
                readByCsv = listOf(sender.userId).toCsv(),
                deleted = false,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        updateChatPreview(chat.id, encryptedPreview.ciphertextBase64, encryptedPreview.ivBase64, "image", sender.userId, now)
    }

    suspend fun sendEncryptedVoiceNote(
        chat: ChatThread,
        sender: DirectoryProfile,
        voiceNote: RecordedVoiceNote,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
        replyTo: ReplyContext? = null,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val label = "Voice note (${voiceNote.durationSec}s)"
        val encryptedLabel = cryptoManager.encryptText(label, sessionKey)
        val encryptedAudio = cryptoManager.encryptBytes(voiceNote.audioBytes, sessionKey)
        val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

        dao.upsertMessage(
            MessageEntity(
                id = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                chatId = chat.id,
                senderUid = sender.userId,
                senderName = sender.displayName,
                participantUidsCsv = chat.participantUids.toCsv(),
                messageType = "audio",
                ciphertext = encryptedLabel.ciphertextBase64,
                iv = encryptedLabel.ivBase64,
                mediaCiphertext = encryptedAudio.ciphertextBase64,
                mediaIv = encryptedAudio.ivBase64,
                mediaWidth = null,
                mediaHeight = null,
                mediaMimeType = "audio/mp4",
                mediaFileName = "voice_note.m4a",
                mediaDurationSec = voiceNote.durationSec.toLong(),
                replyToId = replyTo?.messageId,
                replyToSender = replyTo?.senderName,
                replyToCiphertext = replyEncrypted?.ciphertextBase64,
                replyToIv = replyEncrypted?.ivBase64,
                reactionsJson = null,
                edited = false,
                forwarded = false,
                senderPublicKey = sender.publicKey,
                readByCsv = listOf(sender.userId).toCsv(),
                deleted = false,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        updateChatPreview(chat.id, encryptedLabel.ciphertextBase64, encryptedLabel.ivBase64, "audio", sender.userId, now)
    }

    suspend fun sendEncryptedDocument(
        chat: ChatThread,
        sender: DirectoryProfile,
        document: PreparedDocument,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
        replyTo: ReplyContext? = null,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val label = "File: ${document.fileName}"
        val encryptedLabel = cryptoManager.encryptText(label, sessionKey)
        val encryptedFile = cryptoManager.encryptBytes(document.bytes, sessionKey)
        val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

        dao.upsertMessage(
            MessageEntity(
                id = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                chatId = chat.id,
                senderUid = sender.userId,
                senderName = sender.displayName,
                participantUidsCsv = chat.participantUids.toCsv(),
                messageType = "file",
                ciphertext = encryptedLabel.ciphertextBase64,
                iv = encryptedLabel.ivBase64,
                mediaCiphertext = encryptedFile.ciphertextBase64,
                mediaIv = encryptedFile.ivBase64,
                mediaWidth = null,
                mediaHeight = null,
                mediaMimeType = document.mimeType,
                mediaFileName = document.fileName,
                mediaDurationSec = null,
                replyToId = replyTo?.messageId,
                replyToSender = replyTo?.senderName,
                replyToCiphertext = replyEncrypted?.ciphertextBase64,
                replyToIv = replyEncrypted?.ivBase64,
                reactionsJson = null,
                edited = false,
                forwarded = false,
                senderPublicKey = sender.publicKey,
                readByCsv = listOf(sender.userId).toCsv(),
                deleted = false,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        updateChatPreview(chat.id, encryptedLabel.ciphertextBase64, encryptedLabel.ivBase64, "file", sender.userId, now)
    }

    private suspend fun updateChatPreview(
        chatId: String,
        ciphertext: String,
        iv: String,
        messageType: String,
        senderUid: String,
        now: Long,
    ) {
        val existing = dao.getChat(chatId) ?: return
        dao.upsertChat(
            existing.copy(
                lastCiphertext = ciphertext,
                lastIv = iv,
                lastMessageType = messageType,
                lastSenderUid = senderUid,
                lastMessageAtMs = now,
                typingUid = null,
                typingName = null,
                typingAtMs = null,
                updatedAtMs = now,
            )
        )
    }

    // --- REACTIONS, EDITS, RECALL, TYPING, DISAPPEARING, PINS, MUTES, STARS ---

    suspend fun toggleReaction(
        userId: String,
        messageId: String,
        emoji: String,
    ): Result<Unit> = runCatching {
        val existing = dao.getMessage(messageId) ?: return@runCatching
        val updated = existing.reactionsJson.toStringMap().toMutableMap()
        if (updated[userId] == emoji) updated.remove(userId) else updated[userId] = emoji
        dao.upsertMessage(existing.copy(reactionsJson = updated.toJsonString(), updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun editTextMessage(
        messageId: String,
        newPlaintext: String,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
    ): Result<Unit> = runCatching {
        val trimmed = newPlaintext.trim()
        require(trimmed.isNotEmpty()) { "Edited message cannot be empty" }
        val existing = dao.getMessage(messageId) ?: return@runCatching
        val encrypted = cryptoManager.encryptText(trimmed, sessionKey)
        dao.upsertMessage(
            existing.copy(
                ciphertext = encrypted.ciphertextBase64,
                iv = encrypted.ivBase64,
                edited = true,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun recallMessage(messageId: String): Result<Unit> = runCatching {
        val existing = dao.getMessage(messageId) ?: return@runCatching
        dao.upsertMessage(
            existing.copy(
                deleted = true,
                ciphertext = "recalled",
                iv = "recalled_iv_0000",
                mediaCiphertext = null,
                mediaIv = null,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun markMessagesRead(userId: String, messageIds: List<String>) {
        val now = System.currentTimeMillis()
        messageIds.forEach { id ->
            val msg = dao.getMessage(id) ?: return@forEach
            val readers = msg.readByCsv.fromCsv().toMutableList()
            if (userId !in readers) {
                readers.add(userId)
                dao.upsertMessage(msg.copy(readByCsv = readers.toCsv(), updatedAtMs = now))
            }
        }
    }

    suspend fun setTypingStatus(chatId: String, userId: String, displayName: String, active: Boolean) {
        val existing = dao.getChat(chatId) ?: return
        val now = System.currentTimeMillis()
        dao.upsertChat(
            existing.copy(
                typingUid = if (active) userId else null,
                typingName = if (active) displayName else null,
                typingAtMs = if (active) now else null,
                updatedAtMs = now,
            )
        )
    }

    suspend fun setDisappearingTimer(chatId: String, seconds: Long): Result<Unit> = runCatching {
        val existing = dao.getChat(chatId) ?: return@runCatching
        dao.upsertChat(existing.copy(disappearingSeconds = seconds, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun togglePinChat(userId: String, chatId: String): Result<Boolean> = runCatching {
        val acc = dao.getAccount(userId) ?: return@runCatching false
        val pinned = acc.pinnedChatIdsCsv.fromCsv().toMutableList()
        val nowPinned = if (chatId in pinned) {
            pinned.remove(chatId)
            false
        } else {
            pinned.add(chatId)
            true
        }
        dao.upsertAccount(acc.copy(pinnedChatIdsCsv = pinned.toCsv(), updatedAtMs = System.currentTimeMillis()))
        nowPinned
    }

    suspend fun toggleMuteChat(userId: String, chatId: String): Result<Boolean> = runCatching {
        val acc = dao.getAccount(userId) ?: return@runCatching false
        val muted = acc.mutedChatIdsCsv.fromCsv().toMutableList()
        val nowMuted = if (chatId in muted) {
            muted.remove(chatId)
            false
        } else {
            muted.add(chatId)
            true
        }
        dao.upsertAccount(acc.copy(mutedChatIdsCsv = muted.toCsv(), updatedAtMs = System.currentTimeMillis()))
        nowMuted
    }

    suspend fun starMessage(
        messageId: String,
        chatId: String,
        chatTitle: String,
        senderName: String,
        messageType: String,
        preview: String,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        dao.upsertStarred(
            StarredEntity(
                id = messageId,
                chatId = chatId,
                chatTitle = chatTitle.take(60),
                senderName = senderName.take(60),
                messageType = messageType,
                preview = preview.take(500),
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
    }

    suspend fun unstarMessage(starId: String) {
        dao.deleteStarred(starId)
    }

    // --- 24-HOUR STATUS / STORIES ---

    suspend fun postTextStatus(
        author: DirectoryProfile,
        text: String,
        bgColorIndex: Int,
    ): Result<Unit> = runCatching {
        val clean = text.trim().take(400)
        require(clean.isNotEmpty()) { "Status text cannot be empty" }
        val now = System.currentTimeMillis()
        dao.upsertStatus(
            StatusEntity(
                id = "st_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                userId = author.userId,
                authorName = author.displayName,
                authorColor = author.avatarColor,
                statusType = "text",
                text = clean,
                bgColorIndex = bgColorIndex.coerceIn(0, 7).toLong(),
                imageBase64 = null,
                discoverable = true,
                viewerUidsCsv = "",
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
    }

    suspend fun postImageStatus(
        author: DirectoryProfile,
        media: PreparedMedia,
        caption: String,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val imgB64 = Base64.encodeToString(media.jpegBytes, Base64.NO_WRAP)
        dao.upsertStatus(
            StatusEntity(
                id = "st_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                userId = author.userId,
                authorName = author.displayName,
                authorColor = author.avatarColor,
                statusType = "image",
                text = caption.trim().take(400),
                bgColorIndex = 0L,
                imageBase64 = imgB64,
                discoverable = true,
                viewerUidsCsv = "",
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
    }

    suspend fun markStatusViewed(statusId: String, viewerUid: String) {
        val st = dao.getStatus(statusId) ?: return
        val viewers = st.viewerUidsCsv.fromCsv().toMutableList()
        if (viewerUid !in viewers) {
            viewers.add(viewerUid)
            dao.upsertStatus(st.copy(viewerUidsCsv = viewers.toCsv(), updatedAtMs = System.currentTimeMillis()))
        }
    }

    suspend fun deleteStatus(statusId: String) {
        dao.deleteStatus(statusId)
    }

    // --- VOICE & VIDEO CALLS ---

    suspend fun startCall(
        callerUid: String,
        callerName: String,
        calleeUid: String,
        calleeName: String,
        callType: String,
    ): Result<String> = runCatching {
        val id = "call_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        dao.upsertCall(
            CallEntity(
                id = id,
                participantUidsCsv = listOf(callerUid, calleeUid).toCsv(),
                callerUid = callerUid,
                calleeUid = calleeUid,
                callerName = callerName,
                calleeName = calleeName,
                callType = if (callType == "video") "video" else "voice",
                status = "ringing",
                durationSec = 0L,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        id
    }

    suspend fun updateCallStatus(callId: String, status: String, durationSec: Int) {
        val call = dao.getCall(callId) ?: return
        dao.upsertCall(
            call.copy(
                status = status,
                durationSec = durationSec.coerceAtLeast(0).toLong(),
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    // --- PROFILE, ACCOUNT & SECRET MANI$OFT VAULT CONTROLS ---

    suspend fun updateProfile(
        uid: String,
        displayName: String,
        handle: String,
        statusBio: String,
        avatarColor: Int,
        discoverable: Boolean,
    ): Result<Unit> = runCatching {
        val existing = dao.getProfile(uid) ?: return@runCatching
        val cleanName = displayName.trim().ifBlank { existing.displayName }.take(60)
        val cleanHandle = sanitizeHandle(handle.ifBlank { existing.handle })
        dao.upsertProfile(
            existing.copy(
                displayName = cleanName,
                handle = cleanHandle,
                statusBio = statusBio.trim().take(140),
                avatarColor = avatarColor.coerceIn(0, 7).toLong(),
                discoverable = discoverable,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun updateAccountSettings(
        uid: String,
        dataSaverEnabled: Boolean,
        readReceiptsEnabled: Boolean,
    ) {
        val acc = dao.getAccount(uid) ?: return
        dao.upsertAccount(
            acc.copy(
                dataSaverEnabled = dataSaverEnabled,
                readReceiptsEnabled = readReceiptsEnabled,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun updateSecretPanelSettings(
        uid: String,
        newPin: String,
        stealthMode: Boolean,
    ): Result<Unit> = runCatching {
        val acc = dao.getAccount(uid) ?: return@runCatching
        val cleanPin = newPin.filter { it.isDigit() }.take(6)
        require(cleanPin.length >= 4) { "Secret PIN must be 4 to 6 digits" }
        dao.upsertAccount(
            acc.copy(
                secretPin = cleanPin,
                stealthMode = stealthMode,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun purgeAllVaultData() {
        dao.clearAllMessages()
        dao.clearAllChats()
        dao.clearAllStarred()
        dao.clearAllStatuses()
        dao.clearAllCalls()
        dao.clearAllProfiles()
        dao.clearAllAccounts()
    }

    private fun sanitizeHandle(raw: String): String {
        val cleaned = raw.lowercase().replace(Regex("[^a-z0-9_]"), "_").replace(Regex("_+"), "_").trim('_')
        return if (cleaned.length >= 3) cleaned.take(32) else "elo_zino"
    }
}

// --- Entity -> Domain Mappers ---

private fun UserAccountEntity.toDomain() = UserAccount(
    id = userId,
    userId = userId,
    email = email,
    secretPin = secretPin,
    stealthMode = stealthMode,
    dataSaverEnabled = dataSaverEnabled,
    readReceiptsEnabled = readReceiptsEnabled,
    pinnedChatIds = pinnedChatIdsCsv.fromCsv(),
    mutedChatIds = mutedChatIdsCsv.fromCsv(),
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
)

private fun ProfileEntity.toDomain() = DirectoryProfile(
    id = userId,
    userId = userId,
    displayName = displayName,
    handle = handle,
    statusBio = statusBio,
    avatarColor = avatarColor,
    publicKey = publicKey,
    keyFingerprint = keyFingerprint,
    discoverable = discoverable,
    online = online,
    lastSeenMs = lastSeenMs,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
)

private fun ChatEntity.toDomain() = ChatThread(
    id = id,
    participantUids = participantUidsCsv.fromCsv(),
    creatorUid = creatorUid,
    peerUid = peerUid,
    creatorName = creatorName,
    peerName = peerName,
    creatorPublicKey = creatorPublicKey,
    peerPublicKey = peerPublicKey,
    chatType = chatType,
    groupName = groupName,
    groupColor = groupColor,
    encryptedGroupKeys = encryptedGroupKeysJson?.toStringMap()?.ifEmpty { null },
    disappearingSeconds = disappearingSeconds,
    typingUid = typingUid,
    typingName = typingName,
    typingAtMs = typingAtMs,
    lastCiphertext = lastCiphertext,
    lastIv = lastIv,
    lastMessageType = lastMessageType,
    lastSenderUid = lastSenderUid,
    lastMessageAtMs = lastMessageAtMs,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
)

private fun MessageEntity.toDomain() = EncryptedMessage(
    id = id,
    chatId = chatId,
    senderUid = senderUid,
    senderName = senderName,
    participantUids = participantUidsCsv.fromCsv(),
    messageType = messageType,
    ciphertext = ciphertext,
    iv = iv,
    mediaCiphertext = mediaCiphertext,
    mediaIv = mediaIv,
    mediaWidth = mediaWidth,
    mediaHeight = mediaHeight,
    mediaMimeType = mediaMimeType,
    mediaFileName = mediaFileName,
    mediaDurationSec = mediaDurationSec,
    replyToId = replyToId,
    replyToSender = replyToSender,
    replyToCiphertext = replyToCiphertext,
    replyToIv = replyToIv,
    reactions = reactionsJson?.toStringMap()?.ifEmpty { null },
    edited = edited,
    forwarded = forwarded,
    senderPublicKey = senderPublicKey,
    readBy = readByCsv.fromCsv(),
    deleted = deleted,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
)

private fun StarredEntity.toDomain() = StarredMessage(
    id = id,
    chatId = chatId,
    chatTitle = chatTitle,
    senderName = senderName,
    messageType = messageType,
    preview = preview,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
)

private fun StatusEntity.toDomain() = StatusUpdate(
    id = id,
    userId = userId,
    authorName = authorName,
    authorColor = authorColor,
    statusType = statusType,
    text = text,
    bgColorIndex = bgColorIndex,
    imageBase64 = imageBase64,
    discoverable = discoverable,
    viewerUids = viewerUidsCsv.fromCsv(),
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
)

private fun CallEntity.toDomain() = CallSession(
    id = id,
    participantUids = participantUidsCsv.fromCsv(),
    callerUid = callerUid,
    calleeUid = calleeUid,
    callerName = callerName,
    calleeName = calleeName,
    callType = callType,
    status = status,
    durationSec = durationSec,
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
)
