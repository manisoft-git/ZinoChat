package com.example.data

import android.content.Context
import com.example.R
import com.example.crypto.ElzinoCryptoManager
import com.example.crypto.IdentityKeyBundle
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.crypto.SecretKey
import kotlin.math.abs

class ElzinoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    suspend fun ensureUserBootstrap(
        user: FirebaseUser,
        keys: IdentityKeyBundle,
        cryptoManager: ElzinoCryptoManager,
    ): Result<DirectoryProfile> {
        val uid = user.uid
        var currentPath = "users/$uid"
        return try {
            val authUid = requireUserId()
            check(authUid == uid) { "Authenticated user mismatch during bootstrap." }

            val userRef = db.collection("users").document(uid)
            val existingUserDoc = userRef.get().await()
            if (!existingUserDoc.exists()) {
                val userPayload = mapOf(
                    "userId" to uid,
                    "email" to user.email?.take(254),
                    "dataSaverEnabled" to false,
                    "readReceiptsEnabled" to true,
                    "pinnedChatIds" to emptyList<String>(),
                    "mutedChatIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(userPayload).await()
            }

            currentPath = "directory/$uid"
            val dirRef = db.collection("directory").document(uid)
            val existingDirDoc = dirRef.get().await()
            val cleanName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "Elo Zino User").take(60)
            val defaultHandle = buildDefaultHandle(cleanName, uid)
            val avatarColor = (abs(uid.hashCode()) % 8).toLong()

            val activeProfile: DirectoryProfile = if (!existingDirDoc.exists()) {
                val dirPayload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "handle" to defaultHandle,
                    "statusBio" to "Protected by Elzino E2EE • Mani\$oft",
                    "avatarColor" to avatarColor,
                    "publicKey" to keys.publicKeyBase64,
                    "keyFingerprint" to keys.fingerprint,
                    "discoverable" to true,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                dirRef.set(dirPayload).await()
                DirectoryProfile(
                    id = uid,
                    userId = uid,
                    displayName = cleanName,
                    handle = defaultHandle,
                    statusBio = "Protected by Elzino E2EE • Mani\$oft",
                    avatarColor = avatarColor,
                    publicKey = keys.publicKeyBase64,
                    keyFingerprint = keys.fingerprint,
                    discoverable = true,
                    online = true,
                )
            } else {
                val existing = existingDirDoc.toObject(
                    DirectoryProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                dirRef.update(
                    mapOf(
                        "publicKey" to keys.publicKeyBase64,
                        "keyFingerprint" to keys.fingerprint,
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                (existing ?: DirectoryProfile(id = uid, userId = uid, displayName = cleanName, handle = defaultHandle))
                    .copy(
                        publicKey = keys.publicKeyBase64,
                        keyFingerprint = keys.fingerprint,
                        online = true,
                    )
            }

            // Ensure personal E2EE Vault chat exists
            val vaultChatId = buildVaultChatId(uid)
            currentPath = "chats/$vaultChatId"
            val vaultRef = db.collection("chats").document(vaultChatId)
            val existingVault = vaultRef.get().await()
            if (!existingVault.exists()) {
                val sessionKey = cryptoManager.deriveSessionKey(
                    keys.keyPair.private,
                    keys.publicKeyBase64,
                    vaultChatId
                )
                val welcomePlaintext = "Welcome to your Elzino Vault — powered by Mani\$oft. Send encrypted text, photos, voice notes, and files here."
                val encryptedWelcome = sessionKey?.let { cryptoManager.encryptText(welcomePlaintext, it) }

                val vaultPayload = mapOf(
                    "participantUids" to listOf(uid),
                    "creatorUid" to uid,
                    "peerUid" to uid,
                    "creatorName" to activeProfile.displayName,
                    "peerName" to "Elo Zino Vault",
                    "creatorPublicKey" to keys.publicKeyBase64,
                    "peerPublicKey" to keys.publicKeyBase64,
                    "chatType" to "vault",
                    "disappearingSeconds" to 0L,
                    "lastCiphertext" to (encryptedWelcome?.ciphertextBase64 ?: ""),
                    "lastIv" to (encryptedWelcome?.ivBase64 ?: ""),
                    "lastMessageType" to if (encryptedWelcome != null) "text" else "none",
                    "lastSenderUid" to if (encryptedWelcome != null) uid else "",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                vaultRef.set(vaultPayload).await()

                if (encryptedWelcome != null) {
                    val welcomeMsgRef = vaultRef.collection("messages").document()
                    currentPath = welcomeMsgRef.path
                    welcomeMsgRef.set(
                        mapOf(
                            "chatId" to vaultChatId,
                            "senderUid" to uid,
                            "senderName" to "Elzino Vault",
                            "participantUids" to listOf(uid),
                            "messageType" to "text",
                            "ciphertext" to encryptedWelcome.ciphertextBase64,
                            "iv" to encryptedWelcome.ivBase64,
                            "senderPublicKey" to keys.publicKeyBase64,
                            "readBy" to listOf(uid),
                            "deleted" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } else {
                val currentKey = existingVault.getString("creatorPublicKey")
                if (currentKey != keys.publicKeyBase64) {
                    vaultRef.update(
                        mapOf(
                            "creatorPublicKey" to keys.publicKeyBase64,
                            "peerPublicKey" to keys.publicKeyBase64,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            Result.success(activeProfile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logScopedStreamError(error, OperationType.GET, path, uid); throw error }
        )
    }

    fun observeStarredMessages(userId: String): Flow<List<StarredMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/starred"
        emitAll(
            db.collection("users").document(uid).collection("starred")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StarredMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logScopedStreamError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeOwnDirectory(userId: String): Flow<DirectoryProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "directory/$uid"
        emitAll(
            db.collection("directory").document(uid)
                .snapshots()
                .map { it.toObject(DirectoryProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logScopedStreamError(error, OperationType.GET, path, uid); throw error }
        )
    }

    fun observeDiscoverableDirectory(currentUserId: String): Flow<List<DirectoryProfile>> = flow {
        val uid = requireUserId()
        check(uid == currentUserId)
        val path = "directory"
        emitAll(
            db.collection("directory")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DirectoryProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error -> logScopedStreamError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeChats(currentUserId: String): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        check(uid == currentUserId)
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logScopedStreamError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeMessages(chatId: String, currentUserId: String): Flow<List<EncryptedMessageWithMeta>> = flow {
        val uid = requireUserId()
        check(uid == currentUserId)
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val msg = doc.toObject(EncryptedMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: return@mapNotNull null
                        EncryptedMessageWithMeta(
                            message = msg,
                            pendingSync = doc.metadata.hasPendingWrites(),
                        )
                    }.sortedBy { it.message.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logScopedStreamError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    suspend fun startOrGetDirectChat(
        myProfile: DirectoryProfile,
        peerProfile: DirectoryProfile,
    ): Result<ChatThread> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            if (peerProfile.userId == uid) {
                val vaultId = buildVaultChatId(uid)
                path = "chats/$vaultId"
                val snap = db.collection("chats").document(vaultId).get().await()
                val vault = snap.toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: error("Vault chat not initialized yet.")
                return Result.success(vault)
            }

            val chatId = buildDirectChatId(uid, peerProfile.userId)
            path = "chats/$chatId"
            val chatRef = db.collection("chats").document(chatId)
            val existingSnap = chatRef.get().await()
            if (existingSnap.exists()) {
                val existing = existingSnap.toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: error("Unable to read existing chat")
                val cName = if (existing.creatorUid == uid) myProfile.displayName else peerProfile.displayName
                val pName = if (existing.peerUid == uid) myProfile.displayName else peerProfile.displayName
                val cKey = if (existing.creatorUid == uid) myProfile.publicKey else peerProfile.publicKey
                val pKey = if (existing.peerUid == uid) myProfile.publicKey else peerProfile.publicKey
                if (existing.creatorPublicKey != cKey || existing.peerPublicKey != pKey || existing.creatorName != cName || existing.peerName != pName) {
                    chatRef.update(
                        mapOf(
                            "creatorName" to cName.take(60),
                            "peerName" to pName.take(60),
                            "creatorPublicKey" to cKey,
                            "peerPublicKey" to pKey,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                Result.success(existing.copy(creatorName = cName, peerName = pName, creatorPublicKey = cKey, peerPublicKey = pKey))
            } else {
                val participants = listOf(uid, peerProfile.userId)
                chatRef.set(
                    mapOf(
                        "participantUids" to participants,
                        "creatorUid" to uid,
                        "peerUid" to peerProfile.userId,
                        "creatorName" to myProfile.displayName.take(60),
                        "peerName" to peerProfile.displayName.take(60),
                        "creatorPublicKey" to myProfile.publicKey,
                        "peerPublicKey" to peerProfile.publicKey,
                        "chatType" to "direct",
                        "disappearingSeconds" to 0L,
                        "lastCiphertext" to "",
                        "lastIv" to "",
                        "lastMessageType" to "none",
                        "lastSenderUid" to "",
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(
                    ChatThread(
                        id = chatId,
                        participantUids = participants,
                        creatorUid = uid,
                        peerUid = peerProfile.userId,
                        creatorName = myProfile.displayName.take(60),
                        peerName = peerProfile.displayName.take(60),
                        creatorPublicKey = myProfile.publicKey,
                        peerPublicKey = peerProfile.publicKey,
                        chatType = "direct",
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Creates an end-to-end encrypted Group Chat by generating a fresh AES-256 group key
     * and wrapping it via ECDH P-256 individually for each member.
     */
    suspend fun createGroupChat(
        groupName: String,
        groupColor: Int,
        myProfile: DirectoryProfile,
        selectedMembers: List<DirectoryProfile>,
        keys: IdentityKeyBundle,
        cryptoManager: ElzinoCryptoManager,
    ): Result<ChatThread> {
        val cleanGroupName = groupName.trim().take(60)
        if (cleanGroupName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Group name cannot be empty."))
        }
        val chatId = "grp_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            val allMembers = (listOf(myProfile) + selectedMembers)
                .distinctBy { it.userId }
                .take(20)
            val participantUids = allMembers.map { it.userId }

            val groupAesKey = cryptoManager.generateGroupSessionKey()
            val wrappedKeys = mutableMapOf<String, String>()
            for (member in allMembers) {
                val wrapped = cryptoManager.wrapGroupKeyForPeer(
                    groupKey = groupAesKey,
                    myPrivateKey = keys.keyPair.private,
                    peerPublicKeyBase64 = member.publicKey,
                    chatId = chatId,
                )
                if (wrapped != null) {
                    wrappedKeys[member.userId] = wrapped
                }
            }

            val introText = "${myProfile.displayName} created encrypted group \"$cleanGroupName\""
            val encryptedIntro = cryptoManager.encryptText(introText, groupAesKey)

            val chatRef = db.collection("chats").document(chatId)
            val payload = mapOf(
                "participantUids" to participantUids,
                "creatorUid" to uid,
                "peerUid" to uid,
                "creatorName" to myProfile.displayName.take(60),
                "peerName" to cleanGroupName,
                "creatorPublicKey" to myProfile.publicKey,
                "peerPublicKey" to myProfile.publicKey,
                "chatType" to "group",
                "groupName" to cleanGroupName,
                "groupColor" to groupColor.coerceIn(0, 7).toLong(),
                "encryptedGroupKeys" to wrappedKeys,
                "disappearingSeconds" to 0L,
                "lastCiphertext" to encryptedIntro.ciphertextBase64,
                "lastIv" to encryptedIntro.ivBase64,
                "lastMessageType" to "text",
                "lastSenderUid" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            chatRef.set(payload).await()

            // Post encrypted creation banner message
            chatRef.collection("messages").document().set(
                mapOf(
                    "chatId" to chatId,
                    "senderUid" to uid,
                    "senderName" to myProfile.displayName.take(60),
                    "participantUids" to participantUids,
                    "messageType" to "text",
                    "ciphertext" to encryptedIntro.ciphertextBase64,
                    "iv" to encryptedIntro.ivBase64,
                    "senderPublicKey" to myProfile.publicKey,
                    "readBy" to listOf(uid),
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(
                ChatThread(
                    id = chatId,
                    participantUids = participantUids,
                    creatorUid = uid,
                    peerUid = uid,
                    creatorName = myProfile.displayName.take(60),
                    peerName = cleanGroupName,
                    creatorPublicKey = myProfile.publicKey,
                    peerPublicKey = myProfile.publicKey,
                    chatType = "group",
                    groupName = cleanGroupName,
                    groupColor = groupColor.toLong(),
                    encryptedGroupKeys = wrappedKeys,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendEncryptedText(
        chat: ChatThread,
        myProfile: DirectoryProfile,
        plaintext: String,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
        replyTo: ReplyContext? = null,
        forwarded: Boolean = false,
    ): Result<Unit> {
        val trimmed = plaintext.trim()
        if (trimmed.isEmpty() || trimmed.length > 3500) {
            return Result.failure(IllegalArgumentException("Message must be 1 to 3,500 characters."))
        }
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val encrypted = cryptoManager.encryptText(trimmed, sessionKey)
            val previewEncrypted = cryptoManager.encryptText(trimmed.take(120), sessionKey)
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(180), sessionKey) }

            val chatRef = db.collection("chats").document(chat.id)
            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path

            val msgPayload = buildMap<String, Any> {
                put("chatId", chat.id)
                put("senderUid", uid)
                put("senderName", myProfile.displayName.take(60))
                put("participantUids", chat.participantUids)
                put("messageType", "text")
                put("ciphertext", encrypted.ciphertextBase64)
                put("iv", encrypted.ivBase64)
                if (replyTo != null && replyEncrypted != null) {
                    put("replyToId", replyTo.messageId.take(128))
                    put("replyToSender", replyTo.senderName.take(60))
                    put("replyToCiphertext", replyEncrypted.ciphertextBase64)
                    put("replyToIv", replyEncrypted.ivBase64)
                }
                if (forwarded) put("forwarded", true)
                put("senderPublicKey", myProfile.publicKey)
                put("readBy", listOf(uid))
                put("deleted", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastCiphertext" to previewEncrypted.ciphertextBase64,
                    "lastIv" to previewEncrypted.ivBase64,
                    "lastMessageType" to "text",
                    "lastSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUid" to "",
                    "typingName" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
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
        myProfile: DirectoryProfile,
        media: PreparedMedia,
        caption: String,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
        replyTo: ReplyContext? = null,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(500)
            val encryptedCaption = cryptoManager.encryptText(cleanCaption, sessionKey)
            val encryptedMedia = cryptoManager.encryptBytes(media.jpegBytes, sessionKey)
            if (encryptedMedia.ciphertextBase64.length > 440_000) {
                return Result.failure(IllegalArgumentException("Image is too large even after compression."))
            }
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(180), sessionKey) }
            val previewLabel = if (cleanCaption.isNotEmpty()) "Photo: ${cleanCaption.take(80)}" else "Encrypted photo"
            val encryptedPreview = cryptoManager.encryptText(previewLabel, sessionKey)

            val chatRef = db.collection("chats").document(chat.id)
            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path

            val msgPayload = buildMap<String, Any> {
                put("chatId", chat.id)
                put("senderUid", uid)
                put("senderName", myProfile.displayName.take(60))
                put("participantUids", chat.participantUids)
                put("messageType", "image")
                put("ciphertext", encryptedCaption.ciphertextBase64)
                put("iv", encryptedCaption.ivBase64)
                put("mediaCiphertext", encryptedMedia.ciphertextBase64)
                put("mediaIv", encryptedMedia.ivBase64)
                put("mediaWidth", media.width.toLong())
                put("mediaHeight", media.height.toLong())
                put("mediaMimeType", "image/jpeg")
                if (replyTo != null && replyEncrypted != null) {
                    put("replyToId", replyTo.messageId.take(128))
                    put("replyToSender", replyTo.senderName.take(60))
                    put("replyToCiphertext", replyEncrypted.ciphertextBase64)
                    put("replyToIv", replyEncrypted.ivBase64)
                }
                put("senderPublicKey", myProfile.publicKey)
                put("readBy", listOf(uid))
                put("deleted", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastCiphertext" to encryptedPreview.ciphertextBase64,
                    "lastIv" to encryptedPreview.ivBase64,
                    "lastMessageType" to "image",
                    "lastSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUid" to "",
                    "typingName" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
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
        myProfile: DirectoryProfile,
        voiceNote: RecordedVoiceNote,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
        replyTo: ReplyContext? = null,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val label = "Voice note (${voiceNote.durationSec}s)"
            val encryptedLabel = cryptoManager.encryptText(label, sessionKey)
            val encryptedAudio = cryptoManager.encryptBytes(voiceNote.audioBytes, sessionKey)
            if (encryptedAudio.ciphertextBase64.length > 440_000) {
                return Result.failure(IllegalArgumentException("Voice note exceeds encrypted size limit."))
            }
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(180), sessionKey) }

            val chatRef = db.collection("chats").document(chat.id)
            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path

            val msgPayload = buildMap<String, Any> {
                put("chatId", chat.id)
                put("senderUid", uid)
                put("senderName", myProfile.displayName.take(60))
                put("participantUids", chat.participantUids)
                put("messageType", "audio")
                put("ciphertext", encryptedLabel.ciphertextBase64)
                put("iv", encryptedLabel.ivBase64)
                put("mediaCiphertext", encryptedAudio.ciphertextBase64)
                put("mediaIv", encryptedAudio.ivBase64)
                put("mediaMimeType", "audio/mp4")
                put("mediaDurationSec", voiceNote.durationSec.toLong())
                if (replyTo != null && replyEncrypted != null) {
                    put("replyToId", replyTo.messageId.take(128))
                    put("replyToSender", replyTo.senderName.take(60))
                    put("replyToCiphertext", replyEncrypted.ciphertextBase64)
                    put("replyToIv", replyEncrypted.ivBase64)
                }
                put("senderPublicKey", myProfile.publicKey)
                put("readBy", listOf(uid))
                put("deleted", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastCiphertext" to encryptedLabel.ciphertextBase64,
                    "lastIv" to encryptedLabel.ivBase64,
                    "lastMessageType" to "audio",
                    "lastSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUid" to "",
                    "typingName" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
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
        myProfile: DirectoryProfile,
        document: PreparedDocument,
        sessionKey: SecretKey,
        cryptoManager: ElzinoCryptoManager,
        replyTo: ReplyContext? = null,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val label = "File: ${document.fileName}"
            val encryptedLabel = cryptoManager.encryptText(label.take(200), sessionKey)
            val encryptedFile = cryptoManager.encryptBytes(document.bytes, sessionKey)
            if (encryptedFile.ciphertextBase64.length > 440_000) {
                return Result.failure(IllegalArgumentException("File exceeds encrypted transfer size limit."))
            }
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(180), sessionKey) }

            val chatRef = db.collection("chats").document(chat.id)
            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path

            val msgPayload = buildMap<String, Any> {
                put("chatId", chat.id)
                put("senderUid", uid)
                put("senderName", myProfile.displayName.take(60))
                put("participantUids", chat.participantUids)
                put("messageType", "file")
                put("ciphertext", encryptedLabel.ciphertextBase64)
                put("iv", encryptedLabel.ivBase64)
                put("mediaCiphertext", encryptedFile.ciphertextBase64)
                put("mediaIv", encryptedFile.ivBase64)
                put("mediaMimeType", document.mimeType.take(100))
                put("mediaFileName", document.fileName.take(120))
                if (replyTo != null && replyEncrypted != null) {
                    put("replyToId", replyTo.messageId.take(128))
                    put("replyToSender", replyTo.senderName.take(60))
                    put("replyToCiphertext", replyEncrypted.ciphertextBase64)
                    put("replyToIv", replyEncrypted.ivBase64)
                }
                put("senderPublicKey", myProfile.publicKey)
                put("readBy", listOf(uid))
                put("deleted", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastCiphertext" to encryptedLabel.ciphertextBase64,
                    "lastIv" to encryptedLabel.ivBase64,
                    "lastMessageType" to "file",
                    "lastSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUid" to "",
                    "typingName" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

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
            if (updated[uid] == emoji) {
                updated.remove(uid)
            } else {
                updated[uid] = emoji
            }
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
        cryptoManager: ElzinoCryptoManager,
    ): Result<Unit> {
        val trimmed = newPlaintext.trim()
        if (trimmed.isEmpty() || trimmed.length > 3500) {
            return Result.failure(IllegalArgumentException("Edited text must be 1 to 3,500 characters."))
        }
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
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

    suspend fun setTypingStatus(chatId: String, displayName: String, isTyping: Boolean): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "typingUid" to if (isTyping) uid else "",
                    "typingName" to if (isTyping) displayName.take(60) else "",
                    "typingAt" to FieldValue.serverTimestamp(),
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

    suspend fun setDisappearingTimer(chatId: String, seconds: Long): Result<Unit> {
        val allowed = if (seconds in listOf(0L, 86_400L, 604_800L)) seconds else 0L
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "disappearingSeconds" to allowed,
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

    suspend fun togglePinChat(chatId: String, currentlyPinned: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "pinnedChatIds" to if (currentlyPinned) FieldValue.arrayRemove(chatId) else FieldValue.arrayUnion(chatId),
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

    suspend fun toggleMuteChat(chatId: String, currentlyMuted: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "mutedChatIds" to if (currentlyMuted) FieldValue.arrayRemove(chatId) else FieldValue.arrayUnion(chatId),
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

    suspend fun starMessage(
        messageId: String,
        chatId: String,
        chatTitle: String,
        senderName: String,
        messageType: String,
        preview: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/starred/$messageId"
            db.collection("users").document(uid)
                .collection("starred").document(messageId)
                .set(
                    mapOf(
                        "chatId" to chatId.take(128),
                        "chatTitle" to chatTitle.take(60),
                        "senderName" to senderName.take(60),
                        "messageType" to messageType,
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
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/starred/$starId"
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

    suspend fun markMessagesRead(chatId: String, messageIds: List<String>): Result<Unit> {
        if (messageIds.isEmpty()) return Result.success(Unit)
        val path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val messagesRef = db.collection("chats").document(chatId).collection("messages")
            messageIds.take(25).forEach { msgId ->
                batch.update(
                    messagesRef.document(msgId),
                    mapOf(
                        "readBy" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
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
                        "mediaCiphertext" to "",
                        "mediaIv" to "",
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

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        statusBio: String,
        avatarColor: Int,
        discoverable: Boolean,
    ): Result<Unit> {
        val cleanName = displayName.trim().take(60)
        val cleanHandle = sanitizeHandle(handle)
        val cleanBio = statusBio.trim().take(140)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        if (cleanHandle.length < 3) return Result.failure(IllegalArgumentException("Handle must be at least 3 characters."))
        var path = "directory"
        return try {
            val uid = requireUserId()
            path = "directory/$uid"
            db.collection("directory").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "statusBio" to cleanBio,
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
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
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

    suspend fun setPresence(online: Boolean): Result<Unit> {
        var path = "directory"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            path = "directory/$uid"
            db.collection("directory").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeen" to FieldValue.serverTimestamp(),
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

    private fun logScopedStreamError(error: Throwable, operationType: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        fun buildVaultChatId(uid: String): String = "vault_${uid.take(60)}"

        fun buildDirectChatId(uidA: String, uidB: String): String {
            val sorted = listOf(uidA, uidB).sorted()
            return "dm_${sorted[0].take(50)}_${sorted[1].take(50)}"
        }

        fun sanitizeHandle(raw: String): String {
            return raw.lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .take(32)
        }

        fun buildDefaultHandle(displayName: String, uid: String): String {
            val base = sanitizeHandle(displayName).take(16).ifEmpty { "elzino" }
            val suffix = uid.lowercase().replace(Regex("[^a-z0-9]"), "").take(4).ifEmpty { "0001" }
            val candidate = "${base}_${suffix}".take(32)
            return if (candidate.length >= 3) candidate else "elzino_$suffix"
        }
    }
}
