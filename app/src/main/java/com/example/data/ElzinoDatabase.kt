package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

@Entity(tableName = "user_accounts")
data class UserAccountEntity(
    @PrimaryKey val userId: String,
    val email: String?,
    val passwordHash: String = "",
    val isSignedIn: Boolean = true,
    val secretPin: String,
    val stealthMode: Boolean,
    val dataSaverEnabled: Boolean,
    val readReceiptsEnabled: Boolean,
    val pinnedChatIdsCsv: String,
    val mutedChatIdsCsv: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "directory_profiles")
data class ProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val handle: String,
    val statusBio: String,
    val avatarColor: Long,
    val publicKey: String,
    val keyFingerprint: String,
    val discoverable: Boolean,
    val online: Boolean,
    val lastSeenMs: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "chat_threads")
data class ChatEntity(
    @PrimaryKey val id: String,
    val participantUidsCsv: String,
    val creatorUid: String,
    val peerUid: String,
    val creatorName: String,
    val peerName: String,
    val creatorPublicKey: String,
    val peerPublicKey: String,
    val chatType: String,
    val groupName: String?,
    val groupColor: Long?,
    val encryptedGroupKeysJson: String?,
    val disappearingSeconds: Long,
    val typingUid: String?,
    val typingName: String?,
    val typingAtMs: Long?,
    val lastCiphertext: String,
    val lastIv: String,
    val lastMessageType: String,
    val lastSenderUid: String,
    val lastMessageAtMs: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "encrypted_messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val senderUid: String,
    val senderName: String,
    val participantUidsCsv: String,
    val messageType: String,
    val ciphertext: String,
    val iv: String,
    val mediaCiphertext: String?,
    val mediaIv: String?,
    val mediaWidth: Long?,
    val mediaHeight: Long?,
    val mediaMimeType: String?,
    val mediaFileName: String?,
    val mediaDurationSec: Long?,
    val replyToId: String?,
    val replyToSender: String?,
    val replyToCiphertext: String?,
    val replyToIv: String?,
    val reactionsJson: String?,
    val edited: Boolean,
    val forwarded: Boolean,
    val senderPublicKey: String,
    val readByCsv: String,
    val deleted: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "starred_messages")
data class StarredEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val chatTitle: String,
    val senderName: String,
    val messageType: String,
    val preview: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "status_updates")
data class StatusEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val authorName: String,
    val authorColor: Long,
    val statusType: String,
    val text: String,
    val bgColorIndex: Long,
    val imageBase64: String?,
    val discoverable: Boolean,
    val viewerUidsCsv: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "call_sessions")
