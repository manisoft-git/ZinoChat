package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val dataSaverEnabled: Boolean = false,
    val readReceiptsEnabled: Boolean = true,
    val pinnedChatIds: List<String> = emptyList(),
    val mutedChatIds: List<String> = emptyList(),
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
)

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
    val online: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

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
    val encryptedGroupKeys: Map<String, String>? = null,
    val disappearingSeconds: Long? = null,
    val typingUid: String? = null,
    val typingName: String? = null,
    val typingAt: Timestamp? = null,
    val lastCiphertext: String = "",
    val lastIv: String = "",
    val lastMessageType: String = "none", // "none", "text", "image", "audio", "file"
    val lastSenderUid: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EncryptedMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val messageType: String = "text", // "text", "image", "audio", "file"
    val ciphertext: String = "",
    val iv: String = "",
    val mediaCiphertext: String? = null,
    val mediaIv: String? = null,
    val mediaWidth: Long? = null,
    val mediaHeight: Long? = null,
    val mediaMimeType: String? = null,
    val mediaFileName: String? = null,
    val mediaDurationSec: Long? = null,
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
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorColor: Long = 0L,
    val statusType: String = "text", // "text" or "image"
    val text: String = "",
    val bgColorIndex: Long = 0L,
    val imageBase64: String? = null,
    val discoverable: Boolean = true,
    val viewerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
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
)

data class ReplyContext(
    val messageId: String,
    val senderName: String,
    val snippet: String,
)

data class EncryptedMessageWithMeta(
    val message: EncryptedMessage,
    val pendingSync: Boolean,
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
    val createdAt: Timestamp?,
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
            encryptedVerified == other.encryptedVerified &&
            createdAt == other.createdAt &&
            (decryptedMediaBytes?.size == other.decryptedMediaBytes?.size)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + plaintext.hashCode()
        result = 31 * result + reactions.hashCode()
        result = 31 * result + readBy.hashCode()
        result = 31 * result + deleted.hashCode()
        result = 31 * result + pendingSync.hashCode()
        return result
    }
}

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
)
