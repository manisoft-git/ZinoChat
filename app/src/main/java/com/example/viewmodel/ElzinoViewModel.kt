package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.ElzinoCryptoManager
import com.example.crypto.IdentityKeyBundle
import com.example.data.CallSession
import com.example.data.ChatListItem
import com.example.data.ChatThread
import com.example.data.DecryptedMessage
import com.example.data.DirectoryProfile
import com.example.data.ElzinoRepository
import com.example.data.ElzinoSocialRepository
import com.example.data.MediaProcessor
import com.example.data.NetworkMonitor
import com.example.data.ReplyContext
import com.example.data.StarredMessage
import com.example.data.StatusUpdate
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.VoiceNoteManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.crypto.SecretKey

@OptIn(ExperimentalCoroutinesApi::class)
class ElzinoViewModel(
    private val repository: ElzinoRepository,
    private val socialRepository: ElzinoSocialRepository,
    private val cryptoManager: ElzinoCryptoManager,
    private val mediaProcessor: MediaProcessor,
    val voiceNoteManager: VoiceNoteManager,
    networkMonitor: NetworkMonitor,
    val currentUserId: String,
) : ViewModel() {

    val identityKeys: IdentityKeyBundle = cryptoManager.getOrCreateIdentityKeys(currentUserId)

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSendingMedia = MutableStateFlow(false)
    val isSendingMedia: StateFlow<Boolean> = _isSendingMedia.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    val playingVoiceMessageId: StateFlow<String?> = voiceNoteManager.playingMessageId

    private var recordingTimerJob: Job? = null
    private var typingDebounceJob: Job? = null

    val isOnline: StateFlow<Boolean> = networkMonitor.observeOnlineStatus()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val userAccount: StateFlow<UserAccount?> = repository.observeUserAccount(currentUserId)
        .catch { error -> unwrapOrRethrow(error, "userAccount"); emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val starredMessages: StateFlow<List<StarredMessage>> = repository.observeStarredMessages(currentUserId)
        .catch { error -> unwrapOrRethrow(error, "starred"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val ownProfile: StateFlow<DirectoryProfile?> = repository.observeOwnDirectory(currentUserId)
        .catch { error -> unwrapOrRethrow(error, "ownProfile"); emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val directoryState: StateFlow<UiState<List<DirectoryProfile>>> =
        repository.observeDiscoverableDirectory(currentUserId)
            .map<List<DirectoryProfile>, UiState<List<DirectoryProfile>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrRethrow(error, "directory")
                emit(UiState.Error(root.message ?: "Failed to load Elzino directory"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        socialRepository.observeActiveStatuses(currentUserId)
            .map<List<StatusUpdate>, UiState<List<StatusUpdate>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrRethrow(error, "statuses")
                emit(UiState.Error(root.message ?: "Failed to load Status updates"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val callsState: StateFlow<UiState<List<CallSession>>> =
        socialRepository.observeCalls(currentUserId)
            .map<List<CallSession>, UiState<List<CallSession>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapOrRethrow(error, "calls")
                emit(UiState.Error(root.message ?: "Failed to load Calls"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val activeCallSession: StateFlow<CallSession?> = callsState
        .map { state ->
            (state as? UiState.Success)?.data?.firstOrNull {
                it.status == "ringing" || it.status == "connected"
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val chatsState: StateFlow<UiState<List<ChatListItem>>> = combine(
        repository.observeChats(currentUserId),
        directoryState,
        userAccount,
    ) { threads, dirState, account ->
        val directoryByUid = (dirState as? UiState.Success)?.data?.associateBy { it.userId }.orEmpty()
        val pinnedSet = account?.pinnedChatIds?.toSet().orEmpty()
        val mutedSet = account?.mutedChatIds?.toSet().orEmpty()
        threads.map { thread ->
            mapThreadToChatListItem(thread, directoryByUid, pinnedSet, mutedSet)
        }.sortedWith(
            compareByDescending<ChatListItem> { it.isPinned }
                .thenByDescending { it.thread.lastMessageAt?.seconds ?: 0L }
        )
    }
        .map<List<ChatListItem>, UiState<List<ChatListItem>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapOrRethrow(error, "chats")
            emit(UiState.Error(root.message ?: "Failed to load encrypted chats"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val activeChatItem: StateFlow<ChatListItem?> = combine(
        selectedChatId,
        chatsState,
    ) { chatId, state ->
        if (chatId == null) null
        else (state as? UiState.Success)?.data?.firstOrNull { it.thread.id == chatId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeMessagesState: StateFlow<UiState<List<DecryptedMessage>>> = activeChatItem
        .flatMapLatest { chatItem ->
            if (chatItem == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey)
                val disappearingSec = chatItem.disappearingSeconds
                repository.observeMessages(chatItem.thread.id, currentUserId)
                    .map<_, UiState<List<DecryptedMessage>>> { items ->
                        val nowMs = System.currentTimeMillis()
                        val decrypted = items.mapNotNull { wrapper ->
                            val msg = wrapper.message
                            // Filter out expired disappearing messages
                            if (disappearingSec > 0L) {
                                val createdMs = msg.createdAt?.toDate()?.time ?: nowMs
                                if (nowMs - createdMs > disappearingSec * 1000L) {
                                    return@mapNotNull null
                                }
                            }
                            if (msg.deleted) {
                                DecryptedMessage(
                                    id = msg.id,
                                    chatId = msg.chatId,
                                    senderUid = msg.senderUid,
                                    senderName = msg.senderName,
                                    messageType = msg.messageType,
                                    plaintext = "This message was recalled",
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
                                    readBy = msg.readBy,
                                    deleted = true,
                                    pendingSync = wrapper.pendingSync,
                                    encryptedVerified = true,
                                    createdAt = msg.createdAt,
                                )
                            } else {
                                val effectiveKey = sessionKey ?: cryptoManager.deriveSessionKey(
                                    identityKeys.keyPair.private,
                                    msg.senderPublicKey,
                                    msg.chatId
                                )
                                val decryptedText = effectiveKey?.let {
                                    cryptoManager.decryptText(msg.ciphertext, msg.iv, it)
                                }
                                val decryptedReply = if (
                                    !msg.replyToCiphertext.isNullOrBlank() &&
                                    !msg.replyToIv.isNullOrBlank()
                                ) {
                                    effectiveKey?.let {
                                        cryptoManager.decryptText(msg.replyToCiphertext, msg.replyToIv, it)
                                    }
                                } else {
                                    null
                                }
                                val decryptedMedia = if (
                                    !msg.mediaCiphertext.isNullOrBlank() &&
                                    !msg.mediaIv.isNullOrBlank()
                                ) {
                                    effectiveKey?.let {
                                        cryptoManager.decryptBytes(msg.mediaCiphertext, msg.mediaIv, it)
                                    }
                                } else {
                                    null
                                }

                                DecryptedMessage(
                                    id = msg.id,
                                    chatId = msg.chatId,
                                    senderUid = msg.senderUid,
                                    senderName = msg.senderName,
                                    messageType = msg.messageType,
                                    plaintext = decryptedText ?: "Encrypted with a previous device key",
                                    decryptedMediaBytes = decryptedMedia,
                                    mediaWidth = (msg.mediaWidth ?: 0L).toInt(),
                                    mediaHeight = (msg.mediaHeight ?: 0L).toInt(),
                                    mediaMimeType = msg.mediaMimeType.orEmpty(),
                                    mediaFileName = msg.mediaFileName.orEmpty(),
                                    mediaDurationSec = (msg.mediaDurationSec ?: 0L).toInt(),
                                    replyToSender = msg.replyToSender,
                                    replyToSnippet = decryptedReply,
                                    reactions = msg.reactions.orEmpty(),
                                    edited = msg.edited == true,
                                    forwarded = msg.forwarded == true,
                                    readBy = msg.readBy,
                                    deleted = false,
                                    pendingSync = wrapper.pendingSync,
                                    encryptedVerified = decryptedText != null,
                                    createdAt = msg.createdAt,
                                )
                            }
                        }
                        UiState.Success(decrypted)
                    }
                    .catch { error ->
                        val root = unwrapOrRethrow(error, "messages")
                        emit(UiState.Error(root.message ?: "Unable to sync encrypted messages"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    init {
        bootstrapCurrentUser()
    }

    private fun bootstrapCurrentUser() {
        val user = Firebase.auth.currentUser ?: return
        if (user.uid != currentUserId) return
        viewModelScope.launch {
            repository.ensureUserBootstrap(user, identityKeys, cryptoManager).onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Account sync failed"
            }
        }
    }

    fun selectChat(chatId: String?) {
        voiceNoteManager.stopPlayback()
        _selectedChatId.value = chatId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun openDirectChat(peer: DirectoryProfile) {
        val me = ownProfile.value ?: return
        viewModelScope.launch {
            repository.startOrGetDirectChat(me, peer)
                .onSuccess { _selectedChatId.value = it.id }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not open chat" }
        }
    }

    fun createGroupChat(groupName: String, groupColor: Int, members: List<DirectoryProfile>) {
        val me = ownProfile.value ?: return
        viewModelScope.launch {
            repository.createGroupChat(groupName, groupColor, me, members, identityKeys, cryptoManager)
                .onSuccess { chat ->
                    _selectedChatId.value = chat.id
                    _statusBanner.value = "Encrypted group \"${chat.groupName}\" created"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not create group" }
        }
    }

    fun sendTextMessage(
        chatItem: ChatListItem,
        plaintext: String,
        replyTo: ReplyContext? = null,
        forwarded: Boolean = false,
    ) {
        val me = ownProfile.value ?: return
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey) ?: run {
            _statusBanner.value = "Unable to derive E2EE session key for this conversation."
            return
        }
        viewModelScope.launch {
            repository.sendEncryptedText(chatItem.thread, me, plaintext, sessionKey, cryptoManager, replyTo, forwarded)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun sendPhotoFromUri(chatItem: ChatListItem, uri: Uri, caption: String, replyTo: ReplyContext? = null) {
        val me = ownProfile.value ?: return
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey) ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        viewModelScope.launch {
            _isSendingMedia.value = true
            mediaProcessor.prepareFromUri(uri, dataSaver)
                .onSuccess { media ->
                    repository.sendEncryptedImage(chatItem.thread, me, media, caption, sessionKey, cryptoManager, replyTo)
                        .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send photo" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not process photo" }
            _isSendingMedia.value = false
        }
    }

    fun sendPhotoFromBitmap(chatItem: ChatListItem, bitmap: Bitmap, caption: String, replyTo: ReplyContext? = null) {
        val me = ownProfile.value ?: return
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey) ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        viewModelScope.launch {
            _isSendingMedia.value = true
            mediaProcessor.prepareFromBitmap(bitmap, dataSaver)
                .onSuccess { media ->
                    repository.sendEncryptedImage(chatItem.thread, me, media, caption, sessionKey, cryptoManager, replyTo)
                        .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send snapshot" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not process snapshot" }
            _isSendingMedia.value = false
        }
    }

    fun sendDocumentFromUri(chatItem: ChatListItem, uri: Uri, replyTo: ReplyContext? = null) {
        val me = ownProfile.value ?: return
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey) ?: return
        viewModelScope.launch {
            _isSendingMedia.value = true
            mediaProcessor.prepareDocumentFromUri(uri)
                .onSuccess { doc ->
                    repository.sendEncryptedDocument(chatItem.thread, me, doc, sessionKey, cryptoManager, replyTo)
                        .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send file" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not attach file" }
            _isSendingMedia.value = false
        }
    }

    fun saveDecryptedFile(uri: Uri, bytes: ByteArray) {
        viewModelScope.launch {
            mediaProcessor.saveDecryptedBytesToUri(uri, bytes)
                .onSuccess { _statusBanner.value = "Decrypted file saved" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to save file" }
        }
    }

    // --- VOICE NOTES ---

    fun startVoiceRecording() {
        val result = voiceNoteManager.startRecording()
        result.onSuccess {
            _isRecordingVoice.value = true
            _recordingSeconds.value = 0
            recordingTimerJob?.cancel()
            recordingTimerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _recordingSeconds.value += 1
                    if (_recordingSeconds.value >= 44) break
                }
            }
        }.onFailure { err ->
            _statusBanner.value = err.localizedMessage ?: "Microphone unavailable"
        }
    }

    fun cancelVoiceRecording() {
        recordingTimerJob?.cancel()
        voiceNoteManager.cancelRecording()
        _isRecordingVoice.value = false
        _recordingSeconds.value = 0
    }

    fun stopAndSendVoiceNote(chatItem: ChatListItem, replyTo: ReplyContext? = null) {
        recordingTimerJob?.cancel()
        _isRecordingVoice.value = false
        _recordingSeconds.value = 0
        val me = ownProfile.value ?: return
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey) ?: return

        val recorded = voiceNoteManager.stopAndReadRecording()
        recorded.onSuccess { voiceNote ->
            viewModelScope.launch {
                _isSendingMedia.value = true
                repository.sendEncryptedVoiceNote(chatItem.thread, me, voiceNote, sessionKey, cryptoManager, replyTo)
                    .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send voice note" }
                _isSendingMedia.value = false
            }
        }.onFailure { err ->
            _statusBanner.value = err.localizedMessage ?: "Voice note not sent"
        }
    }

    fun toggleVoiceNotePlayback(message: DecryptedMessage) {
        val bytes = message.decryptedMediaBytes ?: run {
            _statusBanner.value = "Encrypted audio unavailable"
            return
        }
        voiceNoteManager.togglePlayback(message.id, bytes).onFailure { err ->
            _statusBanner.value = err.localizedMessage ?: "Could not play voice note"
        }
    }

    // --- REACTIONS, EDITS, TYPING, STARS, PINS, FORWARDING ---

    fun toggleReaction(message: DecryptedMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(message.chatId, message.id, message.reactions, emoji)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to react" }
        }
    }

    fun editMessage(chatItem: ChatListItem, messageId: String, newPlaintext: String) {
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey) ?: return
        viewModelScope.launch {
            repository.editTextMessage(chatItem.thread.id, messageId, newPlaintext, sessionKey, cryptoManager)
                .onSuccess { _statusBanner.value = "Message edited" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not edit message" }
        }
    }

    fun notifyTyping(chatId: String, active: Boolean) {
        val name = ownProfile.value?.displayName ?: return
        typingDebounceJob?.cancel()
        typingDebounceJob = viewModelScope.launch {
            repository.setTypingStatus(chatId, name, active)
            if (active) {
                delay(4500L)
                repository.setTypingStatus(chatId, name, false)
            }
        }
    }

    fun setDisappearingTimer(chatId: String, seconds: Long) {
        viewModelScope.launch {
            repository.setDisappearingTimer(chatId, seconds)
                .onSuccess {
                    val label = when (seconds) {
                        86_400L -> "24 hours"
                        604_800L -> "7 days"
                        else -> "Off"
                    }
                    _statusBanner.value = "Disappearing messages: $label"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to update timer" }
        }
    }

    fun togglePinChat(chatItem: ChatListItem) {
        viewModelScope.launch {
            repository.togglePinChat(chatItem.thread.id, chatItem.isPinned)
                .onSuccess { _statusBanner.value = if (chatItem.isPinned) "Chat unpinned" else "Chat pinned to top" }
        }
    }

    fun toggleMuteChat(chatItem: ChatListItem) {
        viewModelScope.launch {
            repository.toggleMuteChat(chatItem.thread.id, chatItem.isMuted)
                .onSuccess { _statusBanner.value = if (chatItem.isMuted) "Notifications unmuted" else "Chat muted" }
        }
    }

    fun starMessage(chatItem: ChatListItem, message: DecryptedMessage) {
        viewModelScope.launch {
            repository.starMessage(
                messageId = message.id,
                chatId = chatItem.thread.id,
                chatTitle = chatItem.title,
                senderName = message.senderName,
                messageType = message.messageType,
                preview = message.plaintext.ifBlank { message.mediaFileName.ifBlank { message.messageType } },
            ).onSuccess { _statusBanner.value = "Message starred" }
        }
    }

    fun unstarMessage(starId: String) {
        viewModelScope.launch {
            repository.unstarMessage(starId)
        }
    }

    fun forwardMessage(targetChat: ChatListItem, message: DecryptedMessage) {
        val textToForward = when (message.messageType) {
            "text" -> message.plaintext
            else -> "[Forwarded ${message.messageType}] ${message.plaintext}".trim()
        }
        sendTextMessage(targetChat, textToForward, replyTo = null, forwarded = true)
        _statusBanner.value = "Forwarded to ${targetChat.title}"
    }

    fun markVisibleMessagesRead(chatId: String, messages: List<DecryptedMessage>) {
        if (userAccount.value?.readReceiptsEnabled == false) return
        val unreadIds = messages
            .filter { !it.deleted && it.senderUid != currentUserId && currentUserId !in it.readBy }
            .map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markMessagesRead(chatId, unreadIds)
        }
    }

    fun recallMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.recallMessage(chatId, messageId)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not recall message" }
        }
    }

    // --- 24-HOUR STATUS / STORIES ---

    fun postTextStatus(text: String, bgColorIndex: Int) {
        val me = ownProfile.value ?: return
        viewModelScope.launch {
            socialRepository.postTextStatus(me, text, bgColorIndex)
                .onSuccess { _statusBanner.value = "Status posted (expires in 24h)" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not post status" }
        }
    }

    fun postImageStatus(uri: Uri, caption: String) {
        val me = ownProfile.value ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        viewModelScope.launch {
            _isSendingMedia.value = true
            mediaProcessor.prepareFromUri(uri, dataSaver)
                .onSuccess { media ->
                    socialRepository.postImageStatus(me, media, caption)
                        .onSuccess { _statusBanner.value = "Photo status posted (24h)" }
                        .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not post photo status" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not read photo" }
            _isSendingMedia.value = false
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        if (currentUserId in status.viewerUids) return
        viewModelScope.launch {
            socialRepository.markStatusViewed(status.id)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            socialRepository.deleteStatus(statusId)
                .onSuccess { _statusBanner.value = "Status deleted" }
        }
    }

    // --- REAL-TIME VOICE & VIDEO CALLS ---

    fun startCall(peerUid: String, peerName: String, callType: String) {
        val me = ownProfile.value ?: return
        viewModelScope.launch {
            socialRepository.startCall(me, peerUid, peerName, callType)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to start call" }
        }
    }

    fun acceptCall(callId: String) {
        viewModelScope.launch {
            socialRepository.updateCallStatus(callId, "connected", 0)
        }
    }

    fun declineCall(callId: String) {
        viewModelScope.launch {
            socialRepository.updateCallStatus(callId, "declined", 0)
        }
    }

    fun endCall(callId: String, durationSec: Int, wasConnected: Boolean) {
        viewModelScope.launch {
            val finalStatus = if (wasConnected) "ended" else "missed"
            socialRepository.updateCallStatus(callId, finalStatus, durationSec)
        }
    }

    // --- PROFILE & SETTINGS ---

    fun updateProfile(
        displayName: String,
        handle: String,
        statusBio: String,
        avatarColor: Int,
        discoverable: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateProfile(displayName, handle, statusBio, avatarColor, discoverable)
                .onSuccess { _statusBanner.value = "Profile updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to update profile" }
        }
    }

    fun updateAccountSettings(dataSaverEnabled: Boolean, readReceiptsEnabled: Boolean) {
        viewModelScope.launch {
            repository.updateAccountSettings(dataSaverEnabled, readReceiptsEnabled)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to update settings" }
        }
    }

    suspend fun markOfflineBeforeSignOut() {
        voiceNoteManager.releaseAll()
        repository.setPresence(online = false)
    }

    fun getSafetyNumber(chatItem: ChatListItem): List<String> {
        return cryptoManager.computeSafetyNumber(identityKeys.publicKeyBase64, chatItem.peerPublicKey)
    }

    private fun resolveSessionKey(thread: ChatThread, peerPublicKey: String): SecretKey? {
        if (thread.chatType == "group") {
            val wrapped = thread.encryptedGroupKeys?.get(currentUserId) ?: return null
            return cryptoManager.unwrapGroupKey(
                wrappedEntry = wrapped,
                myPrivateKey = identityKeys.keyPair.private,
                creatorPublicKeyBase64 = thread.creatorPublicKey,
                chatId = thread.id,
            )
        }
        return cryptoManager.deriveSessionKey(identityKeys.keyPair.private, peerPublicKey, thread.id)
    }

    private fun mapThreadToChatListItem(
        thread: ChatThread,
        directoryByUid: Map<String, DirectoryProfile>,
        pinnedSet: Set<String>,
        mutedSet: Set<String>,
    ): ChatListItem {
        val isVault = thread.chatType == "vault"
        val isGroup = thread.chatType == "group"
        val peerUid = when {
            isVault || isGroup -> currentUserId
            thread.creatorUid == currentUserId -> thread.peerUid
            else -> thread.creatorUid
        }
        val livePeerProfile = directoryByUid[peerUid]
        val title = when {
            isVault -> "Elo Zino Vault"
            isGroup -> thread.groupName?.ifBlank { thread.peerName } ?: "Encrypted Group"
            livePeerProfile != null -> livePeerProfile.displayName
            thread.creatorUid == currentUserId -> thread.peerName
            else -> thread.creatorName
        }
        val peerPublicKey = when {
            isVault -> identityKeys.publicKeyBase64
            isGroup -> thread.creatorPublicKey
            livePeerProfile != null && livePeerProfile.publicKey.isNotBlank() -> livePeerProfile.publicKey
            thread.creatorUid == currentUserId -> thread.peerPublicKey
            else -> thread.creatorPublicKey
        }
        val decryptedPreview = when {
            thread.lastMessageType == "none" || thread.lastCiphertext.isBlank() ->
                "End-to-end encrypted chat ready"
            else -> {
                val key = resolveSessionKey(thread, peerPublicKey)
                val plain = key?.let { cryptoManager.decryptText(thread.lastCiphertext, thread.lastIv, it) }
                when {
                    plain != null -> plain
                    thread.lastMessageType == "image" -> "Encrypted photo"
                    thread.lastMessageType == "audio" -> "Encrypted voice note"
                    thread.lastMessageType == "file" -> "Encrypted file"
                    else -> "Encrypted message"
                }
            }
        }
        val avatarColor = when {
            isGroup -> (thread.groupColor ?: 0L).toInt()
            livePeerProfile != null -> livePeerProfile.avatarColor.toInt()
            else -> (kotlin.math.abs(peerUid.hashCode()) % 8)
        }

        // Check if someone else is actively typing within the last 7 seconds
        val typingLabel = if (
            !thread.typingUid.isNullOrBlank() &&
            thread.typingUid != currentUserId &&
            thread.typingAt != null &&
            (System.currentTimeMillis() - thread.typingAt.toDate().time) in -2000L..7000L
        ) {
            if (isGroup) "${thread.typingName.orEmpty().ifBlank { "Someone" }} is typing…"
            else "typing…"
        } else {
            null
        }

        return ChatListItem(
            thread = thread,
            title = title,
            peerUid = peerUid,
            peerPublicKey = peerPublicKey,
            decryptedPreview = decryptedPreview,
            isVault = isVault,
            isGroup = isGroup,
            isPinned = thread.id in pinnedSet,
            isMuted = thread.id in mutedSet,
            peerOnline = if (isGroup || isVault) false else (livePeerProfile?.online ?: false),
            typingLabel = typingLabel,
            disappearingSeconds = thread.disappearingSeconds ?: 0L,
            avatarColorIndex = avatarColor.coerceIn(0, 7),
        )
    }

    private fun unwrapOrRethrow(error: Throwable, streamName: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error in $streamName", rootError)
        return rootError
    }

    override fun onCleared() {
        super.onCleared()
        voiceNoteManager.releaseAll()
    }

    private companion object {
        const val TAG = "ElzinoVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