data class CallEntity(
    @PrimaryKey val id: String,
    val participantUidsCsv: String,
    val callerUid: String,
    val calleeUid: String,
    val callerName: String,
    val calleeName: String,
    val callType: String,
    val status: String,
    val durationSec: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Dao
interface ElzinoDao {
    // Accounts
    @Query("SELECT * FROM user_accounts WHERE userId = :userId LIMIT 1")
    fun observeAccount(userId: String): Flow<UserAccountEntity?>

    @Query("SELECT * FROM user_accounts WHERE isSignedIn = 1 ORDER BY updatedAtMs DESC LIMIT 1")
    fun observeSignedInAccount(): Flow<UserAccountEntity?>

    @Query("SELECT * FROM user_accounts ORDER BY updatedAtMs DESC")
    fun observeAllAccounts(): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getAccountByEmail(email: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE userId = :userId LIMIT 1")
    suspend fun getAccount(userId: String): UserAccountEntity?

    @Query("UPDATE user_accounts SET isSignedIn = 0")
    suspend fun signOutAllAccounts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: UserAccountEntity)

    // Profiles
    @Query("SELECT * FROM directory_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<ProfileEntity?>

    @Query("SELECT * FROM directory_profiles ORDER BY displayName ASC")
    fun observeAllProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM directory_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfile(userId: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ProfileEntity)

    @Query("DELETE FROM directory_profiles WHERE userId = :userId")
    suspend fun deleteProfile(userId: String)

    // Chats
    @Query("SELECT * FROM chat_threads ORDER BY lastMessageAtMs DESC")
    fun observeAllChats(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chat_threads WHERE id = :chatId LIMIT 1")
    suspend fun getChat(chatId: String): ChatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChat(chat: ChatEntity)

    @Query("DELETE FROM chat_threads WHERE id = :chatId")
    suspend fun deleteChat(chatId: String)

    // Messages
    @Query("SELECT * FROM encrypted_messages WHERE chatId = :chatId ORDER BY createdAtMs ASC")
    fun observeMessages(chatId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM encrypted_messages ORDER BY createdAtMs DESC LIMIT 40")
    fun observeRecentEncryptedMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM encrypted_messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessage(messageId: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: MessageEntity)

    @Query("SELECT COUNT(*) FROM encrypted_messages")
    fun observeMessageCount(): Flow<Int>

    // Starred
    @Query("SELECT * FROM starred_messages ORDER BY createdAtMs DESC")
    fun observeStarred(): Flow<List<StarredEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStarred(star: StarredEntity)

    @Query("DELETE FROM starred_messages WHERE id = :starId")
    suspend fun deleteStarred(starId: String)

    // Statuses
    @Query("SELECT * FROM status_updates WHERE createdAtMs >= :cutoffMs ORDER BY createdAtMs DESC")
    fun observeActiveStatuses(cutoffMs: Long): Flow<List<StatusEntity>>

    @Query("SELECT * FROM status_updates WHERE id = :statusId LIMIT 1")
    suspend fun getStatus(statusId: String): StatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStatus(status: StatusEntity)

    @Query("DELETE FROM status_updates WHERE id = :statusId")
    suspend fun deleteStatus(statusId: String)

    // Calls
    @Query("SELECT * FROM call_sessions ORDER BY createdAtMs DESC")
    fun observeCalls(): Flow<List<CallEntity>>

    @Query("SELECT * FROM call_sessions WHERE id = :callId LIMIT 1")
    suspend fun getCall(callId: String): CallEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCall(call: CallEntity)

    // Secret Vault Reset
    @Query("DELETE FROM encrypted_messages")
    suspend fun clearAllMessages()

    @Query("DELETE FROM chat_threads")
    suspend fun clearAllChats()

    @Query("DELETE FROM starred_messages")
    suspend fun clearAllStarred()

    @Query("DELETE FROM status_updates")
    suspend fun clearAllStatuses()

    @Query("DELETE FROM call_sessions")
    suspend fun clearAllCalls()

    @Query("DELETE FROM directory_profiles")
    suspend fun clearAllProfiles()

    @Query("DELETE FROM user_accounts")
    suspend fun clearAllAccounts()
}

@Database(
    entities = [
        UserAccountEntity::class,
        ProfileEntity::class,
        ChatEntity::class,
        MessageEntity::class,
        StarredEntity::class,
        StatusEntity::class,
        CallEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ElzinoDatabase : RoomDatabase() {
    abstract fun elzinoDao(): ElzinoDao

    companion object {
        @Volatile
        private var INSTANCE: ElzinoDatabase? = null

        fun getInstance(context: Context): ElzinoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ElzinoDatabase::class.java,
                    "elzino_manisoft_vault.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

// --- Lightweight Serialization Helpers (No Extra Dependencies) ---

internal fun List<String>.toCsv(): String = joinToString("|")

internal fun String.fromCsv(): List<String> =
    if (isBlank()) emptyList() else split("|").filter { it.isNotBlank() }

internal fun Map<String, String>?.toJsonString(): String? {
    if (this.isNullOrEmpty()) return null
    val obj = JSONObject()
    forEach { (k, v) -> obj.put(k, v) }
    return obj.toString()
}

internal fun String?.toStringMap(): Map<String, String> {
    if (this.isNullOrBlank()) return emptyMap()
    return try {
        val obj = JSONObject(this)
        val out = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = obj.optString(k, "")
        }
        out
    } catch (_: Exception) {
        emptyMap()
    }
}
