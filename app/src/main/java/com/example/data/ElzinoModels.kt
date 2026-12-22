package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

const val DEFAULT_SECRET_PIN = "\$\$manisoft11"
const val OFFICIAL_ADMIN_SENDER = "ELZI| • |MANI\$OFT"
const val MANISOFT_ADMIN_EMAIL = "manifestsubeno@gmail.com"

fun sanitizeLegacyBrandText(raw: String): String {
    if (raw.isBlank()) return raw
    return raw
        .replace(Regex("Elo\\s*Zino", RegexOption.IGNORE_CASE), "Elzi")
        .replace(Regex("Elzino", RegexOption.IGNORE_CASE), "Elzi")
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val phoneNumber: String? = null,
    val privacyPromptDone: Boolean = false,
    val secretPin: String = DEFAULT_SECRET_PIN,
    val stealthMode: Boolean = false,
    val dataSaverEnabled: Boolean = false,
    val readReceiptsEnabled: Boolean = true,
    val pinnedChatIds: List<String> = emptyList(),
    val mutedChatIds: List<String> = emptyList(),
    val blockedUids: List<String> = emptyList(),
    val silenceUnknownCallers: Boolean = false,
    val keyBackupPublic: String? = null,
    val keyBackupCiphertext: String? = null,
    val keyBackupIv: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StarredMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val chatTitle: String = "",
    val senderName: String = "",
    val messageType: String = "text",
    val preview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val createdAtMs: Long get() = createdAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class DirectoryProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val statusBio: String = "",
    val avatarColor: Long = 0L,
    val publicKey: String = "",
    val keyFingerprint: String = "",
    val discoverable: Boolean = true,
    val phoneHash: String? = null,
    val phoneShortHash: String? = null,
    val online: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val lastSeenMs: Long get() = lastSeenAt?.toDate()?.time ?: 0L

    @get:Exclude
    val hasLinkedPhone: Boolean get() = !phoneHash.isNullOrBlank()
}

@Keep
@IgnoreExtraProperties
data class PhoneDirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val statusBio: String = "",
    val avatarColor: Long = 0L,
    val publicKey: String = "",
    val keyFingerprint: String = "",
    val discoverable: Boolean = true,
    val online: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDirectoryProfile(): DirectoryProfile = DirectoryProfile(
        id = userId,
        userId = userId,
        displayName = displayName,
        handle = handle,
        statusBio = sanitizeLegacyBrandText(statusBio),
        avatarColor = avatarColor,
        publicKey = publicKey,
        keyFingerprint = keyFingerprint,
        discoverable = discoverable,
        online = online,
        updatedAt = updatedAt,
    )
}

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val creatorUid: String = "",
    val peerUid: String = "",
    val creatorName: String = "",
    val peerName: String = "",
    val creatorPublicKey: String = "",
    val peerPublicKey: String = "",
    val chatType: String = "direct", // "direct", "vault", "group"
    val groupName: String? = null,
    val groupColor: Long? = null,
    val groupDescription: String? = null,
    val adminUids: List<String>? = null,
    val adminOnlyPosting: Boolean? = null,
    val groupSlowModeSeconds: Long? = null,
    val encryptedGroupKeys: Map<String, String>? = null,
    val pinnedMessages: List<SharedPinnedMessage>? = null,
    val inviteCode: String? = null,
    val disappearingSeconds: Long = 0L,
    val typingUid: String? = null,
    val typingName: String? = null,
    @ServerTimestamp val typingAt: Timestamp? = null,
    val lastCiphertext: String = "",
    val lastIv: String = "",
    val lastMessageType: String = "none", // "none", "text", "image", "audio", "file", "video"
    val lastSenderUid: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val typingAtMs: Long? get() = typingAt?.toDate()?.time

    @get:Exclude
    val lastMessageAtMs: Long get() = (lastMessageAt ?: updatedAt ?: createdAt)?.toDate()?.time ?: 0L

    @get:Exclude
    val effectiveAdminUids: List<String>
        get() {
            val cleaned = adminUids.orEmpty().filter { it.isNotBlank() }
            return if (cleaned.isNotEmpty()) cleaned else listOfNotNull(creatorUid.takeIf { it.isNotBlank() })
        }

    @get:Exclude
    val isAdminOnlyPosting: Boolean get() = chatType == "group" && adminOnlyPosting == true

    @get:Exclude
    val effectiveGroupSlowModeSeconds: Long get() = if (chatType == "group") (groupSlowModeSeconds ?: 0L) else 0L

    @get:Exclude
    val activeSharedPinsCount: Int
        get() {
            val now = System.currentTimeMillis()
            return pinnedMessages.orEmpty().count { pin ->
                pin.messageId.isNotBlank() && (pin.expiresAtMs <= 0L || pin.expiresAtMs > now)
            }
        }

    @get:Exclude
    val hasActiveInviteCode: Boolean get() = !inviteCode.isNullOrBlank()

    fun isUserGroupAdmin(uid: String): Boolean =
        chatType == "group" && uid.isNotBlank() && (uid == creatorUid || uid in effectiveAdminUids)
}

