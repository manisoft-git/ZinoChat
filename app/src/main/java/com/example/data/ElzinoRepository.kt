package com.example.data

import android.content.Context
import android.util.Base64
import android.util.Log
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
import com.google.firebase.firestore.Query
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
                .map { snap ->
                    snap.toObject(DirectoryProfile::class.java, ServerTimestampBehavior.ESTIMATE)?.let { profile ->
                        profile.copy(statusBio = sanitizeLegacyBrandText(profile.statusBio))
                    }
                }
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
                        .map { it.copy(statusBio = sanitizeLegacyBrandText(it.statusBio)) }
                        .sortedBy { it.displayName.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAllDirectoryForAdmin(uid: String): Flow<List<DirectoryProfile>> = flow {
        val path = "directory"
        emitAll(
            db.collection("directory")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectoryProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                        .map { it.copy(statusBio = sanitizeLegacyBrandText(it.statusBio)) }
                        .sortedWith(
                            compareByDescending<DirectoryProfile> { it.online }
                                .thenBy { it.displayName.lowercase() }
                        )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeReports(uid: String, isAdmin: Boolean): Flow<List<UserReport>> = flow {
        val path = "reports"
        val query = if (isAdmin) {
            db.collection("reports")
        } else {
            db.collection("reports").whereEqualTo("reporterUid", uid)
        }
        emitAll(
            query
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserReport::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<UserReport> { if (it.status == "open") 0 else 1 }
                                .thenByDescending { it.createdAtMs }
                        )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observePlatformConfig(uid: String): Flow<PlatformConfig> = flow {
        val path = "platform_config/global"
        emitAll(
            db.collection("platform_config").document("global")
                .snapshots()
                .map { snap ->
                    snap.toObject(PlatformConfig::class.java, ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformConfig()
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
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

    fun observeAllGroupsForAdmin(uid: String, isAdmin: Boolean): Flow<List<ChatThread>> {
        if (!isAdmin) return kotlinx.coroutines.flow.flowOf(emptyList())
        return flow {
            val path = "chats"
            emitAll(
                db.collection("chats")
                    .whereEqualTo("chatType", "group")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(ChatThread::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.lastMessageAtMs }
                    }
                    .logFirestoreErrors(uid, OperationType.LIST, path)
            )
        }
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

    fun observeAllCallsForAdmin(uid: String, isAdmin: Boolean): Flow<List<CallSession>> {
        if (!isAdmin) return kotlinx.coroutines.flow.flowOf(emptyList())
        return flow {
            val path = "calls"
            emitAll(
                db.collection("calls")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(CallSession::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAtMs }
                            .take(100)
                    }
                    .logFirestoreErrors(uid, OperationType.LIST, path)
            )
        }
    }

    fun observeCallMedia(callId: String, uid: String): Flow<List<CallMediaPacket>> = flow {
        val path = "calls/$callId/media"
        emitAll(
            db.collection("calls").document(callId).collection("media")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallMediaPacket::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAdminAuditLogs(uid: String, isAdmin: Boolean): Flow<List<AdminAuditEvent>> {
        if (!isAdmin) return kotlinx.coroutines.flow.flowOf(emptyList())
        return flow {
            val path = "admin_audit_logs"
            emitAll(
                db.collection("admin_audit_logs")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(100)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(AdminAuditEvent::class.java, ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAtMs }
                    }
                    .logFirestoreErrors(uid, OperationType.LIST, path)
            )
        }
    }

    suspend fun fetchRecentMessagesForChat(
        chatId: String,
        limitCount: Long = 30L,
    ): List<EncryptedMessage> {
        return try {
            requireUserId()
            val snap = db.collection("chats").document(chatId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .get()
                .await()
            snap.toObjects(EncryptedMessage::class.java, ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ElziRepository", "Search fetch skipped for chat $chatId: ${e.localizedMessage}")
            emptyList()
        }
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
                val existingBio = dirSnap.getString("statusBio").orEmpty()
                val migratedBio = sanitizeLegacyBrandText(existingBio)
                val existingHandle = dirSnap.getString("handle").orEmpty()
                val updates = mutableMapOf<String, Any>(
                    "publicKey" to activeKeys.publicKeyBase64,
                    "keyFingerprint" to activeKeys.fingerprint,
                    "online" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (migratedBio != existingBio) {
                    updates["statusBio"] = migratedBio.take(140)
                }
                if (existingHandle.equals("elo_zino", ignoreCase = true)) {
                    updates["handle"] = sanitizeHandle(email?.substringBefore("@") ?: rawName)
                }
                dirRef.update(updates).await()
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
                "groupDescription" to "",
                "adminUids" to listOf(uid),
                "adminOnlyPosting" to false,
                "groupSlowModeSeconds" to 0L,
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
                    groupDescription = "",
                    adminUids = listOf(uid),
                    adminOnlyPosting = false,
                    groupSlowModeSeconds = 0L,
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

    suspend fun updateGroupSettings(
        chatId: String,
        groupName: String,
        groupColor: Int,
        groupDescription: String,
        adminOnlyPosting: Boolean,
        groupSlowModeSeconds: Long,
    ): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            val cleanName = groupName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Group name cannot be empty" }
            val safeSlowMode = if (groupSlowModeSeconds in listOf(0L, 5L, 15L, 30L, 60L)) groupSlowModeSeconds else 0L
            db.collection("chats").document(chatId).update(
                mapOf(
                    "groupName" to cleanName,
                    "peerName" to cleanName,
                    "groupColor" to groupColor.coerceIn(0, 7).toLong(),
                    "groupDescription" to groupDescription.trim().take(300),
                    "adminOnlyPosting" to adminOnlyPosting,
                    "groupSlowModeSeconds" to safeSlowMode,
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

    suspend fun updateGroupGovernanceQuick(
        chatId: String,
        adminOnlyPosting: Boolean? = null,
        groupSlowModeSeconds: Long? = null,
    ): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (adminOnlyPosting != null) {
                updates["adminOnlyPosting"] = adminOnlyPosting
            }
            if (groupSlowModeSeconds != null) {
                val safeSlowMode = if (groupSlowModeSeconds in listOf(0L, 5L, 15L, 30L, 60L)) groupSlowModeSeconds else 0L
                updates["groupSlowModeSeconds"] = safeSlowMode
            }
            db.collection("chats").document(chatId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupMembersAndAdmins(
        chatId: String,
        participantUids: List<String>,
        adminUids: List<String>,
    ): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            val cleanParticipants = participantUids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20)
            require(cleanParticipants.isNotEmpty()) { "Group must have at least one member" }
            val cleanAdmins = adminUids
                .map { it.trim() }
                .filter { it in cleanParticipants }
                .distinct()
                .ifEmpty { listOf(cleanParticipants.first()) }
            db.collection("chats").document(chatId).update(
                mapOf(
                    "participantUids" to cleanParticipants,
                    "adminUids" to cleanAdmins,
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

    suspend fun leaveGroupChat(chat: ChatThread): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val uid = requireUserId()
            val remaining = chat.participantUids.filterNot { it == uid }
            if (remaining.isEmpty()) {
                db.collection("chats").document(chat.id).delete().await()
            } else {
                val nextAdmins = chat.effectiveAdminUids
                    .filter { it in remaining }
                    .ifEmpty { listOf(remaining.first()) }
                db.collection("chats").document(chat.id).update(
                    mapOf(
                        "participantUids" to remaining,
                        "adminUids" to nextAdmins,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGroupChat(chatId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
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
        clientMessageId: String? = null,
    ): Result<Unit> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val trimmed = plaintext.trim()
            require(trimmed.isNotEmpty()) { "Message cannot be empty" }
            val encrypted = cryptoManager.encryptText(trimmed, sessionKey)
            val replyEncrypted = replyTo?.let { cryptoManager.encryptText(it.snippet.take(160), sessionKey) }

            val msgId = clientMessageId?.takeIf { it.isNotBlank() }
                ?: "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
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

    suspend fun playTicTacToeMove(
        chatId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        cellIndex: Int,
        symbol: String,
    ): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId()
            if (cellIndex !in 0..8) return Result.success(Unit)
            val key = ElziMessageFormatter.ticTacToeCellKey(cellIndex)
            if (currentReactions.containsKey(key)) return Result.success(Unit)
            val updated = currentReactions.toMutableMap()
            updated[key] = "$symbol:$uid"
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

    // --- VOICE & VIDEO CALLS + E2EE REAL-TIME MEDIA RELAY ---

    suspend fun startCall(
        callerName: String,
        calleeUid: String,
        calleeName: String,
        callType: String,
    ): Result<String> {
        var path = "calls"
        return try {
            val uid = requireUserId()
            require(calleeUid.isNotBlank() && calleeUid != uid) { "Select another Elzi user to place a call." }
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

    suspend fun upgradeCallToVideo(callId: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "callType" to "video",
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

    suspend fun publishCallMediaPacket(
        callId: String,
        slotId: String,
        participantUids: List<String>,
        mediaKind: String,
        seq: Long,
        ciphertext: String,
        iv: String,
        audioLevel: Double? = null,
        muted: Boolean? = null,
        cameraOn: Boolean? = null,
        reaction: String? = null,
    ): Result<Unit> {
        val path = "calls/$callId/media/$slotId"
        return try {
            val uid = requireUserId()
            if (ciphertext.length > 120_000 || iv.length > 128) {
                return Result.failure(IllegalArgumentException("Call media packet too large"))
            }
            val payload = mutableMapOf<String, Any>(
                "callId" to callId,
                "senderUid" to uid,
                "participantUids" to participantUids.take(2),
                "mediaKind" to mediaKind,
                "seq" to seq.coerceIn(0L, 1_000_000_000L),
                "ciphertext" to ciphertext,
                "iv" to iv,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (audioLevel != null) payload["audioLevel"] = audioLevel.coerceIn(0.0, 1.0)
            if (muted != null) payload["muted"] = muted
            if (cameraOn != null) payload["cameraOn"] = cameraOn
            if (!reaction.isNullOrBlank()) payload["reaction"] = reaction.take(16)
            db.collection("calls").document(callId)
                .collection("media").document(slotId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silently ignore post-hangup race writes without spamming error logs
            Log.d("ElziRepository", "Call media packet skipped ($slotId): ${e.localizedMessage}")
            Result.failure(e)
        }
    }

    suspend fun adminForceEndCall(callId: String, durationSec: Int = 0): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to "ended",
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

    // --- USER REPORTS & MANI$OFT ADMIN COMMAND OPERATIONS ---

    suspend fun submitUserReport(
        reporter: DirectoryProfile,
        reportedUid: String,
        reportedName: String,
        chatId: String?,
        reason: String,
        details: String,
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(80).ifBlank { "Safety Concern" }
            val cleanDetails = details.trim().take(600)
            val id = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "reports/$id"
            val payload = mutableMapOf<String, Any>(
                "reporterUid" to uid,
                "reporterName" to reporter.displayName.trim().take(60).ifBlank { "Elzi User" },
                "reportedUid" to reportedUid.trim().take(128),
                "reportedName" to reportedName.trim().take(60).ifBlank { "User" },
                "reason" to cleanReason,
                "details" to cleanDetails,
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!chatId.isNullOrBlank()) {
                payload["chatId"] = chatId.take(128)
            }
            db.collection("reports").document(id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(
        reportId: String,
        status: String,
        adminNote: String?,
    ): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            val safeStatus = if (status in listOf("open", "resolved", "dismissed")) status else "resolved"
            val updates = mutableMapOf<String, Any>(
                "status" to safeStatus,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!adminNote.isNullOrBlank()) {
                updates["adminNote"] = adminNote.trim().take(300)
            }
            db.collection("reports").document(reportId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReport(reportId: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteUser(targetUserId: String): Result<Unit> {
        var path = "directory/$targetUserId"
        return try {
            val uid = requireUserId()
            require(targetUserId != uid) { "You cannot delete your own owner account from the panel." }
            db.collection("directory").document(targetUserId).delete().await()
            path = "users/$targetUserId"
            runCatching {
                db.collection("users").document(targetUserId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserDiscoverable(
        targetUserId: String,
        discoverable: Boolean,
        statusBio: String,
    ): Result<Unit> {
        val path = "directory/$targetUserId"
        return try {
            requireUserId()
            db.collection("directory").document(targetUserId).update(
                mapOf(
                    "discoverable" to discoverable,
                    "statusBio" to statusBio.trim().take(140),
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

    suspend fun adminDeleteStatus(statusId: String): Result<Unit> {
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

    suspend fun sendOfficialAdminMessage(
        adminProfile: DirectoryProfile,
        targetProfile: DirectoryProfile,
        plaintext: String,
        cryptoManager: ElziCryptoManager,
    ): Result<ChatThread> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val cleanText = plaintext.trim()
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            val isSelf = targetProfile.userId == uid
            val chatId = if (isSelf) {
                "vault_$uid"
            } else {
                "dm_${uid}_official_${targetProfile.userId}"
            }
            path = "chats/$chatId"
            val docRef = db.collection("chats").document(chatId)
            val snap = docRef.get().await()
            val participants = if (isSelf) listOf(uid) else listOf(uid, targetProfile.userId)
            val thread = if (snap.exists()) {
                snap.toObject(ChatThread::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: ChatThread(
                        id = chatId,
                        participantUids = participants,
                        creatorUid = uid,
                        peerUid = targetProfile.userId,
                        creatorName = OFFICIAL_ADMIN_SENDER,
                        peerName = targetProfile.displayName,
                        creatorPublicKey = adminProfile.publicKey,
                        peerPublicKey = targetProfile.publicKey,
                        chatType = if (isSelf) "vault" else "direct",
                    )
            } else {
                val payload = mapOf(
                    "participantUids" to participants,
                    "creatorUid" to uid,
                    "peerUid" to targetProfile.userId,
                    "creatorName" to OFFICIAL_ADMIN_SENDER,
                    "peerName" to targetProfile.displayName.take(60).ifBlank { "Elzi User" },
                    "creatorPublicKey" to adminProfile.publicKey,
                    "peerPublicKey" to targetProfile.publicKey.ifBlank { adminProfile.publicKey },
                    "chatType" to if (isSelf) "vault" else "direct",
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
                ChatThread(
                    id = chatId,
                    participantUids = participants,
                    creatorUid = uid,
                    peerUid = targetProfile.userId,
                    creatorName = OFFICIAL_ADMIN_SENDER,
                    peerName = targetProfile.displayName,
                    creatorPublicKey = adminProfile.publicKey,
                    peerPublicKey = targetProfile.publicKey.ifBlank { adminProfile.publicKey },
                    chatType = if (isSelf) "vault" else "direct",
                )
            }

            val sessionKey = cryptoManager.deriveChatSessionKey(thread.id, thread.participantUids)
            val encrypted = cryptoManager.encryptText(cleanText, sessionKey)
                ?: return Result.failure(IllegalStateException("Encryption failed"))
            val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "chats/${thread.id}/messages/$msgId"

            val msgPayload = mapOf(
                "chatId" to thread.id,
                "senderUid" to uid,
                "senderName" to OFFICIAL_ADMIN_SENDER,
                "participantUids" to thread.participantUids,
                "messageType" to "text",
                "ciphertext" to encrypted.ciphertextBase64,
                "iv" to encrypted.ivBase64,
                "edited" to false,
                "forwarded" to false,
                "senderPublicKey" to adminProfile.publicKey,
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.collection("messages").document(msgId).set(msgPayload).await()

            path = "chats/${thread.id}"
            docRef.update(
                mapOf(
                    "lastCiphertext" to encrypted.ciphertextBase64,
                    "lastIv" to encrypted.ivBase64,
                    "lastMessageType" to "text",
                    "lastSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUid" to null,
                    "typingName" to null,
                    "typingAt" to null,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(thread)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun postOfficialAdminStatus(
        text: String,
        bgColorIndex: Int,
    ): Result<Unit> {
        var path = "statuses"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(400)
            require(cleanText.isNotEmpty()) { "Status announcement cannot be empty" }
            val id = "st_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            path = "statuses/$id"
            db.collection("statuses").document(id).set(
                mapOf(
                    "userId" to uid,
                    "authorName" to OFFICIAL_ADMIN_SENDER,
                    "authorColor" to 3L,
                    "statusType" to "text",
                    "text" to cleanText,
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

    suspend fun adminUpdatePlatformConfig(config: PlatformConfig): Result<Unit> {
        val path = "platform_config/global"
        return try {
            requireUserId()
            val safeSeverity = if (config.bannerSeverity == "alert") "alert" else "info"
            val safeSlowMode = if (config.slowModeSeconds in listOf(0L, 5L, 15L, 30L, 60L)) config.slowModeSeconds else 0L
            val safeMaxCallMin = if (config.maxCallMinutes in listOf(0L, 15L, 30L, 60L)) config.maxCallMinutes else 0L
            val safeLatestVer = config.latestVersionCode.coerceIn(1L, 999_999L)
            val safeMinVer = config.minRequiredVersionCode.coerceIn(1L, 999_999L)
            val rawUrl = config.updateUrl.trim().take(300)
            val safeUpdateUrl = if (rawUrl.startsWith("https://", ignoreCase = true)) rawUrl else ""
            db.collection("platform_config").document("global").set(
                mapOf(
                    "bannerText" to config.bannerText.trim().take(240),
                    "bannerSeverity" to safeSeverity,
                    "allowStories" to config.allowStories,
                    "allowCalls" to config.allowCalls,
                    "allowVideoCalls" to config.allowVideoCalls,
                    "maxCallMinutes" to safeMaxCallMin,
                    "allowBurnMessages" to config.allowBurnMessages,
                    "allowBroadcasts" to config.allowBroadcasts,
                    "allowVoiceNotes" to config.allowVoiceNotes,
                    "allowMediaUploads" to config.allowMediaUploads,
                    "maintenanceMode" to config.maintenanceMode,
                    "suspendedUids" to config.suspendedUids.distinct().take(200),
                    "slowModeSeconds" to safeSlowMode,
                    "latestVersionCode" to safeLatestVer,
                    "minRequiredVersionCode" to safeMinVer,
                    "updateWarningMessage" to config.updateWarningMessage.trim().take(280),
                    "updateUrl" to safeUpdateUrl,
                    "appKillSwitch" to config.appKillSwitch,
                    "killSwitchMessage" to config.killSwitchMessage.trim().take(280),
                    "updatedBy" to OFFICIAL_ADMIN_SENDER,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAdminAuditEvent(
        action: String,
        category: String,
        severity: String,
        targetLabel: String,
        summary: String,
    ): Result<Unit> {
        var path = "admin_audit_logs"
        return try {
            val uid = requireUserId()
            val eventId = "evt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "admin_audit_logs/$eventId"
            val safeCategory = if (category in listOf("moderation", "comms", "controls")) category else "moderation"
            val safeSeverity = if (severity in listOf("info", "warning", "critical")) severity else "info"
            db.collection("admin_audit_logs").document(eventId).set(
                mapOf(
                    "action" to action.trim().take(60).ifBlank { "ADMIN_ACTION" },
                    "category" to safeCategory,
                    "severity" to safeSeverity,
                    "actorUid" to uid,
                    "actorName" to OFFICIAL_ADMIN_SENDER,
                    "targetLabel" to targetLabel.trim().take(120),
                    "summary" to summary.trim().take(300).ifBlank { action.take(60) },
                    "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteAdminAuditEvent(eventId: String): Result<Unit> {
        val path = "admin_audit_logs/$eventId"
        return try {
            requireUserId()
            db.collection("admin_audit_logs").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeHandle(raw: String): String {
        val cleaned = raw.lowercase().replace(Regex("[^a-z0-9_]"), "_").replace(Regex("_+"), "_").trim('_')
        return if (cleaned.length >= 3) cleaned.take(32) else "elzi_user"
    }
}
