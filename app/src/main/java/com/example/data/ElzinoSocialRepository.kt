package com.example.data

import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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

/**
 * Handles 24-hour Status / Story Updates and real-time Voice & Video Call signaling + history.
 */
class ElzinoSocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    // --- 24-HOUR STATUS / STORIES ---

    fun observeActiveStatuses(currentUserId: String): Flow<List<StatusUpdate>> = flow {
        val uid = requireUserId()
        check(uid == currentUserId) { "Refusing mismatched user status observation." }
        val path = "statuses"
        emitAll(
            db.collection("statuses")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    val cutoffMs = System.currentTimeMillis() - 86_400_000L
                    snapshot.toObjects(
                        StatusUpdate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { status ->
                            val createdMs = status.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            createdMs >= cutoffMs
                        }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logScopedStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun postTextStatus(
        profile: DirectoryProfile,
        text: String,
        bgColorIndex: Int,
    ): Result<Unit> {
        val cleanText = text.trim().take(400)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Status text cannot be empty."))
        }
        var path = "statuses"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("statuses").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "authorName" to profile.displayName.take(60),
                "authorColor" to profile.avatarColor.coerceIn(0L, 7L),
                "statusType" to "text",
                "text" to cleanText,
                "bgColorIndex" to bgColorIndex.coerceIn(0, 7).toLong(),
                "discoverable" to true,
                "viewerUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun postImageStatus(
        profile: DirectoryProfile,
        media: PreparedMedia,
        caption: String,
    ): Result<Unit> {
        var path = "statuses"
        return try {
            val uid = requireUserId()
            val base64 = Base64.encodeToString(media.jpegBytes, Base64.NO_WRAP)
            if (base64.length > 315_000) {
                return Result.failure(IllegalArgumentException("Status image is too large."))
            }
            val docRef = db.collection("statuses").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "authorName" to profile.displayName.take(60),
                "authorColor" to profile.avatarColor.coerceIn(0L, 7L),
                "statusType" to "image",
                "text" to caption.trim().take(400),
                "bgColorIndex" to 0L,
                "imageBase64" to base64,
                "discoverable" to true,
                "viewerUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            val uid = requireUserId()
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

    // --- REAL-TIME VOICE & VIDEO CALL SIGNALING + HISTORY ---

    fun observeCalls(currentUserId: String): Flow<List<CallSession>> = flow {
        val uid = requireUserId()
        check(uid == currentUserId) { "Refusing cross-user call observation." }
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CallSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logScopedStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun startCall(
        myProfile: DirectoryProfile,
        peerUid: String,
        peerName: String,
        callType: String, // "voice" or "video"
    ): Result<CallSession> {
        var path = "calls"
        return try {
            val uid = requireUserId()
            if (peerUid == uid) {
                return Result.failure(IllegalArgumentException("Select a contact to place a call."))
            }
            val normalizedType = if (callType == "video") "video" else "voice"
            val docRef = db.collection("calls").document()
            path = docRef.path
            val participants = listOf(uid, peerUid)
            val payload = mapOf(
                "participantUids" to participants,
                "callerUid" to uid,
                "calleeUid" to peerUid,
                "callerName" to myProfile.displayName.take(60),
                "calleeName" to peerName.take(60),
                "callType" to normalizedType,
                "status" to "ringing",
                "durationSec" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(
                CallSession(
                    id = docRef.id,
                    participantUids = participants,
                    callerUid = uid,
                    calleeUid = peerUid,
                    callerName = myProfile.displayName.take(60),
                    calleeName = peerName.take(60),
                    callType = normalizedType,
                    status = "ringing",
                    durationSec = 0L,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: String,
        durationSec: Int = 0,
    ): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to status,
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

    private fun logScopedStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