private val INVITE_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private val INVITE_CODE_REGEX = Regex("^[A-Z0-9]{8}$")

fun normalizeGroupInviteCode(raw: String): String {
    val cleaned = raw.trim().uppercase()
        .removePrefix("ELZI-")
        .removePrefix("ELZI")
        .replace(Regex("[^A-Z0-9]"), "")
    return cleaned.take(8)
}

fun isValidGroupInviteCode(code: String): Boolean = INVITE_CODE_REGEX.matches(code)

fun formatGroupInviteCode(rawCode: String): String {
    val norm = normalizeGroupInviteCode(rawCode)
    return if (norm.length == 8) "ELZI-${norm.substring(0, 4)}-${norm.substring(4, 8)}" else rawCode.trim().uppercase()
}

fun generateGroupInviteCode(random: java.security.SecureRandom = java.security.SecureRandom()): String {
    val sb = StringBuilder(8)
    repeat(8) {
        sb.append(INVITE_CODE_ALPHABET[random.nextInt(INVITE_CODE_ALPHABET.length)])
    }
    return sb.toString()
}

/**
 * Computes the index of the first unread incoming message in a chronologically sorted message list
 * using the read cursor captured when the user entered the chat.
 * Returns null if there are no unread incoming messages.
 */
fun computeUnreadDividerPosition(
    messages: List<DecryptedMessage>,
    currentUserId: String,
    initialReadCursorMs: Long,
): Pair<Int, Int>? {
    if (initialReadCursorMs <= 0L || messages.isEmpty()) return null
    val firstUnreadIdx = messages.indexOfFirst { msg ->
        msg.senderUid != currentUserId &&
            !msg.deleted &&
            !msg.pendingSync &&
            msg.createdAtMs > initialReadCursorMs
    }
    if (firstUnreadIdx < 0) return null
    val unreadCount = messages.subList(firstUnreadIdx, messages.size).count { msg ->
        msg.senderUid != currentUserId && !msg.deleted && !msg.pendingSync
    }
    return if (unreadCount > 0) firstUnreadIdx to unreadCount else null
}

