package com.example.data

import android.content.Context
import android.util.Base64
import com.example.R
import com.example.crypto.CloudKeyBackup
import com.example.crypto.ElziCryptoManager
import com.example.crypto.IdentityKeyBundle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.crypto.SecretKey
import kotlin.math.abs

/**
 * Multi-phone real-time Firestore repository for Elzi (from Mani$oft).
 * Every message, photo, voice note, and document is encrypted on-device with
 * ECDH P-256 + AES-256-GCM before syncing across phones via Cloud Firestore.
 */
class ElziRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- REAL-TIME STREAMS (100% ALIGNED WITH FIRESTORE SECURITY RULES) ---

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserAccount::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeOwnDirectory(uid: String): Flow<DirectoryProfile?> = flow {
        val path = "directory/$uid"
        emitAll(
            db.collection("directory").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(DirectoryProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeDirectory(uid: String): Flow<List<DirectoryProfile>> = flow {
        val path = "directory"
        emitAll(
            db.collection("directory")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectoryProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeChats(uid: String): Flow<List<ChatThread>> = flow {
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAtMs }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(chatId: String, uid: String): Flow<List<EncryptedMessage>> = flow {
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EncryptedMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAtMs }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeStarredMessages(uid: String): Flow<List<StarredMessage>> = flow {
        val path = "users/$uid/starred"
        emitAll(
            db.collection("users").document(uid).collection("starred")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StarredMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAtMs }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeActiveStatuses(uid: String): Flow<List<StatusUpdate>> = flow {
        val path = "statuses"
        emitAll(
            db.collection("statuses")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap ->
                    val cutoff = System.currentTimeMillis() - 86_400_000L
                    snap.toObjects(StatusUpdate::class.java, ServerTimestampBehavior.ESTIMATE)
                        .filter { it.createdAtMs >= cutoff }
                        .sortedByDescending { it.createdAtMs }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeCalls(uid: String): Flow<List<CallSession>> = flow {
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAtMs }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    // --- ACCOUNT BOOTSTRAP & ONLINE PRESENCE ---

    suspend fun bootstrapAuthenticatedUser(
        identityKeys: IdentityKeyBundle,
        cryptoManager: ElziCryptoManager,
    ): Result<IdentityKeyBundle> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = currentUser.uid
        var lastPath = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val email = currentUser.email?.trim()?.take(120)

            // Restore cloud-synced ECDH identity keypair if already backed up in owner-only users/{uid}
            var activeKeys = identityKeys
            if (userSnap.exists()) {
                val backupPub = userSnap.getString("keyBackupPublic").orEmpty()
                val backupCipher = userSnap.getString("keyBackupCiphertext").orEmpty()
                val backupIv = userSnap.getString("keyBackupIv").orEmpty()
                if (backupPub.isNotBlank() && backupCipher.isNotBlank() && backupIv.isNotBlank()) {
                    val restored = cryptoManager.importCloudKeyBackup(
                        uid,
                        CloudKeyBackup(backupPub, backupCipher, backupIv),
                    )
                    if (restored != null) {
                        activeKeys = restored
                    }
                } else {
                    val backup = cryptoManager.exportCloudKeyBackup(uid, activeKeys)
                    val updates = mutableMapOf<String, Any>(
                        "keyBackupPublic" to backup.publicKeyBase64,
                        "keyBackupCiphertext" to backup.ciphertextBase64,
                        "keyBackupIv" to backup.ivBase64,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (!email.isNullOrBlank()) updates["email"] = email
                    userRef.update(updates).await()
                }
                if (!email.isNullOrBlank() && userSnap.getString("email") != email) {
                    userRef.update(
                        mapOf(
                            "email" to email,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } else {
                val backup = cryptoManager.exportCloudKeyBackup(uid, activeKeys)
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "secretPin" to DEFAULT_SECRET_PIN,
                    "stealthMode" to false,
                    "dataSaverEnabled" to false,
                    "readReceiptsEnabled" to true,
                    "pinnedChatIds" to emptyList<String>(),
                    "mutedChatIds" to emptyList<String>(),
                    "keyBackupPublic" to backup.publicKeyBase64,
                    "keyBackupCiphertext" to backup.ciphertextBase64,
                    "keyBackupIv" to backup.ivBase64,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                userRef.set(payload).await()
            }

            lastPath = "directory/$uid"
            val dirRef = db.collection("directory").document(uid)
            val dirSnap = dirRef.get().await()
            val rawName = currentUser.displayName?.trim()
                ?.ifBlank { email?.substringBefore("@") }
                ?.take(60)
                ?.ifBlank { "Elzi User" } ?: "Elzi User"

            if (!dirSnap.exists()) {
                val handle = sanitizeHandle(email?.substringBefore("@") ?: rawName)
                val dirPayload = mapOf(
                    "userId" to uid,
                    "displayName" to rawName,
                    "handle" to handle,
                    "statusBio" to "Hey there! I am using Elzi.",
                    "avatarColor" to ((uid.hashCode() and 0x7FFFFFFF) % 8).toLong(),
                    "publicKey" to activeKeys.publicKeyBase64,
                    "keyFingerprint" to activeKeys.fingerprint,
                    "discoverable" to true,
                    "online" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                dirRef.set(dirPayload).await()
            } else {
                dirRef.update(
                    mapOf(
                        "publicKey" to activeKeys.publicKeyBase64,
                        "keyFingerprint" to activeKeys.fingerprint,
                        "online" to true,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // Ensure personal self-chat ("You") exists
            val vaultId = "vault_$uid"
            lastPath = "chats/$vaultId"
            val vaultRef = db.collection("chats").document(vaultId)
            val vaultSnap = vaultRef.get().await()
            if (!vaultSnap.exists()) {
                val displayName = dirSnap.getString("displayName")?.ifBlank { rawName } ?: rawName
                val sessionKey = cryptoManager.deriveChatSessionKey(vaultId, listOf(uid))
                val welcome = cryptoManager.encryptText(
                    "Message yourself to keep notes, photos, and files.",
                    sessionKey,
                )
                val chatPayload = mapOf(
                    "participantUids" to listOf(uid),
                    "creatorUid" to uid,
                    "peerUid" to uid,
                    "creatorName" to displayName,
                    "peerName" to "$displayName (You)",
                    "creatorPublicKey" to activeKeys.publicKeyBase64,
                    "peerPublicKey" to activeKeys.publicKeyBase64,
                    "chatType" to "vault",
                    "disappearingSeconds" to 0L,
                    "lastCiphertext" to (welcome?.ciphertextBase64 ?: ""),
                    "lastIv" to (welcome?.ivBase64 ?: ""),
                    "lastMessageType" to if (welcome != null) "text" else "none",
                    "lastSenderUid" to if (welcome != null) uid else "",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                vaultRef.set(chatPayload).await()

                if (welcome != null) {
                    val msgId = "msg_welcome_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                    lastPath = "chats/$vaultId/messages/$msgId"
                    val msgPayload = mapOf(
                        "chatId" to vaultId,
                        "senderUid" to uid,
                        "senderName" to displayName,
                        "participantUids" to listOf(uid),
                        "messageType" to "text",
                        "ciphertext" to welcome.ciphertextBase64,
                        "iv" to welcome.ivBase64,
                        "edited" to false,
                        "forwarded" to false,
                        "senderPublicKey" to activeKeys.publicKeyBase64,
                        "readBy" to listOf(uid),
                        "deleted" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    vaultRef.collection("messages").document(msgId).set(msgPayload).await()
                }
            }
            Result.success(activeKeys)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, lastPath)
            Result.failure(e)
        }
    }

    suspend fun setOnlinePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "directory/$uid"
        return try {
            db.collection("directory").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CHATS & E2EE GROUPS ---

    suspend fun startOrGetDirectChat(
        me: DirectoryProfile,
        peer: DirectoryProfile,
    ): Result<ChatThread> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val isVault = uid == peer.userId
            val chatId = if (isVault) {
                "vault_$uid"
            } else {
                val pair = listOf(uid, peer.userId).sorted()
                "dm_${pair[0]}_${pair[1]}"
            }
            path = "chats/$chatId"
            val docRef = db.collection("chats").document(chatId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(ChatThread::class.java, ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val participants = if (isVault) listOf(uid) else listOf(uid, peer.userId)
            val payload = mapOf(
                "participantUids" to participants,
                "creatorUid" to uid,
                "peerUid" to peer.userId,
                "creatorName" to me.displayName.take(60).ifBlank { "Elzi User" },
                "peerName" to (if (isVault) "${me.displayName} (You)" else peer.displayName).take(60).ifBlank { "Friend" },
                "creatorPublicKey" to me.publicKey,
                "peerPublicKey" to peer.publicKey,
                "chatType" to if (isVault) "vault" else "direct",
                "disappearingSeconds" to 0L,
                "lastCiphertext" to "",
                "lastIv" to "",
                "lastMessageType" to "none",
                "lastSenderUid" to "",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(ChatThread::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: ChatThread(
                    id = chatId,
                    participantUids = participants,
                    creatorUid = uid,
                    peerUid = peer.userId,
                    creatorName = me.displayName,
                    peerName = if (isVault) "${me.displayName} (You)" else peer.displayName,
                    creatorPublicKey = me.publicKey,
                    peerPublicKey = peer.publicKey,
                    chatType = if (isVault) "vault" else "direct",
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        groupName: String,
        groupColor: Int,
        me: DirectoryProfile,
        members: List<DirectoryProfile>,
        identityKeys: IdentityKeyBundle,
        cryptoManager: ElziCryptoManager,
    ): Result<ChatThread> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val cleanName = groupName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Group name cannot be empty" }
            val allMembers = (listOf(me) + members).distinctBy { it.userId }.take(20)
            val chatId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "chats/$chatId"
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

            val participantUids = allMembers.map { it.userId }
            val payload = mapOf(
                "participantUids" to participantUids,
                "creatorUid" to uid,
                "peerUid" to uid,
                "creatorName" to me.displayName.take(60).ifBlank { "Elzi User" },
                "peerName" to cleanName,
                "creatorPublicKey" to me.publicKey,
                "peerPublicKey" to me.publicKey,
                "chatType" to "group",
                "groupName" to cleanName,
                "groupColor" to groupColor.coerceIn(0, 7).toLong(),
                "encryptedGroupKeys" to wrappedKeys,
                "disappearingSeconds" to 0L,
                "lastCiphertext" to "",
                "lastIv" to "",
                "lastMessageType" to "none",
                "lastSenderUid" to "",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val docRef = db.collection("chats").document(chatId)
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(ChatThread::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: ChatThread(
                    id = chatId,
                    participantUids = participantUids,
                    creatorUid = uid,
                    peerUid = uid,
                    creatorName = me.displayName,
                    peerName = cleanName,
                    creatorPublicKey = me.publicKey,
                    peerPublicKey = me.publicKey,
                    chatType = "group",
                    groupName = cleanName,
                    groupColor = groupColor.coerceIn(0, 7).toLong(),
                    encryptedGroupKeys = wrappedKeys,
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ENCRYPTED MESSAGES (TEXT, PHOTO, VOICE, DOCUMENT) ---

    suspend fun sendEncryptedText(
        chat: ChatThread,
        sender: DirectoryProfile,
        plaintext: String,
        sessionKey: SecretKey,
        cryptoManager: ElziCryptoManager,
        replyTo: ReplyContext? = null,
        forwarded: Boolean = false,
        senderPublicKey: String = sender.publicKey,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val trimmed = plaintext.trim()
            require(trimmed.isNotEmpty()) { "Message cannot be empty" }
            val encrypted = cryptoManager.encryptText(trimmed, sessionKey)
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            path = "chats/${chat.id}/messages/$msgId"
            val payload = mapOf(
                "chatId" to chat.id,
                "senderUid" to uid,
                "senderName" to sender.displayName.take(60).ifBlank { "Elzi User" },
                "participantUids" to chat.participantUids,
                "messageType" to "text",
                "ciphertext" to encrypted.ciphertextBase64,
                "iv" to encrypted.ivBase64,
                "replyToId" to replyTo?.messageId?.take(128),
                "replyToSender" to replyTo?.senderName?.take(60),
                "replyToCiphertext" to replyEncrypted?.ciphertextBase64,
                "replyToIv" to replyEncrypted?.ivBase64,
                "edited" to false,
                "forwarded" to forwarded,
                "senderPublicKey" to senderPublicKey.ifBlank { sender.publicKey },
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.collection("chats").document(chat.id)
                .collection("messages").document(msgId)
                .set(payload).await()

            updateChatPreview(chat.id, encrypted.ciphertextBase64, encrypted.ivBase64, "text", uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendEncryptedImage(
        chat: ChatThread,
        sender: DirectoryProfile,
        media: PreparedMedia,
        caption: String,
        sessionKey: SecretKey,
        cryptoManager: ElziCryptoManager,
        replyTo: ReplyContext? = null,
        senderPublicKey: String = sender.publicKey,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim()
            val encryptedCaption = cryptoManager.encryptText(cleanCaption, sessionKey)
            val encryptedMedia = cryptoManager.encryptBytes(media.jpegBytes, sessionKey)
            require(encryptedMedia.ciphertextBase64.length <= 650_000) { "Photo is too large to send." }
            val previewLabel = if (cleanCaption.isNotEmpty()) "Photo: $cleanCaption" else "Photo"
            val encryptedPreview = cryptoManager.encryptText(previewLabel, sessionKey)
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            path = "chats/${chat.id}/messages/$msgId"
            val payload = mapOf(
                "chatId" to chat.id,
                "senderUid" to uid,
                "senderName" to sender.displayName.take(60).ifBlank { "Elzi User" },
                "participantUids" to chat.participantUids,
                "messageType" to "image",
                "ciphertext" to encryptedCaption.ciphertextBase64,
                "iv" to encryptedCaption.ivBase64,
                "mediaCiphertext" to encryptedMedia.ciphertextBase64,
                "mediaIv" to encryptedMedia.ivBase64,
                "mediaWidth" to media.width.toLong(),
                "mediaHeight" to media.height.toLong(),
                "mediaMimeType" to "image/jpeg",
                "replyToId" to replyTo?.messageId?.take(128),
                "replyToSender" to replyTo?.senderName?.take(60),
                "replyToCiphertext" to replyEncrypted?.ciphertextBase64,
                "replyToIv" to replyEncrypted?.ivBase64,
                "edited" to false,
                "forwarded" to false,
                "senderPublicKey" to senderPublicKey.ifBlank { sender.publicKey },
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.collection("chats").document(chat.id)
                .collection("messages").document(msgId)
                .set(payload).await()

            updateChatPreview(chat.id, encryptedPreview.ciphertextBase64, encryptedPreview.ivBase64, "image", uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendEncryptedVoiceNote(
        chat: ChatThread,
        sender: DirectoryProfile,
        voiceNote: RecordedVoiceNote,
        sessionKey: SecretKey,
        cryptoManager: ElziCryptoManager,
        replyTo: ReplyContext? = null,
        senderPublicKey: String = sender.publicKey,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val label = "Voice note (${voiceNote.durationSec}s)"
            val encryptedLabel = cryptoManager.encryptText(label, sessionKey)
            val encryptedAudio = cryptoManager.encryptBytes(voiceNote.audioBytes, sessionKey)
            require(encryptedAudio.ciphertextBase64.length <= 650_000) { "Voice note is too large to send." }
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            path = "chats/${chat.id}/messages/$msgId"
            val payload = mapOf(
                "chatId" to chat.id,
                "senderUid" to uid,
                "senderName" to sender.displayName.take(60).ifBlank { "Elzi User" },
                "participantUids" to chat.participantUids,
                "messageType" to "audio",
                "ciphertext" to encryptedLabel.ciphertextBase64,
                "iv" to encryptedLabel.ivBase64,
                "mediaCiphertext" to encryptedAudio.ciphertextBase64,
                "mediaIv" to encryptedAudio.ivBase64,
                "mediaMimeType" to "audio/mp4",
                "mediaFileName" to "voice_note.m4a",
                "mediaDurationSec" to voiceNote.durationSec.coerceIn(0, 300).toLong(),
                "replyToId" to replyTo?.messageId?.take(128),
                "replyToSender" to replyTo?.senderName?.take(60),
                "replyToCiphertext" to replyEncrypted?.ciphertextBase64,
                "replyToIv" to replyEncrypted?.ivBase64,
                "edited" to false,
                "forwarded" to false,
                "senderPublicKey" to senderPublicKey.ifBlank { sender.publicKey },
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.collection("chats").document(chat.id)
                .collection("messages").document(msgId)
                .set(payload).await()

            updateChatPreview(chat.id, encryptedLabel.ciphertextBase64, encryptedLabel.ivBase64, "audio", uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendEncryptedDocument(
        chat: ChatThread,
        sender: DirectoryProfile,
        document: PreparedDocument,
        sessionKey: SecretKey,
        cryptoManager: ElziCryptoManager,
        replyTo: ReplyContext? = null,
        senderPublicKey: String = sender.publicKey,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val label = "File: ${document.fileName}"
            val encryptedLabel = cryptoManager.encryptText(label, sessionKey)
            val encryptedFile = cryptoManager.encryptBytes(document.bytes, sessionKey)
            require(encryptedFile.ciphertextBase64.length <= 650_000) { "Document exceeds 450 KB limit." }
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            path = "chats/${chat.id}/messages/$msgId"
            val payload = mapOf(
                "chatId" to chat.id,
                "senderUid" to uid,
                "senderName" to sender.displayName.take(60).ifBlank { "Elzi User" },
                "participantUids" to chat.participantUids,
                "messageType" to "file",
                "ciphertext" to encryptedLabel.ciphertextBase64,
                "iv" to encryptedLabel.ivBase64,
                "mediaCiphertext" to encryptedFile.ciphertextBase64,
                "mediaIv" to encryptedFile.ivBase64,
                "mediaMimeType" to document.mimeType.take(120),
                "mediaFileName" to document.fileName.take(160),
                "replyToId" to replyTo?.messageId?.take(128),
                "replyToSender" to replyTo?.senderName?.take(60),
                "replyToCiphertext" to replyEncrypted?.ciphertextBase64,
                "replyToIv" to replyEncrypted?.ivBase64,
                "edited" to false,
                "forwarded" to false,
                "senderPublicKey" to senderPublicKey.ifBlank { sender.publicKey },
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.collection("chats").document(chat.id)
                .collection("messages").document(msgId)
                .set(payload).await()

            updateChatPreview(chat.id, encryptedLabel.ciphertextBase64, encryptedLabel.ivBase64, "file", uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun updateChatPreview(
        chatId: String,
        ciphertext: String,
        iv: String,
        messageType: String,
        senderUid: String,
    ) {
        val path = "chats/$chatId"
        try {
            db.collection("chats").document(chatId).update(
                mapOf(
                    "lastCiphertext" to ciphertext.take(12_000),
                    "lastIv" to iv.take(128),
                    "lastMessageType" to messageType,
                    "lastSenderUid" to senderUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUid" to null,
                    "typingName" to null,
                    "typingAt" to null,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    // --- REACTIONS, EDITS, RECALL, TYPING, DISAPPEARING, PINS, MUTES, STARS ---

    suspend fun toggleReaction(
        chatId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String,
    ): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val updated = currentReactions.toMutableMap()
            if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChecklistItem(
        chatId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        itemIndex: Int,
    ): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            val key = ElziMessageFormatter.checklistReactionKey(itemIndex)
            val updated = currentReactions.toMutableMap()
            if (updated[key] == "checked") updated.remove(key) else updated[key] = "checked"
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun editTextMessage(
        chatId: String,
        messageId: String,
        newPlaintext: String,
        sessionKey: SecretKey,
        cryptoManager: ElziCryptoManager,
    ): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            val trimmed = newPlaintext.trim()
            require(trimmed.isNotEmpty()) { "Edited message cannot be empty" }
            val encrypted = cryptoManager.encryptText(trimmed, sessionKey)
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "ciphertext" to encrypted.ciphertextBase64,
                        "iv" to encrypted.ivBase64,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recallMessage(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deleted" to true,
                        "ciphertext" to "recalled",
                        "iv" to "recalled_iv_0000",
                        "mediaCiphertext" to null,
                        "mediaIv" to null,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesRead(chatId: String, messageIds: List<String>) {
        val uid = auth.currentUser?.uid ?: return
        for (id in messageIds) {
            val path = "chats/$chatId/messages/$id"
            try {
                db.collection("chats").document(chatId)
                    .collection("messages").document(id)
                    .update(
                        mapOf(
                            "readBy" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, path)
            }
        }
    }

    suspend fun setTypingStatus(chatId: String, displayName: String, active: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        val path = "chats/$chatId"
        try {
            db.collection("chats").document(chatId).update(
                mapOf(
                    "typingUid" to if (active) uid else null,
                    "typingName" to if (active) displayName.take(60) else null,
                    "typingAt" to if (active) FieldValue.serverTimestamp() else null,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun setDisappearingTimer(chatId: String, seconds: Long): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            val safeSeconds = when (seconds) {
                86_400L, 604_800L -> seconds
                else -> 0L
            }
            db.collection("chats").document(chatId).update(
                mapOf(
                    "disappearingSeconds" to safeSeconds,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinChat(chatId: String, currentlyPinned: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val op = if (currentlyPinned) FieldValue.arrayRemove(chatId) else FieldValue.arrayUnion(chatId)
            db.collection("users").document(uid).update(
                mapOf(
                    "pinnedChatIds" to op,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(!currentlyPinned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMuteChat(chatId: String, currentlyMuted: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val op = if (currentlyMuted) FieldValue.arrayRemove(chatId) else FieldValue.arrayUnion(chatId)
            db.collection("users").document(uid).update(
                mapOf(
                    "mutedChatIds" to op,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(!currentlyMuted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun starMessage(
        messageId: String,
        chatId: String,
        chatTitle: String,
        senderName: String,
        messageType: String,
        preview: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/starred/$messageId"
        return try {
            val safeType = if (messageType in listOf("text", "image", "audio", "file")) messageType else "text"
            db.collection("users").document(uid)
                .collection("starred").document(messageId)
                .set(
                    mapOf(
                        "chatId" to chatId.take(128),
                        "chatTitle" to chatTitle.take(80).ifBlank { "Chat" },
                        "senderName" to senderName.take(80).ifBlank { "User" },
                        "messageType" to safeType,
                        "preview" to preview.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unstarMessage(starId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/starred/$starId"
        return try {
            db.collection("users").document(uid)
                .collection("starred").document(starId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 24-HOUR STATUS / STORIES ---

    suspend fun postTextStatus(
        author: DirectoryProfile,
        text: String,
        bgColorIndex: Int,
    ): Result<Unit> {
        var path = "statuses"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(400)
            require(clean.isNotEmpty()) { "Status text cannot be empty" }
            val statusId = "st_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            path = "statuses/$statusId"
            db.collection("statuses").document(statusId).set(
                mapOf(
                    "userId" to uid,
                    "authorName" to author.displayName.take(60).ifBlank { "Elzi User" },
                    "authorColor" to author.avatarColor.coerceIn(0L, 7L),
                    "statusType" to "text",
                    "text" to clean,
                    "bgColorIndex" to bgColorIndex.coerceIn(0, 7).toLong(),
                    "discoverable" to true,
                    "viewerUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun postImageStatus(
        author: DirectoryProfile,
        media: PreparedMedia,
        caption: String,
    ): Result<Unit> {
        var path = "statuses"
        return try {
            val uid = requireUserId()
            val imgB64 = Base64.encodeToString(media.jpegBytes, Base64.NO_WRAP)
            require(imgB64.length <= 650_000) { "Photo is too large for Status." }
            val statusId = "st_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            path = "statuses/$statusId"
            db.collection("statuses").document(statusId).set(
                mapOf(
                    "userId" to uid,
                    "authorName" to author.displayName.take(60).ifBlank { "Elzi User" },
                    "authorColor" to author.avatarColor.coerceIn(0L, 7L),
                    "statusType" to "image",
                    "text" to caption.trim().take(400),
                    "bgColorIndex" to 0L,
                    "imageBase64" to imgB64,
                    "discoverable" to true,
                    "viewerUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(statusId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "statuses/$statusId"
        return try {
            db.collection("statuses").document(statusId).update(
                mapOf(
                    "viewerUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- VOICE & VIDEO CALLS ---

    suspend fun startCall(
        callerName: String,
        calleeUid: String,
        calleeName: String,
        callType: String,
    ): Result<String> {
        var path = "calls"
        return try {
            val uid = requireUserId()
            val id = "call_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            path = "calls/$id"
            db.collection("calls").document(id).set(
                mapOf(
                    "participantUids" to listOf(uid, calleeUid),
                    "callerUid" to uid,
                    "calleeUid" to calleeUid,
                    "callerName" to callerName.take(60).ifBlank { "Elzi User" },
                    "calleeName" to calleeName.take(60).ifBlank { "Friend" },
                    "callType" to if (callType == "video") "video" else "voice",
                    "status" to "ringing",
                    "durationSec" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(callId: String, status: String, durationSec: Int): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            val safeStatus = if (status in listOf("ringing", "connected", "ended", "declined", "missed")) status else "ended"
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to safeStatus,
                    "durationSec" to durationSec.coerceIn(0, 86_400).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PROFILE, ACCOUNT & SECRET MANI$OFT PANEL SETTINGS ---

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        statusBio: String,
        avatarColor: Int,
        discoverable: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "directory/$uid"
        return try {
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Name cannot be empty" }
            val cleanHandle = sanitizeHandle(handle.ifBlank { cleanName })
            db.collection("directory").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "statusBio" to statusBio.trim().take(140),
                    "avatarColor" to avatarColor.coerceIn(0, 7).toLong(),
                    "discoverable" to discoverable,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccountSettings(
        dataSaverEnabled: Boolean,
        readReceiptsEnabled: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "dataSaverEnabled" to dataSaverEnabled,
                    "readReceiptsEnabled" to readReceiptsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSecretPanelSettings(
        newPin: String,
        stealthMode: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanPin = newPin.trim().take(32)
            require(cleanPin.length >= 4) { "Secret passcode must be at least 4 characters" }
            db.collection("users").document(uid).update(
                mapOf(
                    "secretPin" to cleanPin,
                    "stealthMode" to stealthMode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeHandle(raw: String): String {
        val cleaned = raw.lowercase().replace(Regex("[^a-z0-9_]"), "_").replace(Regex("_+"), "_").trim('_')
        return if (cleaned.length >= 3) cleaned.take(32) else "elo_zino"
    }
}
