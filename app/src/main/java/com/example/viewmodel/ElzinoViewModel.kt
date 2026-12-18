package com.example.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.ElziCryptoManager
import com.example.crypto.IdentityKeyBundle
import com.example.data.CallSession
import com.example.data.ChatListItem
import com.example.data.ChatThread
import com.example.data.DecryptedMessage
import com.example.data.DirectoryProfile
import com.example.data.ElziMessageFormatter
import com.example.data.ElziRepository
import com.example.data.MediaProcessor
import com.example.data.NetworkMonitor
import com.example.data.RawCipherRecord
import com.example.data.ReplyContext
import com.example.data.StarredMessage
import com.example.data.StatusUpdate
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.VaultStats
import com.example.data.VoiceNoteManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class)
class ElziViewModel(
    private val repository: ElziRepository,
    private val cryptoManager: ElziCryptoManager,
    private val mediaProcessor: MediaProcessor,
    val voiceNoteManager: VoiceNoteManager,
    networkMonitor: NetworkMonitor,
    val currentUserId: String,
) : ViewModel() {

    private val _identityKeys = MutableStateFlow(cryptoManager.getOrCreateIdentityKeys(currentUserId))
    val identityKeys: StateFlow<IdentityKeyBundle> = _identityKeys.asStateFlow()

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

    private val _rawCipherRecords = MutableStateFlow<List<RawCipherRecord>>(emptyList())
    val rawCipherRecords: StateFlow<List<RawCipherRecord>> = _rawCipherRecords.asStateFlow()

    val playingVoiceMessageId: StateFlow<String?> = voiceNoteManager.playingMessageId
    val voicePlaybackSpeed: StateFlow<Float> = voiceNoteManager.playbackSpeed

    fun cycleVoicePlaybackSpeed() {
        voiceNoteManager.cyclePlaybackSpeed()
    }

    private var recordingTimerJob: Job? = null
    private var typingDebounceJob: Job? = null

    init {
        viewModelScope.launch {
            repository.bootstrapAuthenticatedUser(_identityKeys.value, cryptoManager)
                .onSuccess { resolvedKeys ->
                    _identityKeys.value = resolvedKeys
                }
                .onFailure { Log.w(TAG, "Bootstrap warning: ${it.localizedMessage}") }
        }
    }

    private fun <T> Flow<T>.toUiState(
        fallbackError: String,
    ): StateFlow<UiState<T>> = map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, fallbackError, root)
            emit(UiState.Error(root.message ?: fallbackError))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private fun <T> Flow<T>.safeCatchDefault(defaultValue: T, label: String): StateFlow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "$label stream error", firestoreError ?: error)
            emit(defaultValue)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), defaultValue)

    val isOnline: StateFlow<Boolean> = networkMonitor.observeOnlineStatus()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val userAccount: StateFlow<UserAccount?> = repository.observeUserAccount(currentUserId)
        .safeCatchDefault(null, "userAccount")

    val starredMessages: StateFlow<List<StarredMessage>> = repository.observeStarredMessages(currentUserId)
        .safeCatchDefault(emptyList(), "starredMessages")

    val ownProfile: StateFlow<DirectoryProfile?> = repository.observeOwnDirectory(currentUserId)
        .safeCatchDefault(null, "ownProfile")

    val directoryState: StateFlow<UiState<List<DirectoryProfile>>> = repository.observeDirectory(currentUserId)
        .toUiState("Unable to load people directory")

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> = repository.observeActiveStatuses(currentUserId)
        .toUiState("Unable to load updates")

    val callsState: StateFlow<UiState<List<CallSession>>> = repository.observeCalls(currentUserId)
        .toUiState("Unable to load calls")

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
        _identityKeys,
    ) { threads, dirState, account, keys ->
        val directoryByUid = (dirState as? UiState.Success)?.data?.associateBy { it.userId }.orEmpty()
        val pinnedSet = account?.pinnedChatIds?.toSet().orEmpty()
        val mutedSet = account?.mutedChatIds?.toSet().orEmpty()
        threads.map { thread ->
            mapThreadToChatListItem(thread, directoryByUid, pinnedSet, mutedSet, keys)
        }.sortedWith(
            compareByDescending<ChatListItem> { it.isPinned }
                .thenByDescending { it.thread.lastMessageAtMs }
        )
    }.toUiState("Unable to load chats")

    val vaultStats: StateFlow<VaultStats> = combine(
        chatsState,
        directoryState,
        statusesState,
        callsState,
        starredMessages,
    ) { chats, dir, statuses, calls, starred ->
        VaultStats(
            totalChats = (chats as? UiState.Success)?.data?.size ?: 0,
            totalMessages = _rawCipherRecords.value.size,
            totalContacts = ((dir as? UiState.Success)?.data?.count { it.userId != currentUserId }) ?: 0,
            totalStatuses = (statuses as? UiState.Success)?.data?.size ?: 0,
            totalCalls = (calls as? UiState.Success)?.data?.size ?: 0,
            totalStarred = starred.size,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        VaultStats(0, 0, 0, 0, 0, 0)
    )

    val activeChatItem: StateFlow<ChatListItem?> = combine(
        selectedChatId,
        chatsState,
    ) { chatId, state ->
        if (chatId == null) null
        else (state as? UiState.Success)?.data?.firstOrNull { it.thread.id == chatId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val activeMessagesState: StateFlow<UiState<List<DecryptedMessage>>> = combine(
        activeChatItem,
        _identityKeys,
    ) { chatItem, keys -> chatItem to keys }
        .flatMapLatest { (chatItem, keys) ->
            if (chatItem == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                val disappearingSec = chatItem.disappearingSeconds
                repository.observeMessages(chatItem.thread.id, currentUserId)
                    .map<_, UiState<List<DecryptedMessage>>> { items ->
                        _rawCipherRecords.value = items.takeLast(30).reversed().map { msg ->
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
                        val nowMs = System.currentTimeMillis()
                        val decrypted = items.mapNotNull { msg ->
                            if (disappearingSec > 0L && nowMs - msg.createdAtMs > disappearingSec * 1000L) {
                                return@mapNotNull null
                            }
                            if (msg.deleted) {
                                DecryptedMessage(
                                    id = msg.id,
                                    chatId = msg.chatId,
                                    senderUid = msg.senderUid,
                                    senderName = msg.senderName,
                                    messageType = msg.messageType,
                                    plaintext = "This message was deleted",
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
                                    pendingSync = false,
                                    encryptedVerified = true,
                                    createdAtMs = msg.createdAtMs,
                                )
                            } else {
                                val candidates = buildCandidateSessionKeys(
                                    thread = chatItem.thread,
                                    livePeerPublicKey = chatItem.peerPublicKey,
                                    messageSenderPublicKey = msg.senderPublicKey,
                                    keys = keys,
                                )
                                var winningKey: SecretKey? = null
                                var decryptedText: String? = null
                                for (candidate in candidates) {
                                    val attempt = cryptoManager.decryptText(msg.ciphertext, msg.iv, candidate)
                                    if (attempt != null) {
                                        winningKey = candidate
                                        decryptedText = attempt
                                        break
                                    }
                                }
                                val decryptedReply = if (
                                    !msg.replyToCiphertext.isNullOrBlank() &&
                                    !msg.replyToIv.isNullOrBlank()
                                ) {
                                    winningKey?.let {
                                        cryptoManager.decryptText(msg.replyToCiphertext, msg.replyToIv, it)
                                    }
                                } else null
                                val decryptedMedia = if (
                                    !msg.mediaCiphertext.isNullOrBlank() &&
                                    !msg.mediaIv.isNullOrBlank()
                                ) {
                                    winningKey?.let {
                                        cryptoManager.decryptBytes(msg.mediaCiphertext, msg.mediaIv, it)
                                    }
                                } else null

                                DecryptedMessage(
                                    id = msg.id,
                                    chatId = msg.chatId,
                                    senderUid = msg.senderUid,
                                    senderName = msg.senderName,
                                    messageType = msg.messageType,
                                    plaintext = decryptedText ?: "Encrypted message",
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
                                    pendingSync = false,
                                    encryptedVerified = decryptedText != null,
                                    createdAtMs = msg.createdAtMs,
                                )
                            }
                        }
                        UiState.Success(decrypted)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Messages stream error", root)
                        emit(UiState.Error(root.message ?: "Unable to read messages"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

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

    suspend fun markOfflineBeforeSignOut() {
        repository.setOnlinePresence(false)
    }

    // --- CHATS & GROUPS ---

    fun openDirectChat(peer: DirectoryProfile) {
        val me = ownProfile.value ?: return
        val activeMe = me.copy(publicKey = _identityKeys.value.publicKeyBase64)
        viewModelScope.launch {
            repository.startOrGetDirectChat(activeMe, peer)
                .onSuccess { _selectedChatId.value = it.id }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not open chat" }
        }
    }

    fun createGroupChat(groupName: String, groupColor: Int, members: List<DirectoryProfile>) {
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val activeMe = me.copy(publicKey = keys.publicKeyBase64)
        viewModelScope.launch {
            repository.createGroupChat(groupName, groupColor, activeMe, members, keys, cryptoManager)
                .onSuccess { chat ->
                    _selectedChatId.value = chat.id
                    _statusBanner.value = "Group \"${chat.groupName}\" created"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not create group" }
        }
    }

    // --- ENCRYPTED MESSAGING ---

    fun sendTextMessage(
        chatItem: ChatListItem,
        plaintext: String,
        replyTo: ReplyContext? = null,
        forwarded: Boolean = false,
    ) {
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: run {
            _statusBanner.value = "Unable to establish secure session."
            return
        }
        viewModelScope.launch {
            repository.sendEncryptedText(
                chatItem.thread, me, plaintext, sessionKey, cryptoManager, replyTo, forwarded, keys.publicKeyBase64
            ).onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun sendEncryptedPoll(
        chatItem: ChatListItem,
        question: String,
        options: List<String>,
    ) {
        val encoded = ElziMessageFormatter.encodePoll(question, options)
        sendTextMessage(chatItem, encoded, replyTo = null, forwarded = false)
    }

    fun sendEncryptedChecklist(
        chatItem: ChatListItem,
        title: String,
        items: List<String>,
    ) {
        val encoded = ElziMessageFormatter.encodeChecklist(title, items)
        sendTextMessage(chatItem, encoded, replyTo = null, forwarded = false)
    }

    fun sendEncryptedEvent(
        chatItem: ChatListItem,
        title: String,
        dateTime: String,
        location: String,
        note: String,
    ) {
        val encoded = ElziMessageFormatter.encodeEvent(title, dateTime, location, note)
        sendTextMessage(chatItem, encoded, replyTo = null, forwarded = false)
    }

    fun sendSticker(
        chatItem: ChatListItem,
        sticker: com.example.data.ElziSticker,
    ) {
        val encoded = ElziMessageFormatter.encodeSticker(sticker)
        sendTextMessage(chatItem, encoded, replyTo = null, forwarded = false)
    }

    fun sendPhotoFromUri(chatItem: ChatListItem, uri: Uri, caption: String, replyTo: ReplyContext? = null) {
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        viewModelScope.launch {
            _isSendingMedia.value = true
            mediaProcessor.prepareFromUri(uri, dataSaver)
                .onSuccess { media ->
                    repository.sendEncryptedImage(
                        chatItem.thread, me, media, caption, sessionKey, cryptoManager, replyTo, keys.publicKeyBase64
                    ).onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send photo" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not process photo" }
            _isSendingMedia.value = false
        }
    }

    fun sendPhotoFromBitmap(chatItem: ChatListItem, bitmap: Bitmap, caption: String, replyTo: ReplyContext? = null) {
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        viewModelScope.launch {
            _isSendingMedia.value = true
            mediaProcessor.prepareFromBitmap(bitmap, dataSaver)
                .onSuccess { media ->
                    repository.sendEncryptedImage(
                        chatItem.thread, me, media, caption, sessionKey, cryptoManager, replyTo, keys.publicKeyBase64
                    ).onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send photo" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not process photo" }
            _isSendingMedia.value = false
        }
    }

    fun sendDocumentFromUri(chatItem: ChatListItem, uri: Uri, replyTo: ReplyContext? = null) {
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return
        viewModelScope.launch {
            _isSendingMedia.value = true
            mediaProcessor.prepareDocumentFromUri(uri)
                .onSuccess { doc ->
                    repository.sendEncryptedDocument(
                        chatItem.thread, me, doc, sessionKey, cryptoManager, replyTo, keys.publicKeyBase64
                    ).onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to attach file" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not read file" }
            _isSendingMedia.value = false
        }
    }

    fun saveDecryptedFile(uri: Uri, bytes: ByteArray) {
        viewModelScope.launch {
            mediaProcessor.saveDecryptedBytesToUri(uri, bytes)
                .onSuccess { _statusBanner.value = "File saved" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to save file" }
        }
    }

    // --- VOICE NOTES ---

    fun startVoiceRecording() {
        voiceNoteManager.startRecording()
            .onSuccess {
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
            }
            .onFailure { _statusBanner.value = it.localizedMessage ?: "Microphone unavailable" }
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
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return

        voiceNoteManager.stopAndReadRecording()
            .onSuccess { voiceNote ->
                viewModelScope.launch {
                    _isSendingMedia.value = true
                    repository.sendEncryptedVoiceNote(
                        chatItem.thread, me, voiceNote, sessionKey, cryptoManager, replyTo, keys.publicKeyBase64
                    ).onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send voice note" }
                    _isSendingMedia.value = false
                }
            }
            .onFailure { _statusBanner.value = it.localizedMessage ?: "Voice note not sent" }
    }

    fun toggleVoiceNotePlayback(message: DecryptedMessage) {
        val bytes = message.decryptedMediaBytes ?: run {
            _statusBanner.value = "Audio unavailable"
            return
        }
        voiceNoteManager.togglePlayback(message.id, bytes).onFailure {
            _statusBanner.value = it.localizedMessage ?: "Could not play voice note"
        }
    }

    // --- REACTIONS, EDITS, TYPING, STARS, PINS, FORWARDING ---

    fun toggleReaction(message: DecryptedMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(message.chatId, message.id, message.reactions, emoji)
        }
    }

    fun toggleChecklistItem(message: DecryptedMessage, itemIndex: Int) {
        viewModelScope.launch {
            repository.toggleChecklistItem(message.chatId, message.id, message.reactions, itemIndex)
        }
    }

    fun editMessage(chatItem: ChatListItem, messageId: String, newPlaintext: String) {
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, _identityKeys.value) ?: return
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
            repository.setDisappearingTimer(chatId, seconds).onSuccess {
                val label = when (seconds) {
                    86_400L -> "24 hours"
                    604_800L -> "7 days"
                    else -> "Off"
                }
                _statusBanner.value = "Disappearing messages: $label"
            }
        }
    }

    fun togglePinChat(chatItem: ChatListItem) {
        viewModelScope.launch {
            repository.togglePinChat(chatItem.thread.id, chatItem.isPinned).onSuccess { pinned ->
                _statusBanner.value = if (pinned) "Chat pinned" else "Chat unpinned"
            }
        }
    }

    fun toggleMuteChat(chatItem: ChatListItem) {
        viewModelScope.launch {
            repository.toggleMuteChat(chatItem.thread.id, chatItem.isMuted).onSuccess { muted ->
                _statusBanner.value = if (muted) "Chat muted" else "Chat unmuted"
            }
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
                preview = ElziMessageFormatter.formatChatListPreview(
                    message.plaintext.ifBlank { message.mediaFileName.ifBlank { message.messageType } }
                ),
            ).onSuccess { _statusBanner.value = "Message starred" }
        }
    }

    fun unstarMessage(starId: String) {
        viewModelScope.launch { repository.unstarMessage(starId) }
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
        viewModelScope.launch { repository.markMessagesRead(chatId, unreadIds) }
    }

    fun recallMessage(chatId: String, messageId: String) {
        viewModelScope.launch { repository.recallMessage(chatId, messageId) }
    }

    // --- 24-HOUR STATUS / STORIES ---

    fun postTextStatus(text: String, bgColorIndex: Int) {
        val me = ownProfile.value ?: return
        viewModelScope.launch {
            repository.postTextStatus(me, text, bgColorIndex)
                .onSuccess { _statusBanner.value = "Status shared" }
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
                    repository.postImageStatus(me, media, caption)
                        .onSuccess { _statusBanner.value = "Photo status shared" }
                        .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not post photo status" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not read photo" }
            _isSendingMedia.value = false
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        if (currentUserId in status.viewerUids) return
        viewModelScope.launch { repository.markStatusViewed(status.id) }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
            _statusBanner.value = "Status deleted"
        }
    }

    // --- VOICE & VIDEO CALLS ---

    fun startCall(peerUid: String, peerName: String, callType: String) {
        val me = ownProfile.value ?: return
        viewModelScope.launch {
            repository.startCall(me.displayName, peerUid, peerName, callType)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to start call" }
        }
    }

    fun acceptCall(callId: String) {
        viewModelScope.launch { repository.updateCallStatus(callId, "connected", 0) }
    }

    fun declineCall(callId: String) {
        viewModelScope.launch { repository.updateCallStatus(callId, "declined", 0) }
    }

    fun endCall(callId: String, durationSec: Int, wasConnected: Boolean) {
        viewModelScope.launch {
            val finalStatus = if (wasConnected) "ended" else "missed"
            repository.updateCallStatus(callId, finalStatus, durationSec)
        }
    }

    // --- SECRET MANI$OFT CONTROL PANEL SETTINGS ---

    fun updateSecretPanelSettings(newPin: String, stealthMode: Boolean) {
        viewModelScope.launch {
            repository.updateSecretPanelSettings(newPin, stealthMode)
                .onSuccess { _statusBanner.value = "Secret Panel updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Invalid passcode" }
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
        }
    }

    fun getSafetyNumber(chatItem: ChatListItem): List<String> {
        return cryptoManager.computeSafetyNumber(_identityKeys.value.publicKeyBase64, chatItem.peerPublicKey)
    }

    private fun resolveSessionKey(
        thread: ChatThread,
        @Suppress("UNUSED_PARAMETER") peerPublicKey: String,
        @Suppress("UNUSED_PARAMETER") keys: IdentityKeyBundle = _identityKeys.value,
    ): SecretKey {
        return cryptoManager.deriveChatSessionKey(thread.id, thread.participantUids)
    }

    private fun buildCandidateSessionKeys(
        thread: ChatThread,
        livePeerPublicKey: String,
        messageSenderPublicKey: String,
        keys: IdentityKeyBundle,
    ): List<SecretKey> {
        val result = mutableListOf<SecretKey>()
        // Primary: deterministic chat-scoped AES-256-GCM key (identical on all phones/reinstalls)
        result.add(cryptoManager.deriveChatSessionKey(thread.id, thread.participantUids))

        // Legacy fallback for previously wrapped group chats
        if (thread.chatType == "group") {
            val wrapped = thread.encryptedGroupKeys?.get(currentUserId)
            if (!wrapped.isNullOrBlank()) {
                cryptoManager.unwrapGroupKey(
                    wrappedEntry = wrapped,
                    myPrivateKey = keys.keyPair.private,
                    creatorPublicKeyBase64 = thread.creatorPublicKey,
                    chatId = thread.id,
                )?.let { result.add(it) }
            }
            return result
        }

        // Legacy fallback for previously encrypted ECDH direct/vault messages
        val candidatePubKeys = linkedSetOf<String>()
        if (livePeerPublicKey.isNotBlank()) candidatePubKeys.add(livePeerPublicKey)
        if (messageSenderPublicKey.isNotBlank()) candidatePubKeys.add(messageSenderPublicKey)
        if (thread.peerPublicKey.isNotBlank()) candidatePubKeys.add(thread.peerPublicKey)
        if (thread.creatorPublicKey.isNotBlank()) candidatePubKeys.add(thread.creatorPublicKey)
        if (thread.chatType == "vault") candidatePubKeys.add(keys.publicKeyBase64)

        candidatePubKeys.forEach { pub ->
            cryptoManager.deriveSessionKey(keys.keyPair.private, pub, thread.id)?.let {
                result.add(it)
            }
        }
        return result
    }

    private fun mapThreadToChatListItem(
        thread: ChatThread,
        directoryByUid: Map<String, DirectoryProfile>,
        pinnedSet: Set<String>,
        mutedSet: Set<String>,
        keys: IdentityKeyBundle,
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
            isVault -> "${livePeerProfile?.displayName ?: "You"} (You)"
            isGroup -> thread.groupName?.ifBlank { thread.peerName } ?: "Group"
            livePeerProfile != null -> livePeerProfile.displayName
            thread.creatorUid == currentUserId -> thread.peerName
            else -> thread.creatorName
        }
        val peerPublicKey = when {
            isVault -> keys.publicKeyBase64
            isGroup -> thread.creatorPublicKey
            livePeerProfile != null && livePeerProfile.publicKey.isNotBlank() -> livePeerProfile.publicKey
            thread.creatorUid == currentUserId -> thread.peerPublicKey
            else -> thread.creatorPublicKey
        }
        val decryptedPreview = when {
            thread.lastMessageType == "none" || thread.lastCiphertext.isBlank() ->
                "Start messaging"
            else -> {
                val candidates = buildCandidateSessionKeys(thread, peerPublicKey, "", keys)
                val plain = candidates.firstNotNullOfOrNull { key ->
                    cryptoManager.decryptText(thread.lastCiphertext, thread.lastIv, key)
                }
                when {
                    plain != null -> ElziMessageFormatter.formatChatListPreview(plain)
                    thread.lastMessageType == "image" -> "Photo"
                    thread.lastMessageType == "audio" -> "Voice message"
                    thread.lastMessageType == "file" -> "Document"
                    else -> "Message"
                }
            }
        }
        val avatarColor = when {
            isGroup -> (thread.groupColor ?: 0L).toInt()
            livePeerProfile != null -> livePeerProfile.avatarColor.toInt()
            else -> (abs(peerUid.hashCode()) % 8)
        }

        val typingAt = thread.typingAtMs
        val typingLabel = if (
            !thread.typingUid.isNullOrBlank() &&
            thread.typingUid != currentUserId &&
            typingAt != null &&
            (System.currentTimeMillis() - typingAt) in -2000L..7000L
        ) {
            if (isGroup) "${thread.typingName.orEmpty().ifBlank { "Someone" }} is typing…"
            else "typing…"
        } else null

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
            disappearingSeconds = thread.disappearingSeconds,
            avatarColorIndex = avatarColor.coerceIn(0, 7),
        )
    }

    override fun onCleared() {
        super.onCleared()
        voiceNoteManager.releaseAll()
    }

    private companion object {
        const val TAG = "ElziVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