@Keep
@IgnoreExtraProperties
data class GroupInvite(
    @DocumentId val code: String = "",
    val chatId: String = "",
    val groupName: String = "",
    val groupColor: Long = 0L,
    val groupDescription: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    val memberCount: Long = 1L,
    val usesCount: Long = 0L,
    val maxUses: Long = 0L, // 0 = Unlimited, or 5, 15, 20
    val expiresAtMs: Long = 0L, // 0 = Never, >0 = epoch ms
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val createdAtMs: Long get() = (createdAt ?: updatedAt)?.toDate()?.time ?: 0L

    @get:Exclude
    val formattedCode: String get() = formatGroupInviteCode(code)

    @get:Exclude
    val remainingSeats: Long?
        get() = if (maxUses <= 0L) null else (maxUses - usesCount).coerceAtLeast(0L)

    fun isExpiredAt(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiresAtMs > 0L && expiresAtMs <= nowMs

    @get:Exclude
    val isSeatCapReached: Boolean get() = maxUses > 0L && usesCount >= maxUses

    fun isUsableAt(nowMs: Long = System.currentTimeMillis()): Boolean =
        active && !isExpiredAt(nowMs) && !isSeatCapReached
}

@Keep
@IgnoreExtraProperties
data class SharedPinnedMessage(
    val messageId: String = "",
    val senderName: String = "",
    val pinnedByUid: String = "",
    val pinnedByName: String = "",
    val ciphertext: String = "",
    val iv: String = "",
    val pinnedAtMs: Long = 0L,
    val expiresAtMs: Long = 0L, // 0L = Forever; >0L = epoch ms expiry
)

data class DecryptedPinnedMessage(
    val messageId: String,
    val senderName: String,
    val pinnedByUid: String,
    val pinnedByName: String,
    val snippet: String,
    val pinnedAtMs: Long,
    val expiresAtMs: Long,
    val isShared: Boolean = true,
)

@Keep
@IgnoreExtraProperties
data class EncryptedMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val messageType: String = "text", // "text", "image", "audio", "file", "video"
    val ciphertext: String = "",
    val iv: String = "",
    val mediaCiphertext: String? = null,
    val mediaIv: String? = null,
    val mediaWidth: Long? = null,
    val mediaHeight: Long? = null,
    val mediaMimeType: String? = null,
    val mediaFileName: String? = null,
    val mediaDurationSec: Long? = null,
    val mediaChunkCount: Long? = null,
    val mediaSizeBytes: Long? = null,
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToCiphertext: String? = null,
    val replyToIv: String? = null,
    val reactions: Map<String, String>? = null,
    val edited: Boolean? = null,
    val forwarded: Boolean? = null,
    val senderPublicKey: String = "",
    val readBy: List<String> = emptyList(),
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val createdAtMs: Long get() = (createdAt ?: updatedAt)?.toDate()?.time ?: System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class EncryptedVideoChunk(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val messageId: String = "",
    val senderUid: String = "",
    val participantUids: List<String> = emptyList(),
    val chunkIndex: Long = 0L,
    val ciphertext: String = "",
    val iv: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorColor: Long = 0L,
    val statusType: String = "text", // "text", "image", or "video"
    val text: String = "",
    val bgColorIndex: Long = 0L,
    val imageBase64: String? = null,
    val videoDurationSec: Long? = null,
    val videoChunkCount: Long? = null,
    val videoMimeType: String? = null,
    val videoSizeBytes: Long? = null,
    val discoverable: Boolean = true,
    val viewerUids: List<String> = emptyList(),
    val reactions: Map<String, String>? = null,
    val durationHours: Long? = null, // 6, 24, or 48 (default 24)
    val fontStyle: String? = null, // "classic", "bold", "mono", "serif"
    val audience: String? = null, // "public" or "contacts"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val createdAtMs: Long get() = (createdAt ?: updatedAt)?.toDate()?.time ?: System.currentTimeMillis()

    @get:Exclude
    val effectiveDurationHours: Long
        get() = when (durationHours) {
            6L, 24L, 48L -> durationHours
            else -> 24L
        }

    @get:Exclude
    val expiresAtMs: Long get() = createdAtMs + effectiveDurationHours * 3_600_000L

    @get:Exclude
    val reactionCounts: Map<String, Int>
        get() = reactions.orEmpty().values
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()

    @get:Exclude
    val totalReactions: Int get() = reactions?.size ?: 0

    @get:Exclude
    val effectiveFontStyle: String
        get() = when (fontStyle) {
            "bold", "mono", "serif" -> fontStyle
            else -> "classic"
        }

    @get:Exclude
    val effectiveAudience: String
        get() = if (audience == "contacts") "contacts" else "public"

    @get:Exclude
    val effectiveVideoDurationSec: Long
        get() = (videoDurationSec ?: 0L).coerceIn(0L, 60L)
}

@Keep
@IgnoreExtraProperties
data class StatusVideoChunk(
    @DocumentId val id: String = "",
    val chunkIndex: Long = 0L,
    val dataBase64: String = "",
    val ownerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class AuthorStoryReel(
    val userId: String,
    val authorName: String,
    val authorColor: Int,
    val stories: List<StatusUpdate>,
    val hasUnviewed: Boolean,
    val latestCreatedAtMs: Long,
    val isOfficial: Boolean = false,
    val isMuted: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val callerUid: String = "",
    val calleeUid: String = "",
    val callerName: String = "",
    val calleeName: String = "",
    val callType: String = "voice", // "voice" or "video"
    val status: String = "ringing", // "ringing", "connected", "ended", "declined", "missed"
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val createdAtMs: Long get() = (createdAt ?: updatedAt)?.toDate()?.time ?: System.currentTimeMillis()
}

const val REPORT_ALSO_BLOCKED_TAG = "[Reporter also blocked user]"

fun shouldSuppressIncomingCall(
    call: CallSession,
    currentUserId: String,
    blockedUids: Set<String>,
    silenceUnknownCallers: Boolean,
    knownContactUids: Set<String>,
): Boolean {
    if (call.status != "ringing") return false
    if (call.callerUid.isBlank() || call.callerUid == currentUserId) return false
    if (call.callerUid in blockedUids) return true
    if (silenceUnknownCallers &&
        call.callerName != OFFICIAL_ADMIN_SENDER &&
        call.callerUid !in knownContactUids
    ) {
        return true
    }
    return false
}

@Keep
@IgnoreExtraProperties
data class CallMediaPacket(
    @DocumentId val id: String = "",
    val callId: String = "",
    val senderUid: String = "",
    val participantUids: List<String> = emptyList(),
    val mediaKind: String = "audio", // "audio", "video", "state"
    val seq: Long = 0L,
    val ciphertext: String = "",
    val iv: String = "",
    val audioLevel: Double? = null,
    val muted: Boolean? = null,
    val cameraOn: Boolean? = null,
    val reaction: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val updatedAtMs: Long get() = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
}

data class CallLiveState(
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraOn: Boolean = false,
    val isFrontCamera: Boolean = true,
    val isMinimized: Boolean = false,
    val elapsedSec: Int = 0,
    val peerMuted: Boolean = false,
    val peerCameraOn: Boolean = false,
    val latestReaction: String? = null,
    val latestReactionId: Long = 0L,
    val txPackets: Int = 0,
    val rxPackets: Int = 0,
    val safetyCode: String = "",
    val networkQuality: String = "HD", // "HD", "GOOD", "WEAK"
    val packetIntervalMs: Int = 0,
    val adaptiveDataSaver: Boolean = false,
)

data class ReplyContext(
    val messageId: String,
    val senderName: String,
    val snippet: String,
)

data class DecryptedMessage(
    val id: String,
    val chatId: String,
    val senderUid: String,
    val senderName: String,
    val messageType: String,
    val plaintext: String,
    val decryptedMediaBytes: ByteArray?,
    val mediaWidth: Int,
    val mediaHeight: Int,
    val mediaMimeType: String,
    val mediaFileName: String,
    val mediaDurationSec: Int,
    val replyToSender: String?,
    val replyToSnippet: String?,
    val reactions: Map<String, String>,
    val edited: Boolean,
    val forwarded: Boolean,
    val readBy: List<String>,
    val deleted: Boolean,
    val pendingSync: Boolean,
    val encryptedVerified: Boolean,
    val createdAtMs: Long,
    val replyToId: String? = null,
    val sendFailed: Boolean = false,
    val sendError: String? = null,
    val mediaChunkCount: Int = 0,
    val mediaSizeBytes: Long = 0L,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecryptedMessage) return false
        return id == other.id &&
            chatId == other.chatId &&
            senderUid == other.senderUid &&
            plaintext == other.plaintext &&
            reactions == other.reactions &&
            edited == other.edited &&
            forwarded == other.forwarded &&
            readBy == other.readBy &&
            deleted == other.deleted &&
            pendingSync == other.pendingSync &&
            sendFailed == other.sendFailed &&
            sendError == other.sendError &&
            encryptedVerified == other.encryptedVerified &&
            createdAtMs == other.createdAtMs &&
            (decryptedMediaBytes?.size == other.decryptedMediaBytes?.size)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + plaintext.hashCode()
        result = 31 * result + reactions.hashCode()
        result = 31 * result + readBy.hashCode()
        result = 31 * result + deleted.hashCode()
        result = 31 * result + pendingSync.hashCode()
        result = 31 * result + sendFailed.hashCode()
        return result
    }
}

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val reporterName: String = "",
    val reportedUid: String = "",
    val reportedName: String = "",
    val chatId: String? = null,
    val reason: String = "",
    val details: String = "",
    val status: String = "open", // "open", "resolved", "dismissed"
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val createdAtMs: Long get() = (createdAt ?: updatedAt)?.toDate()?.time ?: System.currentTimeMillis()
}

enum class AppLifecycleGateState {
    ACTIVE,
    OUTDATED_WARNING,
    VERSION_BLOCKED,
    KILL_SWITCHED,
}

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "global",
    val bannerText: String = "",
    val bannerSeverity: String = "info", // "info" or "alert"
    val allowStories: Boolean = true,
    val allowVideoStories: Boolean = true,
    val maxVideoStorySeconds: Long = 30L,
    val allowCalls: Boolean = true,
    val allowVideoCalls: Boolean = true,
    val maxCallMinutes: Long = 0L,
    val allowBurnMessages: Boolean = true,
    val allowBroadcasts: Boolean = true,
    val allowVoiceNotes: Boolean = true,
    val allowMediaUploads: Boolean = true,
    val allowVideoMessages: Boolean = true,
    val maxVideoMessageSeconds: Long = 30L,
    val allowSharedPins: Boolean = true,
    val maxPinnedMessagesPerChat: Long = 3L,
    val allowGroupInvites: Boolean = true,
    val allowChannels: Boolean = true,
    val allowCallLinks: Boolean = true,
    val allowContactDiscovery: Boolean = true,
    val enforceAntiSpamShield: Boolean = false,
    val maintenanceMode: Boolean = false,
    val suspendedUids: List<String> = emptyList(),
    val slowModeSeconds: Long = 0L,
    val latestVersionCode: Long = 1L,
    val minRequiredVersionCode: Long = 1L,
    val updateWarningMessage: String = "",
    val updateUrl: String = "",
    val appKillSwitch: Boolean = false,
    val killSwitchMessage: String = "",
    val updatedBy: String = OFFICIAL_ADMIN_SENDER,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val updatedAtMs: Long get() = updatedAt?.toDate()?.time ?: 0L

    fun evaluateLifecycleGate(
        installedVersionCode: Int,
        isOwnerAdmin: Boolean,
    ): AppLifecycleGateState {
        if (isOwnerAdmin) return AppLifecycleGateState.ACTIVE
        if (appKillSwitch) return AppLifecycleGateState.KILL_SWITCHED
        if (minRequiredVersionCode > 1L && installedVersionCode.toLong() < minRequiredVersionCode) {
            return AppLifecycleGateState.VERSION_BLOCKED
        }
        if (latestVersionCode > 1L && installedVersionCode.toLong() < latestVersionCode) {
            return AppLifecycleGateState.OUTDATED_WARNING
        }
        return AppLifecycleGateState.ACTIVE
    }

    @get:Exclude
    val safeHttpsUpdateUrl: String?
        get() {
            val clean = updateUrl.trim()
            return if (clean.startsWith("https://", ignoreCase = true) && clean.length <= 300) clean else null
        }

    @get:Exclude
    val effectiveMaxVideoStorySeconds: Long
        get() = when (maxVideoStorySeconds) {
            15L, 30L, 60L -> maxVideoStorySeconds
            else -> 30L
        }

    @get:Exclude
    val effectiveMaxVideoMessageSeconds: Long
        get() = when (maxVideoMessageSeconds) {
            15L, 30L, 60L -> maxVideoMessageSeconds
            else -> 30L
        }

    @get:Exclude
    val effectiveMaxPinnedMessages: Int
        get() = when (maxPinnedMessagesPerChat) {
            1L, 3L, 5L -> maxPinnedMessagesPerChat.toInt()
            else -> 3
        }
}

@Keep
@IgnoreExtraProperties
data class AdminAuditEvent(
    @DocumentId val id: String = "",
    val action: String = "",
    val category: String = "moderation", // "moderation", "comms", "controls"
    val severity: String = "info", // "info", "warning", "critical"
    val actorUid: String = "",
    val actorName: String = OFFICIAL_ADMIN_SENDER,
    val targetLabel: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    @get:Exclude
    val createdAtMs: Long get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

data class GlobalSearchMatch(
    val chatId: String,
    val chatTitle: String,
    val messageId: String,
    val senderName: String,
    val snippet: String,
    val createdAtMs: Long,
    val avatarColorIndex: Int,
    val isGroup: Boolean,
    val isVault: Boolean,
)

data class ChatListItem(
    val thread: ChatThread,
    val title: String,
    val peerUid: String,
    val peerPublicKey: String,
    val decryptedPreview: String,
    val isVault: Boolean,
    val isGroup: Boolean,
    val isPinned: Boolean,
    val isMuted: Boolean,
    val peerOnline: Boolean,
    val typingLabel: String?,
    val disappearingSeconds: Long,
    val avatarColorIndex: Int,
    val isOfficialAdmin: Boolean = false,
    val isBlocked: Boolean = false,
)

data class RawCipherRecord(
    val messageId: String,
    val chatId: String,
    val senderName: String,
    val messageType: String,
    val ciphertextPreview: String,
    val ivPreview: String,
    val hasEncryptedMedia: Boolean,
    val createdAtMs: Long,
)

data class VaultStats(
    val totalChats: Int,
    val totalMessages: Int,
    val totalContacts: Int,
    val totalStatuses: Int,
    val totalCalls: Int,
    val totalStarred: Int,
)

val CHANNEL_CATEGORIES = listOf("Official", "Tech", "News", "Community", "Entertainment")

val CHANNEL_REACTION_EMOJIS = listOf("🔥", "❤️", "👏", "😂", "😮")

fun normalizeChannelHandle(raw: String): String {
    return raw.trim()
        .removePrefix("@")
        .lowercase()
        .replace(Regex("[^a-z0-9_]"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
        .take(32)
}

fun isValidChannelHandle(handle: String): Boolean {
    return handle.length in 3..32 && handle.matches(Regex("^[a-z0-9_]{3,32}$"))
}

@Keep
@IgnoreExtraProperties
data class BroadcastChannel(
    @DocumentId val id: String = "",
    val name: String = "",
    val handle: String = "",
    val description: String = "",
    val category: String = "Community",
    val accentColor: Long = 0L,
    val ownerUid: String = "",
    val ownerName: String = "",
    val verified: Boolean = false,
    val official: Boolean = false,
    val suspended: Boolean = false,
    val followerUids: List<String> = emptyList(),
    val pinnedPostId: String? = null,
    val pinnedPostPreview: String? = null,
    val lastPostPreview: String = "",
    val postCount: Long = 0L,
    @ServerTimestamp val lastPostAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val followerCount: Int get() = followerUids.size

    @get:Exclude
    val lastActivityMs: Long
        get() = (lastPostAt ?: updatedAt ?: createdAt)?.toDate()?.time ?: System.currentTimeMillis()

    @get:Exclude
    val formattedHandle: String get() = "@${handle.removePrefix("@")}"
}

@Keep
@IgnoreExtraProperties
data class ChannelPost(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    val imageBase64: String? = null,
    val reactions: Map<String, String>? = null,
    val viewerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val createdAtMs: Long get() = (createdAt ?: updatedAt)?.toDate()?.time ?: System.currentTimeMillis()

    @get:Exclude
    val reactionCounts: Map<String, Int>
        get() = reactions.orEmpty().values
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()

    @get:Exclude
    val totalReactions: Int get() = reactions?.size ?: 0

    @get:Exclude
    val viewCount: Int get() = viewerUids.size
}

private const val CALL_INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

fun generateCallInviteCode(): String {
    val rnd = java.security.SecureRandom()
    return buildString(8) {
        repeat(8) { append(CALL_INVITE_ALPHABET[rnd.nextInt(CALL_INVITE_ALPHABET.length)]) }
    }
}

fun normalizeCallInviteCode(raw: String): String {
    val cleaned = raw.trim().uppercase()
        .removePrefix("ELZI-CALL-")
        .removePrefix("ELZI CALL ")
        .removePrefix("CALL-")
        .removePrefix("CALL ")
        .replace(Regex("[^A-Z0-9]"), "")
    return cleaned.take(8)
}

fun isValidCallInviteCode(code: String): Boolean {
    return code.length == 8 && code.matches(Regex("^[A-Z0-9]{8}$"))
}

fun formatCallInviteCode(code: String): String {
    val norm = normalizeCallInviteCode(code)
    return if (norm.length == 8) "CALL-${norm.substring(0, 4)}-${norm.substring(4)}" else norm
}

@Keep
@IgnoreExtraProperties
data class CallInvite(
    @DocumentId val code: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val hostColor: Long = 0L,
    val callType: String = "voice", // "voice" or "video"
    val topic: String = "",
    val usesCount: Long = 0L,
    val expiresAtMs: Long = 0L, // 0 = no expiry; otherwise epoch ms
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val formattedCode: String get() = formatCallInviteCode(code)

    @get:Exclude
    val createdAtMs: Long get() = (createdAt ?: updatedAt)?.toDate()?.time ?: System.currentTimeMillis()

    fun isExpiredAt(nowMs: Long = System.currentTimeMillis()): Boolean {
        return expiresAtMs > 0L && nowMs >= expiresAtMs
    }

    fun isUsableAt(nowMs: Long = System.currentTimeMillis()): Boolean {
        return active && !isExpiredAt(nowMs)
    }
}
