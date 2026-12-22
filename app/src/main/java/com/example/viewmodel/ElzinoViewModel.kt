package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.ElziCryptoManager
import com.example.crypto.IdentityKeyBundle
import com.example.data.BroadcastChannel
import com.example.data.CallInvite
import com.example.data.CallLiveState
import com.example.data.CallSession
import com.example.data.CallVideoCodec
import com.example.data.ChannelPost
import com.example.data.ChatListItem
import com.example.data.ChatThread
import com.example.data.DecryptedMessage
import com.example.data.DecryptedPinnedMessage
import com.example.data.DirectoryProfile
import com.example.data.ElziCallAudioEngine
import com.example.data.ElziContactCard
import com.example.data.ElziMessageFormatter
import com.example.data.ElziNotificationManager
import com.example.data.ElziRepository
import com.example.data.GhostPrivacyStore
import com.example.data.GroupInvite
import com.example.data.MANISOFT_ADMIN_EMAIL
import com.example.data.MediaProcessor
import com.example.data.NetworkMonitor
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.OfflineOutboxStore
import com.example.data.PlatformConfig
import com.example.data.QueuedOutboxMessage
import com.example.data.RawCipherRecord
import com.example.data.ReplyContext
import com.example.data.SharedPinnedMessage
import com.example.data.StarredMessage
import com.example.data.StatusUpdate
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.UserReport
import com.example.data.VaultStats
import com.example.data.ActiveVoicePlayback
import com.example.data.DeviceContact
import com.example.data.MatchedElziContact
import com.example.data.PhoneContactsManager
import com.example.data.REPORT_ALSO_BLOCKED_TAG
import com.example.data.VideoStoryMetadata
import com.example.data.VoiceNoteManager
import com.example.data.reassembleRawChunks
import com.example.data.sanitizeLegacyBrandText
import com.example.data.shouldSuppressIncomingCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
import kotlinx.coroutines.flow.onStart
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
    private val callAudioEngine: ElziCallAudioEngine,
    networkMonitor: NetworkMonitor,
    private val notificationManager: ElziNotificationManager,
    val currentUserId: String,
    private val appContext: Context? = null,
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

    private val _pendingMessages = MutableStateFlow<Map<String, List<DecryptedMessage>>>(emptyMap())

    private val _globalSearchResults = MutableStateFlow<List<com.example.data.GlobalSearchMatch>>(emptyList())
    val globalSearchResults: StateFlow<List<com.example.data.GlobalSearchMatch>> = _globalSearchResults.asStateFlow()

    private val _isSearchingGlobal = MutableStateFlow(false)
    val isSearchingGlobal: StateFlow<Boolean> = _isSearchingGlobal.asStateFlow()

    private val _pendingJumpToMessageId = MutableStateFlow<String?>(null)
    val pendingJumpToMessageId: StateFlow<String?> = _pendingJumpToMessageId.asStateFlow()

    private val _matchedContactsOnElzi = MutableStateFlow<List<MatchedElziContact>>(emptyList())
    val matchedContactsOnElzi: StateFlow<List<MatchedElziContact>> = _matchedContactsOnElzi.asStateFlow()

    private val _contactsToInvite = MutableStateFlow<List<DeviceContact>>(emptyList())
    val contactsToInvite: StateFlow<List<DeviceContact>> = _contactsToInvite.asStateFlow()

    private val _isSyncingContacts = MutableStateFlow(false)
    val isSyncingContacts: StateFlow<Boolean> = _isSyncingContacts.asStateFlow()

    private val _hasSyncedContacts = MutableStateFlow(false)
    val hasSyncedContacts: StateFlow<Boolean> = _hasSyncedContacts.asStateFlow()

    private val _callLiveState = MutableStateFlow(CallLiveState())
    val callLiveState: StateFlow<CallLiveState> = _callLiveState.asStateFlow()

    private val _remoteCallVideoBitmap = MutableStateFlow<Bitmap?>(null)
    val remoteCallVideoBitmap: StateFlow<Bitmap?> = _remoteCallVideoBitmap.asStateFlow()

    val localCallAudioLevel: StateFlow<Float> = callAudioEngine.localAudioLevel
    val remoteCallAudioLevel: StateFlow<Float> = callAudioEngine.remoteAudioLevel
    val callMicHardwareActive: StateFlow<Boolean> = callAudioEngine.micHardwareActive

    val isRecordingPaused: StateFlow<Boolean> = voiceNoteManager.isRecordingPaused
    val recordingAmplitudes: StateFlow<List<Float>> = voiceNoteManager.recordingAmplitudes
    val playingVoiceMessageId: StateFlow<String?> = voiceNoteManager.playingMessageId
    val isVoicePlaybackPaused: StateFlow<Boolean> = voiceNoteManager.isPlaybackPaused
    val voicePlaybackSpeed: StateFlow<Float> = voiceNoteManager.playbackSpeed
    val voicePlaybackProgress: StateFlow<Float> = voiceNoteManager.playbackProgress
    val voicePlaybackPositionSec: StateFlow<Int> = voiceNoteManager.playbackPositionSec
    val voicePlaybackDurationSec: StateFlow<Int> = voiceNoteManager.playbackDurationSec
    val activeVoicePlayback: StateFlow<ActiveVoicePlayback?> = voiceNoteManager.activeVoiceMeta

    fun cycleVoicePlaybackSpeed() {
        voiceNoteManager.cyclePlaybackSpeed()
    }

    private var recordingTimerJob: Job? = null
    private var playbackProgressJob: Job? = null
    private var typingDebounceJob: Job? = null
    private var globalSearchJob: Job? = null
    private var callMediaObserverJob: Job? = null
    private var callTimerJob: Job? = null
    private var callRingTimeoutJob: Job? = null
    private var callQualityMonitorJob: Job? = null

    private var activeCallCoordinatedId: String? = null
    private var activeCallCoordinatedStatus: String? = null
    private var activeCallSessionKey: SecretKey? = null
    private var txAudioSeq: Long = 0L
    private var txVideoSeq: Long = 0L
    private var txStateSeq: Long = 0L
    private var rxAudioSeq: Long = -1L
    private var rxVideoSeq: Long = -1L
    private var rxStateSeq: Long = -1L
    @Volatile
    private var lastVideoTxMs: Long = 0L
    @Volatile
    private var lastRemoteCallPacketMs: Long = 0L

    private val inFlightOutboxIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    @Volatile
    private var isAppInForeground: Boolean = true
    private var chatsNotificationHydrated: Boolean = false
    private val lastNotifiedChatTs = mutableMapOf<String, Long>()
    private var lastNotifiedCallId: String? = null
    private var reportsNotificationHydrated: Boolean = false
    private val knownReportIds = mutableSetOf<String>()

    fun setAppInForeground(foreground: Boolean) {
        isAppInForeground = foreground
        if (foreground) {
            _selectedChatId.value?.let { notificationManager.cancelChatNotification(it) }
        }
    }

    fun sendTestNotification() {
        val posted = notificationManager.sendTestNotification(
            stealthMode = userAccount.value?.stealthMode ?: false,
        )
        _statusBanner.value = if (posted) {
            "Test notification sent — check your notification shade"
        } else {
            "Enable notification permission to receive alerts"
        }
    }

    private fun startNotificationWatchers() {
        viewModelScope.launch {
            chatsState.collect { state ->
                val list = (state as? UiState.Success)?.data ?: return@collect
                if (!chatsNotificationHydrated) {
                    list.forEach { item ->
                        lastNotifiedChatTs[item.thread.id] = item.thread.lastMessageAtMs
                    }
                    chatsNotificationHydrated = true
                    return@collect
                }
                val stealth = userAccount.value?.stealthMode ?: false
                list.forEach { item ->
                    val chatId = item.thread.id
                    val ts = item.thread.lastMessageAtMs
                    val prevTs = lastNotifiedChatTs[chatId] ?: 0L
                    if (ts > prevTs) {
                        lastNotifiedChatTs[chatId] = ts
                        val isIncoming = item.thread.lastSenderUid.isNotBlank() &&
                            item.thread.lastSenderUid != currentUserId
                        val isViewingNow = isAppInForeground && _selectedChatId.value == chatId
                        if (isIncoming && !item.isVault && !item.isMuted && !item.isBlocked && !isViewingNow) {
                            val isOfficial = item.thread.peerName == OFFICIAL_ADMIN_SENDER ||
                                item.title == OFFICIAL_ADMIN_SENDER
                            notificationManager.notifyIncomingMessage(
                                chatId = chatId,
                                chatTitle = item.title,
                                senderName = item.title,
                                rawPreview = item.decryptedPreview,
                                isGroup = item.isGroup,
                                isOfficial = isOfficial,
                                stealthMode = stealth,
                                timestampMs = ts,
                            )
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            activeCallSession.collect { call ->
                if (call != null && call.status == "ringing" && call.callerUid != currentUserId) {
                    if (lastNotifiedCallId != call.id) {
                        lastNotifiedCallId = call.id
                        notificationManager.notifyIncomingCall(
                            callId = call.id,
                            callerName = call.callerName,
                            callType = call.callType,
                        )
                    }
                } else {
                    lastNotifiedCallId?.let {
                        notificationManager.cancelCallNotification(it)
                        lastNotifiedCallId = null
                    }
                }
            }
        }

        if (isManisoftAdmin) {
            viewModelScope.launch {
                userReports.collect { reports ->
                    if (!reportsNotificationHydrated) {
                        if (reports.isNotEmpty()) {
                            knownReportIds.addAll(reports.map { it.id })
                            reportsNotificationHydrated = true
                        }
                        return@collect
                    }
                    reports.forEach { report ->
                        if (report.id !in knownReportIds) {
                            knownReportIds.add(report.id)
                            if (report.status == "open") {
                                notificationManager.notifyAdminNewReport(
                                    reportId = report.id,
                                    reportedName = report.reportedName,
                                    reason = report.reason,
                                )
                            }
                        }
                    }
                }
            }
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

    val isManisoftAdmin: Boolean
        get() {
            val user = Firebase.auth.currentUser
            return user?.email?.equals(MANISOFT_ADMIN_EMAIL, ignoreCase = true) == true &&
                user.isEmailVerified
        }

    val directoryState: StateFlow<UiState<List<DirectoryProfile>>> = repository.observeDirectory(currentUserId)
        .toUiState("Unable to load people directory")

    val adminDirectoryUsers: StateFlow<List<DirectoryProfile>> = (
        if (isManisoftAdmin) {
            repository.observeAllDirectoryForAdmin(currentUserId)
        } else {
            repository.observeDirectory(currentUserId)
        }
    ).safeCatchDefault(emptyList(), "adminDirectoryUsers")

    val userReports: StateFlow<List<UserReport>> = repository.observeReports(currentUserId, isManisoftAdmin)
        .safeCatchDefault(emptyList(), "userReports")

    val adminAuditLogs: StateFlow<List<com.example.data.AdminAuditEvent>> =
        repository.observeAdminAuditLogs(currentUserId, isManisoftAdmin)
            .safeCatchDefault(emptyList(), "adminAuditLogs")

    val adminGroups: StateFlow<List<ChatThread>> =
        repository.observeAllGroupsForAdmin(currentUserId, isManisoftAdmin)
            .safeCatchDefault(emptyList(), "adminGroups")

    val adminGroupInvites: StateFlow<List<GroupInvite>> =
        repository.observeAllGroupInvitesForAdmin(currentUserId, isManisoftAdmin)
            .safeCatchDefault(emptyList(), "adminGroupInvites")

    val adminAllCalls: StateFlow<List<CallSession>> =
        repository.observeAllCallsForAdmin(currentUserId, isManisoftAdmin)
            .safeCatchDefault(emptyList(), "adminAllCalls")

    val myCallInvites: StateFlow<List<CallInvite>> =
        repository.observeMyCallInvites(currentUserId)
            .safeCatchDefault(emptyList(), "myCallInvites")

    val adminCallInvites: StateFlow<List<CallInvite>> =
        repository.observeAllCallInvitesForAdmin(currentUserId, isManisoftAdmin)
            .safeCatchDefault(emptyList(), "adminCallInvites")

    val platformConfig: StateFlow<PlatformConfig> = repository.observePlatformConfig(currentUserId)
        .safeCatchDefault(PlatformConfig(), "platformConfig")

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> = combine(
        repository.observeActiveStatuses(currentUserId),
        userAccount,
    ) { statuses, account ->
        val blockedSet = account?.blockedUids?.toSet().orEmpty()
        if (blockedSet.isEmpty()) statuses
        else statuses.filter { it.userId == currentUserId || it.userId !in blockedSet }
    }.toUiState("Unable to load updates")

    val adminChannels: StateFlow<List<BroadcastChannel>> = repository.observeChannels()
        .safeCatchDefault(emptyList(), "adminChannels")

    val channelsState: StateFlow<UiState<List<BroadcastChannel>>> = repository.observeChannels()
        .map { list ->
            if (isManisoftAdmin) list
            else list.filter { !it.suspended || it.ownerUid == currentUserId }
        }
        .toUiState("Unable to load channels")

    private val _activeChannelId = MutableStateFlow<String?>(null)
    val activeChannelId: StateFlow<String?> = _activeChannelId.asStateFlow()

    private val _isPublishingChannelPost = MutableStateFlow(false)
    val isPublishingChannelPost: StateFlow<Boolean> = _isPublishingChannelPost.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeChannelPostsState: StateFlow<UiState<List<ChannelPost>>> = _activeChannelId
        .flatMapLatest { channelId ->
            if (channelId.isNullOrBlank()) {
                flowOf<UiState<List<ChannelPost>>>(UiState.Success(emptyList()))
            } else {
                repository.observeChannelPosts(channelId)
                    .map<List<ChannelPost>, UiState<List<ChannelPost>>> { UiState.Success(it) }
                    .onStart { emit(UiState.Loading) }
                    .catch { err -> emit(UiState.Error(err.localizedMessage ?: "Unable to load channel feed")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Success(emptyList()))

    val callsState: StateFlow<UiState<List<CallSession>>> = repository.observeCalls(currentUserId)
        .toUiState("Unable to load calls")

    val chatsState: StateFlow<UiState<List<ChatListItem>>> = combine(
        repository.observeChats(currentUserId),
        directoryState,
        userAccount,
        _identityKeys,
    ) { threads, dirState, account, keys ->
        val directoryByUid = (dirState as? UiState.Success)?.data?.associateBy { it.userId }.orEmpty()
        val pinnedSet = account?.pinnedChatIds?.toSet().orEmpty()
        val mutedSet = account?.mutedChatIds?.toSet().orEmpty()
        val blockedSet = account?.blockedUids?.toSet().orEmpty()
        threads.map { thread ->
            mapThreadToChatListItem(thread, directoryByUid, pinnedSet, mutedSet, blockedSet, keys)
        }.sortedWith(
            compareByDescending<ChatListItem> { it.isPinned }
                .thenByDescending { it.thread.lastMessageAtMs }
        )
    }.toUiState("Unable to load chats")

    val activeCallSession: StateFlow<CallSession?> = combine(
        callsState,
        userAccount,
        platformConfig,
        chatsState,
        matchedContactsOnElzi,
    ) { state, account, config, chatsUi, matchedContacts ->
        val nowMs = System.currentTimeMillis()
        val blockedSet = account?.blockedUids?.toSet().orEmpty()
        val silenceUnknown = (account?.silenceUnknownCallers == true) || config.enforceAntiSpamShield
        val knownContactUids = buildSet {
            (chatsUi as? UiState.Success)?.data.orEmpty()
                .filter { !it.isVault && !it.isGroup && !it.isBlocked && it.peerUid.isNotBlank() }
                .forEach { add(it.peerUid) }
            matchedContacts.forEach { add(it.profile.userId) }
        }
        (state as? UiState.Success)?.data?.firstOrNull { call ->
            val eligible = when (call.status) {
                "connected" -> true
                // Ignore abandoned stale ringing docs older than 90 seconds so dead calls never trap UI
                "ringing" -> (nowMs - call.createdAtMs) < 90_000L
                else -> false
            }
            if (!eligible) false
            else !shouldSuppressIncomingCall(
                call = call,
                currentUserId = currentUserId,
                blockedUids = blockedSet,
                silenceUnknownCallers = silenceUnknown,
                knownContactUids = knownContactUids,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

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
                                    messageParticipantUids = msg.participantUids,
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
                                    mediaChunkCount = (msg.mediaChunkCount ?: 0L).toInt(),
                                    mediaSizeBytes = msg.mediaSizeBytes ?: 0L,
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
                                    replyToId = msg.replyToId,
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
                    .let { remoteFlow ->
                        combine(remoteFlow, _pendingMessages, OfflineOutboxStore.items) { remoteState, pendingMap, outboxAll ->
                            val pendingForChat = pendingMap[chatItem.thread.id].orEmpty()
                            val senderLabel = ownProfile.value?.displayName?.ifBlank { "Elzi User" } ?: "Elzi User"
                            val outboxForChat = outboxAll
                                .filter { it.ownerUid == currentUserId && it.chatId == chatItem.thread.id }
                                .map { queued ->
                                    DecryptedMessage(
                                        id = queued.id,
                                        chatId = queued.chatId,
                                        senderUid = currentUserId,
                                        senderName = senderLabel,
                                        messageType = "text",
                                        plaintext = queued.plaintext,
                                        decryptedMediaBytes = null,
                                        mediaWidth = 0,
                                        mediaHeight = 0,
                                        mediaMimeType = "",
                                        mediaFileName = "",
                                        mediaDurationSec = 0,
                                        replyToSender = queued.replyToSender,
                                        replyToSnippet = queued.replyToSnippet,
                                        reactions = emptyMap(),
                                        edited = false,
                                        forwarded = queued.forwarded,
                                        readBy = listOf(currentUserId),
                                        deleted = false,
                                        pendingSync = !queued.failed,
                                        encryptedVerified = true,
                                        createdAtMs = queued.createdAtMs,
                                        replyToId = queued.replyToId,
                                        sendFailed = queued.failed,
                                        sendError = queued.errorMessage,
                                    )
                                }
                            val localOverlay = (outboxForChat + pendingForChat).distinctBy { it.id }
                            if (localOverlay.isEmpty()) {
                                remoteState
                            } else if (remoteState is UiState.Success) {
                                val syncedIds = remoteState.data.mapTo(HashSet()) { it.id }
                                val stillPending = localOverlay.filterNot { it.id in syncedIds }
                                if (stillPending.isEmpty()) {
                                    remoteState
                                } else {
                                    UiState.Success((remoteState.data + stillPending).sortedBy { it.createdAtMs })
                                }
                            } else {
                                remoteState
                            }
                        }
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val queuedOutboxCount: StateFlow<Int> = OfflineOutboxStore.items
        .map { list -> list.count { it.ownerUid == currentUserId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    // CRITICAL: Keep init strictly AFTER every StateFlow property declaration so
    // Dispatchers.Main.immediate collectors never see uninitialized (null) StateFlows.
    init {
        viewModelScope.launch {
            repository.bootstrapAuthenticatedUser(_identityKeys.value, cryptoManager)
                .onSuccess { resolvedKeys ->
                    _identityKeys.value = resolvedKeys
                }
                .onFailure { Log.w(TAG, "Bootstrap warning: ${it.localizedMessage}") }
        }
        startNotificationWatchers()
        startCallMediaCoordinator()
        startOfflineOutboxAutoFlusher()
        voiceNoteManager.onPlaybackCompleted = { completedId, completedChatId ->
            viewModelScope.launch {
                autoChainNextVoiceNote(completedId, completedChatId)
            }
        }
    }

    fun selectChat(chatId: String?) {
        _selectedChatId.value = chatId
        if (!chatId.isNullOrBlank()) {
            notificationManager.cancelChatNotification(chatId)
        }
    }

    fun jumpToChatMessage(chatId: String, messageId: String) {
        _pendingJumpToMessageId.value = messageId
        _selectedChatId.value = chatId
        notificationManager.cancelChatNotification(chatId)
    }

    fun clearPendingJumpMessage() {
        _pendingJumpToMessageId.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        globalSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _globalSearchResults.value = emptyList()
            _isSearchingGlobal.value = false
            return
        }
        globalSearchJob = viewModelScope.launch {
            _isSearchingGlobal.value = true
            delay(220L)
            val chats = (chatsState.value as? UiState.Success)?.data.orEmpty()
            val lockedIds = com.example.data.ChatLockStore.lockedChatIds.value
            val keys = _identityKeys.value
            val qLower = trimmed.lowercase()
            val matches = mutableListOf<com.example.data.GlobalSearchMatch>()

            chats.filter { it.thread.id !in lockedIds }.take(18).forEach { chat ->
                val encryptedMsgs = repository.fetchRecentMessagesForChat(chat.thread.id, 30L)
                for (msg in encryptedMsgs) {
                    if (msg.deleted || msg.ciphertext.isBlank() || msg.iv.isBlank()) continue
                    val candidateKeys = buildCandidateSessionKeys(
                        thread = chat.thread,
                        livePeerPublicKey = chat.peerPublicKey,
                        messageSenderPublicKey = msg.senderPublicKey,
                        keys = keys,
                        messageParticipantUids = msg.participantUids,
                    )
                    var decrypted: String? = null
                    for (k in candidateKeys) {
                        decrypted = cryptoManager.decryptText(msg.ciphertext, msg.iv, k)
                        if (decrypted != null) break
                    }
                    if (decrypted.isNullOrBlank()) continue
                    // Privacy guard: never surface hidden secrets from Burn-After-Reading or Whisper messages
                    if (ElziMessageFormatter.parseBurnMessage(decrypted) != null ||
                        ElziMessageFormatter.parseWhisper(decrypted) != null ||
                        ElziMessageFormatter.isViewOnceCaption(decrypted)
                    ) continue

                    val searchableText = ElziMessageFormatter.formatChatListPreview(decrypted)
                    if (searchableText.lowercase().contains(qLower) || decrypted.lowercase().contains(qLower)) {
                        matches.add(
                            com.example.data.GlobalSearchMatch(
                                chatId = chat.thread.id,
                                chatTitle = chat.title,
                                messageId = msg.id,
                                senderName = sanitizeLegacyBrandText(msg.senderName),
                                snippet = searchableText.take(140),
                                createdAtMs = msg.createdAtMs,
                                avatarColorIndex = chat.avatarColorIndex,
                                isGroup = chat.isGroup,
                                isVault = chat.isVault,
                            )
                        )
                    }
                }
            }
            _globalSearchResults.value = matches.sortedByDescending { it.createdAtMs }.take(30)
            _isSearchingGlobal.value = false
        }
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

    fun updateGroupSettings(
        chat: ChatThread,
        groupName: String,
        groupColor: Int,
        groupDescription: String,
        adminOnlyPosting: Boolean,
        groupSlowModeSeconds: Long,
    ) {
        viewModelScope.launch {
            repository.updateGroupSettings(
                chatId = chat.id,
                groupName = groupName,
                groupColor = groupColor,
                groupDescription = groupDescription,
                adminOnlyPosting = adminOnlyPosting,
                groupSlowModeSeconds = groupSlowModeSeconds,
            ).onSuccess {
                _statusBanner.value = "Group settings updated"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Only group admins can update settings"
            }
        }
    }

    fun toggleGroupMemberAdmin(chat: ChatThread, targetUid: String, targetName: String) {
        if (targetUid == chat.creatorUid) {
            _statusBanner.value = "Group creator always keeps admin privileges"
            return
        }
        val currentAdmins = chat.effectiveAdminUids
        val alreadyAdmin = targetUid in currentAdmins
        val nextAdmins = if (alreadyAdmin) {
            currentAdmins.filterNot { it == targetUid }
        } else {
            (currentAdmins + targetUid).distinct()
        }
        viewModelScope.launch {
            repository.updateGroupMembersAndAdmins(
                chatId = chat.id,
                participantUids = chat.participantUids,
                adminUids = nextAdmins,
            ).onSuccess {
                _statusBanner.value = if (alreadyAdmin) {
                    "Removed admin role from $targetName"
                } else {
                    "Promoted $targetName to Group Admin"
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Unable to update admin role"
            }
        }
    }

    fun addGroupMembers(chat: ChatThread, newMembers: List<DirectoryProfile>) {
        if (newMembers.isEmpty()) return
        val nextParticipants = (chat.participantUids + newMembers.map { it.userId }).distinct().take(20)
        viewModelScope.launch {
            repository.updateGroupMembersAndAdmins(
                chatId = chat.id,
                participantUids = nextParticipants,
                adminUids = chat.effectiveAdminUids,
            ).onSuccess {
                val addedCount = (nextParticipants.size - chat.participantUids.size).coerceAtLeast(1)
                _statusBanner.value = "Added $addedCount ${if (addedCount == 1) "member" else "members"} to group"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Unable to add members"
            }
        }
    }

    fun removeGroupMember(chat: ChatThread, targetUid: String, targetName: String) {
        if (targetUid == chat.creatorUid) {
            _statusBanner.value = "Group creator cannot be removed"
            return
        }
        val nextParticipants = chat.participantUids.filterNot { it == targetUid }
        if (nextParticipants.isEmpty()) return
        val nextAdmins = chat.effectiveAdminUids.filter { it in nextParticipants }
        viewModelScope.launch {
            repository.updateGroupMembersAndAdmins(
                chatId = chat.id,
                participantUids = nextParticipants,
                adminUids = nextAdmins,
            ).onSuccess {
                _statusBanner.value = "Removed $targetName from group"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Unable to remove member"
            }
        }
    }

    fun leaveGroup(chat: ChatThread) {
        viewModelScope.launch {
            repository.leaveGroupChat(chat)
                .onSuccess {
                    if (_selectedChatId.value == chat.id) {
                        _selectedChatId.value = null
                    }
                    _statusBanner.value = "Left ${chat.groupName ?: "group"}"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Unable to leave group"
                }
        }
    }

    // --- ENCRYPTED MESSAGING ---

    private val lastSentByChatMs = mutableMapOf<String, Long>()

    val isCurrentUserSuspended: Boolean
        get() = !isManisoftAdmin && (currentUserId in platformConfig.value.suspendedUids)

    private fun isBlockedByGroupAdminLock(chatItem: ChatListItem): Boolean {
        return chatItem.isGroup &&
            chatItem.thread.isAdminOnlyPosting &&
            !chatItem.thread.isUserGroupAdmin(currentUserId) &&
            !isManisoftAdmin
    }

    private fun checkSlowModeRemainingSec(chatItem: ChatListItem): Int {
        if (isManisoftAdmin || chatItem.isVault) return 0
        if (chatItem.isGroup && chatItem.thread.isUserGroupAdmin(currentUserId) && platformConfig.value.slowModeSeconds <= 0L) {
            return 0
        }
        val slowSec = maxOf(platformConfig.value.slowModeSeconds, chatItem.thread.effectiveGroupSlowModeSeconds)
        if (slowSec <= 0L) return 0
        val lastMs = lastSentByChatMs[chatItem.thread.id] ?: return 0
        val elapsedMs = System.currentTimeMillis() - lastMs
        val remainingMs = (slowSec * 1000L) - elapsedMs
        return if (remainingMs > 0L) ((remainingMs + 999L) / 1000L).toInt() else 0
    }

    fun sendTextMessage(
        chatItem: ChatListItem,
        plaintext: String,
        replyTo: ReplyContext? = null,
        forwarded: Boolean = false,
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if (cfg.maintenanceMode && !isManisoftAdmin) {
            _statusBanner.value = "Elzi is in temporary maintenance mode"
            return
        }
        if (isPeerBlocked(chatItem)) {
            _statusBanner.value = "Unblock ${chatItem.title} to send messages"
            return
        }
        if (isBlockedByGroupAdminLock(chatItem)) {
            _statusBanner.value = "Only group admins can send messages in this group"
            return
        }
        val waitSec = checkSlowModeRemainingSec(chatItem)
        if (waitSec > 0) {
            _statusBanner.value = "Slow mode active — please wait ${waitSec}s before sending"
            return
        }
        val cleanText = plaintext.trim()
        if (cleanText.isEmpty()) return
        val me = ownProfile.value ?: DirectoryProfile(
            userId = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Elzi User",
            publicKey = _identityKeys.value.publicKeyBase64,
        )
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys)
        val clientId = "msg_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val nowMs = System.currentTimeMillis()
        lastSentByChatMs[chatItem.thread.id] = nowMs

        val queuedItem = QueuedOutboxMessage(
            id = clientId,
            ownerUid = currentUserId,
            chatId = chatItem.thread.id,
            plaintext = cleanText,
            replyToId = replyTo?.messageId,
            replyToSender = replyTo?.senderName,
            replyToSnippet = replyTo?.snippet,
            forwarded = forwarded,
            createdAtMs = nowMs,
            failed = false,
            errorMessage = null,
        )
        OfflineOutboxStore.enqueue(appContext, queuedItem)

        if (!isOnline.value) {
            _statusBanner.value = "Offline — message queued & will auto-send when back online"
            return
        }

        if (!inFlightOutboxIds.add(clientId)) return
        viewModelScope.launch {
            try {
                repository.sendEncryptedText(
                    chat = chatItem.thread,
                    sender = me,
                    plaintext = cleanText,
                    sessionKey = sessionKey,
                    cryptoManager = cryptoManager,
                    replyTo = replyTo,
                    forwarded = forwarded,
                    senderPublicKey = keys.publicKeyBase64,
                    clientMessageId = clientId,
                ).onSuccess {
                    OfflineOutboxStore.remove(appContext, clientId)
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to send message"
                    OfflineOutboxStore.markFailed(appContext, clientId, msg)
                    _statusBanner.value = "Message saved in outbox — tap Retry when ready"
                }
            } finally {
                inFlightOutboxIds.remove(clientId)
            }
        }
    }

    fun retryQueuedMessage(chatItem: ChatListItem, messageId: String) {
        val queued = OfflineOutboxStore.forOwner(currentUserId).firstOrNull { it.id == messageId } ?: return
        if (!isOnline.value) {
            OfflineOutboxStore.markRetrying(appContext, messageId)
            _statusBanner.value = "Waiting for network — will auto-send on reconnect"
            return
        }
        val me = ownProfile.value ?: DirectoryProfile(
            userId = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Elzi User",
            publicKey = _identityKeys.value.publicKeyBase64,
        )
        if (!inFlightOutboxIds.add(messageId)) return
        OfflineOutboxStore.markRetrying(appContext, messageId)
        val replyCtx = if (!queued.replyToId.isNullOrBlank() && !queued.replyToSender.isNullOrBlank()) {
            ReplyContext(
                messageId = queued.replyToId,
                senderName = queued.replyToSender,
                snippet = queued.replyToSnippet.orEmpty(),
            )
        } else null
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys)
        viewModelScope.launch {
            try {
                repository.sendEncryptedText(
                    chat = chatItem.thread,
                    sender = me,
                    plaintext = queued.plaintext,
                    sessionKey = sessionKey,
                    cryptoManager = cryptoManager,
                    replyTo = replyCtx,
                    forwarded = queued.forwarded,
                    senderPublicKey = keys.publicKeyBase64,
                    clientMessageId = queued.id,
                ).onSuccess {
                    OfflineOutboxStore.remove(appContext, queued.id)
                    _statusBanner.value = "Message delivered"
                }.onFailure { err ->
                    OfflineOutboxStore.markFailed(appContext, queued.id, err.localizedMessage ?: "Retry failed")
                }
            } finally {
                inFlightOutboxIds.remove(messageId)
            }
        }
    }

    fun discardQueuedMessage(messageId: String) {
        OfflineOutboxStore.remove(appContext, messageId)
        dequeuePendingMessage(_selectedChatId.value.orEmpty(), messageId)
        _statusBanner.value = "Unsent message discarded"
    }

    private fun startOfflineOutboxAutoFlusher() {
        viewModelScope.launch {
            combine(isOnline, ownProfile, chatsState) { online, profile, chatsUi ->
                Triple(online, profile, (chatsUi as? UiState.Success)?.data.orEmpty())
            }.collect { (online, profile, chats) ->
                if (!online || chats.isEmpty()) return@collect
                val queued = OfflineOutboxStore.forOwner(currentUserId)
                if (queued.isEmpty()) return@collect
                val sender = profile ?: DirectoryProfile(
                    userId = currentUserId,
                    displayName = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Elzi User",
                    publicKey = _identityKeys.value.publicKeyBase64,
                )
                var deliveredCount = 0
                for (item in queued) {
                    val targetChat = chats.firstOrNull { it.thread.id == item.chatId } ?: continue
                    if (!inFlightOutboxIds.add(item.id)) continue
                    try {
                        OfflineOutboxStore.markRetrying(appContext, item.id)
                        val replyCtx = if (!item.replyToId.isNullOrBlank() && !item.replyToSender.isNullOrBlank()) {
                            ReplyContext(
                                messageId = item.replyToId,
                                senderName = item.replyToSender,
                                snippet = item.replyToSnippet.orEmpty(),
                            )
                        } else null
                        val keys = _identityKeys.value
                        val sessionKey = resolveSessionKey(targetChat.thread, targetChat.peerPublicKey, keys)
                        val res = repository.sendEncryptedText(
                            chat = targetChat.thread,
                            sender = sender,
                            plaintext = item.plaintext,
                            sessionKey = sessionKey,
                            cryptoManager = cryptoManager,
                            replyTo = replyCtx,
                            forwarded = item.forwarded,
                            senderPublicKey = keys.publicKeyBase64,
                            clientMessageId = item.id,
                        )
                        if (res.isSuccess) {
                            OfflineOutboxStore.remove(appContext, item.id)
                            deliveredCount++
                        } else {
                            OfflineOutboxStore.markFailed(
                                appContext,
                                item.id,
                                res.exceptionOrNull()?.localizedMessage ?: "Delivery failed",
                            )
                        }
                    } finally {
                        inFlightOutboxIds.remove(item.id)
                    }
                }
                if (deliveredCount > 0) {
                    _statusBanner.value = "Back online • Delivered $deliveredCount queued ${if (deliveredCount == 1) "message" else "messages"}"
                }
            }
        }
    }

    fun sendBurnMessage(
        chatItem: ChatListItem,
        durationSec: Int,
        plaintext: String,
        replyTo: ReplyContext? = null,
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        if (!platformConfig.value.allowBurnMessages && !isManisoftAdmin) {
            _statusBanner.value = "Burn-After-Reading messages are currently paused by Mani\$oft"
            return
        }
        val encoded = ElziMessageFormatter.encodeBurnMessage(durationSec, plaintext)
        sendTextMessage(chatItem, encoded, replyTo = replyTo, forwarded = false)
    }

    private fun enqueuePendingMessage(chatId: String, msg: DecryptedMessage) {
        val current = _pendingMessages.value.toMutableMap()
        val list = current[chatId].orEmpty() + msg
        current[chatId] = list
        _pendingMessages.value = current
    }

    private fun dequeuePendingMessage(chatId: String, msgId: String) {
        val current = _pendingMessages.value.toMutableMap()
        val remaining = current[chatId].orEmpty().filterNot { it.id == msgId }
        if (remaining.isEmpty()) current.remove(chatId) else current[chatId] = remaining
        _pendingMessages.value = current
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

    fun sendTicTacToeGame(chatItem: ChatListItem) {
        val me = ownProfile.value ?: return
        val encoded = ElziMessageFormatter.encodeTicTacToe(me.userId, me.displayName)
        sendTextMessage(chatItem, encoded, replyTo = null, forwarded = false)
    }

    fun sendBillSplit(
        chatItem: ChatListItem,
        title: String,
        currency: String,
        totalAmount: Double,
        splitCount: Int,
    ) {
        val encoded = ElziMessageFormatter.encodeBillSplit(title, currency, totalAmount, splitCount)
        sendTextMessage(chatItem, encoded, replyTo = null, forwarded = false)
    }

    fun sendCountdown(
        chatItem: ChatListItem,
        title: String,
        targetEpochMs: Long,
    ) {
        val encoded = ElziMessageFormatter.encodeCountdown(title, targetEpochMs)
        sendTextMessage(chatItem, encoded, replyTo = null, forwarded = false)
    }

    fun sendQuiz(
        chatItem: ChatListItem,
        question: String,
        options: List<String>,
        correctIndex: Int,
    ) {
        val encoded = ElziMessageFormatter.encodeQuiz(question, options, correctIndex)
        sendTextMessage(chatItem, encoded, replyTo = null, forwarded = false)
    }

    fun broadcastTextMessage(targets: List<ChatListItem>, plaintext: String) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowBroadcasts) && !isManisoftAdmin) {
            _statusBanner.value = "Multi-chat broadcasts are temporarily paused by Mani\$oft"
            return
        }
        val clean = plaintext.trim()
        if (clean.isEmpty() || targets.isEmpty()) return
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        viewModelScope.launch {
            var sentCount = 0
            targets.forEach { target ->
                val sessionKey = resolveSessionKey(target.thread, target.peerPublicKey, keys)
                repository.sendEncryptedText(
                    target.thread,
                    me,
                    clean,
                    sessionKey,
                    cryptoManager,
                    null,
                    false,
                    keys.publicKeyBase64,
                ).onSuccess { sentCount++ }
            }
            if (sentCount > 0) {
                _statusBanner.value = "Broadcast sent to $sentCount ${if (sentCount == 1) "chat" else "chats"}"
            }
        }
    }

    fun sendPhotoFromUri(chatItem: ChatListItem, uri: Uri, caption: String, replyTo: ReplyContext? = null) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        if (platformConfig.value.maintenanceMode && !isManisoftAdmin) {
            _statusBanner.value = "Elzi is in temporary maintenance mode"
            return
        }
        if (!platformConfig.value.allowMediaUploads && !isManisoftAdmin) {
            _statusBanner.value = "Photo & file uploads are temporarily paused by Mani\$oft"
            return
        }
        if (isPeerBlocked(chatItem)) {
            _statusBanner.value = "Unblock ${chatItem.title} to send photos"
            return
        }
        if (isBlockedByGroupAdminLock(chatItem)) {
            _statusBanner.value = "Only group admins can send messages in this group"
            return
        }
        val waitSec = checkSlowModeRemainingSec(chatItem)
        if (waitSec > 0) {
            _statusBanner.value = "Slow mode active — please wait ${waitSec}s before sending"
            return
        }
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        lastSentByChatMs[chatItem.thread.id] = System.currentTimeMillis()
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
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        if (platformConfig.value.maintenanceMode && !isManisoftAdmin) {
            _statusBanner.value = "Elzi is in temporary maintenance mode"
            return
        }
        if (!platformConfig.value.allowMediaUploads && !isManisoftAdmin) {
            _statusBanner.value = "Photo & file uploads are temporarily paused by Mani\$oft"
            return
        }
        if (isPeerBlocked(chatItem)) {
            _statusBanner.value = "Unblock ${chatItem.title} to send photos"
            return
        }
        if (isBlockedByGroupAdminLock(chatItem)) {
            _statusBanner.value = "Only group admins can send messages in this group"
            return
        }
        val waitSec = checkSlowModeRemainingSec(chatItem)
        if (waitSec > 0) {
            _statusBanner.value = "Slow mode active — please wait ${waitSec}s before sending"
            return
        }
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        lastSentByChatMs[chatItem.thread.id] = System.currentTimeMillis()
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
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        if (platformConfig.value.maintenanceMode && !isManisoftAdmin) {
            _statusBanner.value = "Elzi is in temporary maintenance mode"
            return
        }
        if (!platformConfig.value.allowMediaUploads && !isManisoftAdmin) {
            _statusBanner.value = "Photo & file uploads are temporarily paused by Mani\$oft"
            return
        }
        if (isPeerBlocked(chatItem)) {
            _statusBanner.value = "Unblock ${chatItem.title} to send files"
            return
        }
        if (isBlockedByGroupAdminLock(chatItem)) {
            _statusBanner.value = "Only group admins can send messages in this group"
            return
        }
        val waitSec = checkSlowModeRemainingSec(chatItem)
        if (waitSec > 0) {
            _statusBanner.value = "Slow mode active — please wait ${waitSec}s before sending"
            return
        }
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return
        lastSentByChatMs[chatItem.thread.id] = System.currentTimeMillis()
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

    fun sendVideoFromUri(
        chatItem: ChatListItem,
        uri: Uri,
        caption: String,
        startMs: Long,
        endMs: Long,
        replyTo: ReplyContext? = null,
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if (cfg.maintenanceMode && !isManisoftAdmin) {
            _statusBanner.value = "Elzi is in temporary maintenance mode"
            return
        }
        if (!cfg.allowMediaUploads && !isManisoftAdmin) {
            _statusBanner.value = "Photo & file uploads are temporarily paused by Mani\$oft"
            return
        }
        if (!cfg.allowVideoMessages && !isManisoftAdmin) {
            _statusBanner.value = "Video messages are temporarily paused by Mani\$oft"
            return
        }
        if (isPeerBlocked(chatItem)) {
            _statusBanner.value = "Unblock ${chatItem.title} to send videos"
            return
        }
        if (isBlockedByGroupAdminLock(chatItem)) {
            _statusBanner.value = "Only group admins can send messages in this group"
            return
        }
        val waitSec = checkSlowModeRemainingSec(chatItem)
        if (waitSec > 0) {
            _statusBanner.value = "Slow mode active — please wait ${waitSec}s before sending"
            return
        }
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        val maxSec = cfg.effectiveMaxVideoMessageSeconds
        lastSentByChatMs[chatItem.thread.id] = System.currentTimeMillis()
        viewModelScope.launch {
            _isSendingMedia.value = true
            _statusBanner.value = "Preparing & trimming video…"
            mediaProcessor.prepareVideoMessageFromUri(
                uri = uri,
                startMs = startMs,
                endMs = endMs,
                maxDurationSec = maxSec,
                dataSaverEnabled = dataSaver,
            )
                .onSuccess { preparedVideo ->
                    _statusBanner.value = "Encrypting ${preparedVideo.durationSec}s video (AES-256-GCM)…"
                    repository.sendEncryptedVideo(
                        chat = chatItem.thread,
                        sender = me,
                        video = preparedVideo,
                        caption = caption,
                        sessionKey = sessionKey,
                        cryptoManager = cryptoManager,
                        replyTo = replyTo,
                        senderPublicKey = keys.publicKeyBase64,
                    )
                        .onSuccess {
                            _statusBanner.value = "Encrypted video sent (${preparedVideo.durationSec}s)"
                        }
                        .onFailure {
                            _statusBanner.value = it.localizedMessage ?: "Failed to send video"
                        }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not prepare selected video"
                }
            _isSendingMedia.value = false
        }
    }

    suspend fun resolveEncryptedVideoFile(
        chatItem: ChatListItem,
        message: DecryptedMessage,
    ): File? = withContext(Dispatchers.IO) {
        if (message.messageType != "video" || message.deleted) return@withContext null
        val cacheDir = appContext?.cacheDir ?: return@withContext null
        val safeId = message.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val target = File(cacheDir, "elzi_chat_vid_${safeId}.mp4")
        if (target.exists() && target.length() > 0L) {
            return@withContext target
        }

        val chunks = repository.loadEncryptedVideoChunks(chatItem.thread.id, message.id)
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
            ?: return@withContext null

        val keys = _identityKeys.value
        val candidates = buildCandidateSessionKeys(
            thread = chatItem.thread,
            livePeerPublicKey = chatItem.peerPublicKey,
            messageSenderPublicKey = "",
            keys = keys,
            messageParticipantUids = chunks.first().participantUids.ifEmpty { chatItem.thread.participantUids },
        )

        var winningKey: SecretKey? = null
        val decryptedSlices = ArrayList<ByteArray>(chunks.size)
        for (candidate in candidates) {
            val firstDecrypted = cryptoManager.decryptBytes(chunks[0].ciphertext, chunks[0].iv, candidate)
            if (firstDecrypted != null) {
                winningKey = candidate
                decryptedSlices.add(firstDecrypted)
                break
            }
        }
        val activeKey = winningKey ?: return@withContext null
        for (i in 1 until chunks.size) {
            val slice = cryptoManager.decryptBytes(chunks[i].ciphertext, chunks[i].iv, activeKey)
                ?: return@withContext null
            decryptedSlices.add(slice)
        }
        val fullBytes = reassembleRawChunks(decryptedSlices)
        if (fullBytes.isEmpty()) return@withContext null

        return@withContext runCatching {
            val tmp = File(cacheDir, "elzi_chat_vid_${safeId}.tmp")
            tmp.writeBytes(fullBytes)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                target.writeBytes(fullBytes)
                tmp.delete()
            }
            target
        }.getOrNull()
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
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        if (platformConfig.value.maintenanceMode && !isManisoftAdmin) {
            _statusBanner.value = "Elzi is in temporary maintenance mode"
            return
        }
        if (!platformConfig.value.allowVoiceNotes && !isManisoftAdmin) {
            _statusBanner.value = "Voice notes are temporarily paused by Mani\$oft"
            return
        }
        playbackProgressJob?.cancel()
        voiceNoteManager.startRecording()
            .onSuccess {
                _isRecordingVoice.value = true
                _recordingSeconds.value = 0
                recordingTimerJob?.cancel()
                recordingTimerJob = viewModelScope.launch {
                    var activeElapsedMs = 0L
                    while (true) {
                        delay(120L)
                        if (!voiceNoteManager.isRecordingPaused.value) {
                            voiceNoteManager.sampleRecordingAmplitude()
                            activeElapsedMs += 120L
                            val sec = (activeElapsedMs / 1000L).toInt()
                            if (sec != _recordingSeconds.value) {
                                _recordingSeconds.value = sec
                            }
                            if (sec >= 44) break
                        }
                    }
                }
            }
            .onFailure { _statusBanner.value = it.localizedMessage ?: "Microphone unavailable" }
    }

    fun togglePauseVoiceRecording() {
        if (!_isRecordingVoice.value) return
        if (voiceNoteManager.isRecordingPaused.value) {
            voiceNoteManager.resumeRecording()
        } else {
            voiceNoteManager.pauseRecording()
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
        if (isCurrentUserSuspended) {
            voiceNoteManager.cancelRecording()
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        if (platformConfig.value.maintenanceMode && !isManisoftAdmin) {
            voiceNoteManager.cancelRecording()
            _statusBanner.value = "Elzi is in temporary maintenance mode"
            return
        }
        if (!platformConfig.value.allowVoiceNotes && !isManisoftAdmin) {
            voiceNoteManager.cancelRecording()
            _statusBanner.value = "Voice notes are temporarily paused by Mani\$oft"
            return
        }
        if (isBlockedByGroupAdminLock(chatItem)) {
            voiceNoteManager.cancelRecording()
            _statusBanner.value = "Only group admins can send messages in this group"
            return
        }
        val waitSec = checkSlowModeRemainingSec(chatItem)
        if (waitSec > 0) {
            voiceNoteManager.cancelRecording()
            _statusBanner.value = "Slow mode active — please wait ${waitSec}s before sending"
            return
        }
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, keys) ?: return
        lastSentByChatMs[chatItem.thread.id] = System.currentTimeMillis()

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
        val chatTitle = (chatsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.thread.id == message.chatId }
            ?.title
            ?: message.senderName
        val meta = ActiveVoicePlayback(
            messageId = message.id,
            chatId = message.chatId,
            chatTitle = chatTitle,
            senderName = message.senderName.ifBlank { "Voice Note" },
            durationSec = message.mediaDurationSec.coerceAtLeast(1),
        )
        voiceNoteManager.togglePlayback(message.id, bytes, meta)
            .onSuccess { startPlaybackProgressTicker() }
            .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not play voice note" }
    }

    fun togglePauseResumeVoicePlayback() {
        voiceNoteManager.pauseOrResumePlayback()
        if (voiceNoteManager.playingMessageId.value != null && !voiceNoteManager.isPlaybackPaused.value) {
            startPlaybackProgressTicker()
        }
    }

    fun seekVoicePlayback(fraction: Float) {
        voiceNoteManager.seekToFraction(fraction)
    }

    fun stopVoicePlayback() {
        playbackProgressJob?.cancel()
        voiceNoteManager.stopPlayback()
    }

    private fun startPlaybackProgressTicker() {
        playbackProgressJob?.cancel()
        playbackProgressJob = viewModelScope.launch {
            while (voiceNoteManager.playingMessageId.value != null) {
                voiceNoteManager.syncPlaybackProgress()
                delay(120L)
            }
        }
    }

    private fun autoChainNextVoiceNote(completedMessageId: String, completedChatId: String) {
        if (completedChatId.isBlank() || _selectedChatId.value != completedChatId) return
        val messages = (activeMessagesState.value as? UiState.Success)?.data ?: return
        val currentIdx = messages.indexOfFirst { it.id == completedMessageId }
        if (currentIdx < 0) return
        // Auto-chain to the very next voice note in sequence (only if immediately next non-deleted message is also a voice note)
        val nextMsg = messages.drop(currentIdx + 1).firstOrNull { !it.deleted } ?: return
        if (nextMsg.messageType == "audio" && nextMsg.decryptedMediaBytes != null) {
            toggleVoiceNotePlayback(nextMsg)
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

    fun playTicTacToeMove(message: DecryptedMessage, cellIndex: Int, symbol: String) {
        viewModelScope.launch {
            repository.playTicTacToeMove(message.chatId, message.id, message.reactions, cellIndex, symbol)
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
        if (active && GhostPrivacyStore.settings.value.hideTypingIndicator) return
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

    fun syncGhostPresence(appearOffline: Boolean) {
        viewModelScope.launch {
            repository.setOnlinePresence(!appearOffline)
            _statusBanner.value = if (appearOffline) {
                "Ghost Presence on — you now appear offline"
            } else {
                "Online presence restored"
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

    fun decryptSharedPins(chatItem: ChatListItem): List<DecryptedPinnedMessage> {
        val rawPins = chatItem.thread.pinnedMessages.orEmpty()
        if (rawPins.isEmpty()) return emptyList()
        val nowMs = System.currentTimeMillis()
        val keys = _identityKeys.value
        val candidates = buildCandidateSessionKeys(chatItem.thread, chatItem.peerPublicKey, "", keys)
        return rawPins
            .filter { pin -> pin.messageId.isNotBlank() && (pin.expiresAtMs <= 0L || pin.expiresAtMs > nowMs) }
            .sortedByDescending { it.pinnedAtMs }
            .map { pin ->
                val plain = candidates.firstNotNullOfOrNull { key ->
                    cryptoManager.decryptText(pin.ciphertext, pin.iv, key)
                }?.ifBlank { "Pinned message" } ?: "Encrypted pinned message"
                DecryptedPinnedMessage(
                    messageId = pin.messageId,
                    senderName = pin.senderName.ifBlank { "Member" },
                    pinnedByUid = pin.pinnedByUid,
                    pinnedByName = pin.pinnedByName.ifBlank { "Member" },
                    snippet = plain,
                    pinnedAtMs = pin.pinnedAtMs,
                    expiresAtMs = pin.expiresAtMs,
                    isShared = true,
                )
            }
    }

    fun pinMessageShared(
        chatItem: ChatListItem,
        message: DecryptedMessage,
        durationHours: Long, // 24L, 168L (7d), 720L (30d), or 0L (Forever)
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if (!cfg.allowSharedPins && !isManisoftAdmin) {
            _statusBanner.value = "Shared chat pins are temporarily paused by Mani\$oft"
            return
        }
        if (isBlockedByGroupAdminLock(chatItem)) {
            _statusBanner.value = "Only group admins can pin messages in this announcement group"
            return
        }
        val me = ownProfile.value ?: return
        val sessionKey = resolveSessionKey(chatItem.thread, chatItem.peerPublicKey, _identityKeys.value)
        val rawSnippet = ElziMessageFormatter.formatChatListPreview(
            message.plaintext.ifBlank {
                when (message.messageType) {
                    "image" -> "Photo"
                    "video" -> "Video"
                    "audio" -> "Voice message"
                    "file" -> message.mediaFileName.ifBlank { "Document" }
                    else -> "Message"
                }
            }
        ).take(140)
        val encrypted = cryptoManager.encryptText(rawSnippet, sessionKey) ?: run {
            _statusBanner.value = "Could not encrypt pinned preview"
            return
        }
        val nowMs = System.currentTimeMillis()
        val expiresAtMs = if (durationHours > 0L) nowMs + durationHours * 3_600_000L else 0L
        val maxPins = cfg.effectiveMaxPinnedMessages.coerceIn(1, 5)
        val newEntry = SharedPinnedMessage(
            messageId = message.id,
            senderName = message.senderName.take(60).ifBlank { "Member" },
            pinnedByUid = currentUserId,
            pinnedByName = me.displayName.take(60).ifBlank { "You" },
            ciphertext = encrypted.ciphertextBase64,
            iv = encrypted.ivBase64,
            pinnedAtMs = nowMs,
            expiresAtMs = expiresAtMs,
        )
        val activeExisting = chatItem.thread.pinnedMessages.orEmpty()
            .filter { it.messageId != message.id && (it.expiresAtMs <= 0L || it.expiresAtMs > nowMs) }
        val nextPins = (listOf(newEntry) + activeExisting).take(maxPins)
        viewModelScope.launch {
            repository.updateChatPinnedMessages(chatItem.thread.id, nextPins)
                .onSuccess {
                    val durLabel = when (durationHours) {
                        24L -> "24 hours"
                        168L -> "7 days"
                        720L -> "30 days"
                        else -> "forever"
                    }
                    _statusBanner.value = "Pinned for everyone ($durLabel)"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not pin message"
                }
        }
    }

    fun unpinMessageShared(chatItem: ChatListItem, messageId: String) {
        if (isBlockedByGroupAdminLock(chatItem)) {
            _statusBanner.value = "Only group admins can unpin messages in this announcement group"
            return
        }
        val nowMs = System.currentTimeMillis()
        val nextPins = chatItem.thread.pinnedMessages.orEmpty()
            .filter { it.messageId != messageId && (it.expiresAtMs <= 0L || it.expiresAtMs > nowMs) }
        viewModelScope.launch {
            repository.updateChatPinnedMessages(chatItem.thread.id, nextPins)
                .onSuccess { _statusBanner.value = "Message unpinned for everyone" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not unpin message" }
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

    private fun isPeerBlocked(chatItem: ChatListItem): Boolean {
        if (chatItem.isVault || chatItem.isGroup || chatItem.isOfficialAdmin) return false
        val blocked = userAccount.value?.blockedUids.orEmpty()
        return chatItem.peerUid.isNotBlank() && chatItem.peerUid in blocked
    }

    fun toggleBlockUser(targetUid: String, targetName: String) {
        val cleanUid = targetUid.trim()
        if (cleanUid.isBlank() || cleanUid == currentUserId) return
        val currentlyBlocked = cleanUid in userAccount.value?.blockedUids.orEmpty()
        viewModelScope.launch {
            repository.toggleBlockUser(cleanUid, currentlyBlocked)
                .onSuccess { nowBlocked ->
                    _statusBanner.value = if (nowBlocked) {
                        "Blocked $targetName — messages, calls & stories suppressed"
                    } else {
                        "Unblocked $targetName"
                    }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Unable to update block list"
                }
        }
    }

    fun setSilenceUnknownCallers(enabled: Boolean) {
        viewModelScope.launch {
            repository.setSilenceUnknownCallers(enabled)
                .onSuccess {
                    _statusBanner.value = if (enabled) {
                        "Stranger Call Shield enabled — unknown callers silenced"
                    } else {
                        "Stranger Call Shield turned off"
                    }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Unable to update call shield"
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
        if (GhostPrivacyStore.settings.value.ghostReadMode) return
        val unreadIds = messages
            .filter { !it.deleted && it.senderUid != currentUserId && currentUserId !in it.readBy }
            .map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch { repository.markMessagesRead(chatId, unreadIds) }
    }

    fun recallMessage(chatId: String, messageId: String) {
        viewModelScope.launch { repository.recallMessage(chatId, messageId) }
    }

    fun recallMessages(chatId: String, messageIds: List<String>) {
        if (messageIds.isEmpty()) return
        viewModelScope.launch {
            var recalled = 0
            messageIds.distinct().forEach { id ->
                if (repository.recallMessage(chatId, id).isSuccess) recalled++
            }
            if (recalled > 0) {
                _statusBanner.value = "Recalled $recalled ${if (recalled == 1) "message" else "messages"}"
            }
        }
    }

    // --- STATUS / STORIES (6H / 24H / 48H, REACTIONS & E2EE REPLIES) ---

    fun postTextStatus(
        text: String,
        bgColorIndex: Int,
        durationHours: Long = 24L,
        fontStyle: String = "classic",
        audience: String = "public",
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowStories) && !isManisoftAdmin) {
            _statusBanner.value = "Stories posting is temporarily paused by Mani\$oft"
            return
        }
        val me = ownProfile.value ?: return
        viewModelScope.launch {
            repository.postTextStatus(
                author = me,
                text = text,
                bgColorIndex = bgColorIndex,
                durationHours = durationHours,
                fontStyle = fontStyle,
                audience = audience,
            )
                .onSuccess { _statusBanner.value = "Story shared (${durationHours}h)" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not post status" }
        }
    }

    fun postImageStatus(
        uri: Uri,
        caption: String,
        durationHours: Long = 24L,
        audience: String = "public",
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowStories) && !isManisoftAdmin) {
            _statusBanner.value = "Stories posting is temporarily paused by Mani\$oft"
            return
        }
        val me = ownProfile.value ?: return
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        viewModelScope.launch {
            _isSendingMedia.value = true
            mediaProcessor.prepareFromUri(uri, dataSaver)
                .onSuccess { media ->
                    repository.postImageStatus(
                        author = me,
                        media = media,
                        caption = caption,
                        durationHours = durationHours,
                        audience = audience,
                    )
                        .onSuccess { _statusBanner.value = "Photo story shared (${durationHours}h)" }
                        .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not post photo status" }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not read photo" }
            _isSendingMedia.value = false
        }
    }

    suspend fun inspectVideoForStory(uri: Uri): Result<VideoStoryMetadata> =
        mediaProcessor.inspectVideoUri(uri)

    fun postVideoStatus(
        uri: Uri,
        caption: String,
        startMs: Long,
        endMs: Long,
        durationHours: Long = 24L,
        audience: String = "public",
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowStories) && !isManisoftAdmin) {
            _statusBanner.value = "Stories posting is temporarily paused by Mani\$oft"
            return
        }
        if (!cfg.allowVideoStories && !isManisoftAdmin) {
            _statusBanner.value = "Video stories are temporarily paused by Mani\$oft"
            return
        }
        val me = ownProfile.value ?: return
        val maxSec = cfg.effectiveMaxVideoStorySeconds
        viewModelScope.launch {
            _isSendingMedia.value = true
            _statusBanner.value = "Preparing video story…"
            mediaProcessor.prepareVideoStoryFromUri(
                uri = uri,
                startMs = startMs,
                endMs = endMs,
                maxDurationSec = maxSec,
            )
                .onSuccess { preparedVideo ->
                    _statusBanner.value = "Uploading ${preparedVideo.durationSec}s video story…"
                    repository.postVideoStatus(
                        author = me,
                        video = preparedVideo,
                        caption = caption,
                        durationHours = durationHours,
                        audience = audience,
                    )
                        .onSuccess {
                            _statusBanner.value = "Video story shared (${preparedVideo.durationSec}s • ${durationHours}h)"
                        }
                        .onFailure {
                            _statusBanner.value = it.localizedMessage ?: "Could not upload video story"
                        }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not prepare selected video"
                }
            _isSendingMedia.value = false
        }
    }

    suspend fun resolveStatusVideoFile(status: StatusUpdate): File? = withContext(Dispatchers.IO) {
        if (status.statusType != "video") return@withContext null
        val cacheDir = appContext?.cacheDir ?: return@withContext null
        val safeId = status.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val target = File(cacheDir, "elzi_story_${safeId}.mp4")
        if (target.exists() && target.length() > 0L) {
            return@withContext target
        }
        val bytes = repository.loadStatusVideoBytes(status.id).getOrNull() ?: return@withContext null
        return@withContext runCatching {
            val tmp = File(cacheDir, "elzi_story_${safeId}.tmp")
            tmp.writeBytes(bytes)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                target.writeBytes(bytes)
                tmp.delete()
            }
            target
        }.getOrNull()
    }

    fun markStatusViewed(status: StatusUpdate) {
        if (currentUserId in status.viewerUids) return
        viewModelScope.launch { repository.markStatusViewed(status.id) }
    }

    fun toggleStatusReaction(status: StatusUpdate, emoji: String) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        viewModelScope.launch {
            repository.toggleStatusReaction(
                statusId = status.id,
                emoji = emoji,
                currentReactions = status.reactions,
            ).onFailure {
                _statusBanner.value = it.localizedMessage ?: "Could not react to story"
            }
        }
    }

    fun replyToStatus(status: StatusUpdate, replyText: String) {
        val cleanReply = replyText.trim()
        if (cleanReply.isEmpty()) return
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if (cfg.maintenanceMode && !isManisoftAdmin) {
            _statusBanner.value = "Maintenance mode active — messaging paused"
            return
        }
        if (status.userId == currentUserId) return
        val me = ownProfile.value ?: return
        val keys = _identityKeys.value
        val activeMe = me.copy(publicKey = keys.publicKeyBase64)

        viewModelScope.launch {
            val allKnownProfiles = (directoryState.value as? UiState.Success)?.data.orEmpty() +
                matchedContactsOnElzi.value.map { it.profile } +
                adminDirectoryUsers.value
            val targetProfile = allKnownProfiles.firstOrNull { it.userId == status.userId }
                ?: DirectoryProfile(
                    id = status.userId,
                    userId = status.userId,
                    displayName = status.authorName.ifBlank { "Elzi User" },
                    handle = status.authorName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "elzi" },
                    avatarColor = status.authorColor,
                    publicKey = activeMe.publicKey,
                )

            repository.startOrGetDirectChat(activeMe, targetProfile)
                .onSuccess { thread ->
                    val sessionKey = resolveSessionKey(thread, targetProfile.publicKey)
                    val snippet = when (status.statusType) {
                        "video" -> if (status.text.isNotBlank()) "Video: ${status.text.take(90)}" else "Video story (${status.effectiveVideoDurationSec}s)"
                        "image" -> if (status.text.isNotBlank()) "Photo: ${status.text.take(90)}" else "Photo story"
                        else -> status.text.take(100)
                    }
                    repository.sendEncryptedText(
                        chat = thread,
                        sender = activeMe,
                        plaintext = cleanReply,
                        sessionKey = sessionKey,
                        cryptoManager = cryptoManager,
                        replyTo = ReplyContext(
                            messageId = status.id,
                            senderName = "${status.authorName} • Story",
                            snippet = snippet,
                        ),
                        senderPublicKey = keys.publicKeyBase64,
                    ).onSuccess {
                        _statusBanner.value = "Encrypted reply sent to ${status.authorName}"
                    }.onFailure {
                        _statusBanner.value = it.localizedMessage ?: "Could not send story reply"
                    }
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not open chat to reply"
                }
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
            _statusBanner.value = "Status deleted"
        }
    }

    // --- VOICE & VIDEO CALLS + E2EE REAL-TIME MEDIA COORDINATOR ---

    private val autoDeclinedCallIds = mutableSetOf<String>()
    private val callCoroutineExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        android.util.Log.w("ElziCall", "Recovered from call coroutine error: ${throwable.message}")
    }

    private fun startCallMediaCoordinator() {
        // Silently decline incoming ringing calls from blocked contacts so the caller stops ringing cleanly
        viewModelScope.launch(callCoroutineExceptionHandler) {
            combine(callsState, userAccount) { state, account ->
                val blocked = account?.blockedUids?.toSet().orEmpty()
                val calls = (state as? UiState.Success)?.data.orEmpty()
                calls to blocked
            }.catch { err ->
                android.util.Log.w("ElziCall", "Auto-decline watcher skipped: ${err.message}")
            }.collect { (calls, blocked) ->
                if (blocked.isEmpty()) return@collect
                val nowMs = System.currentTimeMillis()
                calls.forEach { call ->
                    if (call.status == "ringing" &&
                        call.callerUid != currentUserId &&
                        call.callerUid in blocked &&
                        (nowMs - call.createdAtMs) < 90_000L &&
                        autoDeclinedCallIds.add(call.id)
                    ) {
                        repository.updateCallStatus(call.id, "declined", 0)
                    }
                }
            }
        }

        viewModelScope.launch(callCoroutineExceptionHandler) {
            activeCallSession.collect { call ->
                if (call == null) {
                    teardownCallMedia()
                    return@collect
                }

                val isNewCall = activeCallCoordinatedId != call.id
                val prevStatus = activeCallCoordinatedStatus
                activeCallCoordinatedId = call.id
                activeCallCoordinatedStatus = call.status

                if (isNewCall) {
                    teardownCallMedia(preserveCallId = call.id)
                    activeCallSessionKey = cryptoManager.deriveChatSessionKey(call.id, call.participantUids)
                    val isVideo = call.callType == "video"
                    val codeHash = (abs(call.id.hashCode()) % 900000) + 100000
                    val safetyCode = "${codeHash / 1000} ${codeHash % 1000}"
                    _callLiveState.value = CallLiveState(
                        isMuted = false,
                        isSpeakerOn = isVideo,
                        isCameraOn = isVideo,
                        isFrontCamera = true,
                        isMinimized = false,
                        elapsedSec = 0,
                        peerMuted = false,
                        peerCameraOn = isVideo,
                        safetyCode = safetyCode,
                    )
                } else if (call.callType == "video" && !_callLiveState.value.isSpeakerOn && prevStatus == "connected") {
                    // Call upgraded mid-session from voice -> video: route to speaker & activate camera
                    callAudioEngine.setSpeakerphone(true)
                    _callLiveState.value = _callLiveState.value.copy(
                        isSpeakerOn = true,
                        isCameraOn = true,
                        peerCameraOn = true,
                    )
                }

                when (call.status) {
                    "ringing" -> {
                        if (isNewCall || prevStatus != "ringing") {
                            voiceNoteManager.stopPlayback()
                            callAudioEngine.startRinging(isIncoming = call.calleeUid == currentUserId)
                            if (call.callerUid == currentUserId) {
                                callRingTimeoutJob?.cancel()
                                callRingTimeoutJob = viewModelScope.launch(callCoroutineExceptionHandler) {
                                    delay(45_000L)
                                    val latest = activeCallSession.value
                                    if (latest != null && latest.id == call.id && latest.status == "ringing") {
                                        repository.updateCallStatus(call.id, "missed", 0)
                                        _statusBanner.value = "No answer from ${call.calleeName}"
                                    }
                                }
                            }
                        }
                    }

                    "connected" -> {
                        if (isNewCall || prevStatus != "connected") {
                            callRingTimeoutJob?.cancel()
                            callRingTimeoutJob = null
                            voiceNoteManager.stopPlayback()
                            startConnectedCallStreams(call)
                        }
                    }
                }
            }
        }
    }

    private fun startConnectedCallStreams(call: CallSession) {
        val sessionKey = activeCallSessionKey
            ?: cryptoManager.deriveChatSessionKey(call.id, call.participantUids).also { activeCallSessionKey = it }

        // 1. Live call elapsed timer + Mani$oft maxCallMinutes safety cap enforcement
        callTimerJob?.cancel()
        callTimerJob = viewModelScope.launch(callCoroutineExceptionHandler) {
            while (true) {
                delay(1000L)
                val nextSec = _callLiveState.value.elapsedSec + 1
                _callLiveState.value = _callLiveState.value.copy(elapsedSec = nextSec)
                val capMin = platformConfig.value.maxCallMinutes
                if (capMin > 0L && !isManisoftAdmin && nextSec >= capMin * 60L) {
                    _statusBanner.value = "Call reached the ${capMin}-minute platform duration limit"
                    endCall(call.id, nextSec, true)
                    break
                }
            }
        }

        // 2. Start real hardware audio capture (AudioRecord + AEC/NS) & playback (AudioTrack)
        val live = _callLiveState.value
        callAudioEngine.startConnectedAudio(
            initialSpeakerOn = live.isSpeakerOn,
            initialMuted = live.isMuted,
        ) { encodedAdpcm, audioLevel ->
            val currentCall = activeCallSession.value ?: return@startConnectedAudio
            if (currentCall.id != call.id || currentCall.status != "connected") return@startConnectedAudio
            val encrypted = runCatching {
                cryptoManager.encryptBytes(encodedAdpcm, sessionKey)
            }.getOrNull() ?: return@startConnectedAudio
            val seq = ++txAudioSeq
            val slotId = "${currentUserId}_a${seq % 4L}"
            viewModelScope.launch(Dispatchers.IO + callCoroutineExceptionHandler) {
                repository.publishCallMediaPacket(
                    callId = call.id,
                    slotId = slotId,
                    participantUids = call.participantUids,
                    mediaKind = "audio",
                    seq = seq,
                    ciphertext = encrypted.ciphertextBase64,
                    iv = encrypted.ivBase64,
                    audioLevel = audioLevel.toDouble(),
                ).onSuccess {
                    _callLiveState.value = _callLiveState.value.copy(txPackets = _callLiveState.value.txPackets + 1)
                }
            }
        }

        // 3. Publish our initial mute/camera live status packet
        publishCallControlState(call)

        // 3b. Adaptive call quality watchdog (detects stalled streams & auto-engages Data Saver bitrate)
        lastRemoteCallPacketMs = 0L
        callQualityMonitorJob?.cancel()
        callQualityMonitorJob = viewModelScope.launch(callCoroutineExceptionHandler) {
            while (true) {
                delay(2000L)
                val lastRx = lastRemoteCallPacketMs
                if (lastRx > 0L) {
                    val gapMs = (System.currentTimeMillis() - lastRx).toInt()
                    if (gapMs > 3500) {
                        val cur = _callLiveState.value
                        if (cur.networkQuality != "WEAK" || !cur.adaptiveDataSaver) {
                            _callLiveState.value = cur.copy(
                                networkQuality = "WEAK",
                                packetIntervalMs = gapMs,
                                adaptiveDataSaver = true,
                            )
                        }
                    }
                }
            }
        }

        // 4. Subscribe to peer's E2EE audio, video, and state packets (fully crash-guarded)
        callMediaObserverJob?.cancel()
        callMediaObserverJob = viewModelScope.launch(callCoroutineExceptionHandler) {
            repository.observeCallMedia(call.id, currentUserId)
                .catch { err ->
                    android.util.Log.w("ElziCall", "Call media observer recovered from stream error: ${err.message}")
                    emit(emptyList())
                }
                .collect { packets ->
                    val remotePackets = packets.filter { it.senderUid != currentUserId }
                    if (remotePackets.isEmpty()) return@collect

                    var receivedMediaPacket = false

                    // Process new audio chunks in strict sequence order
                    val newAudio = remotePackets
                        .filter { it.mediaKind == "audio" && it.seq > rxAudioSeq && it.ciphertext.isNotBlank() && it.iv.isNotBlank() }
                        .sortedBy { it.seq }
                    for (pkt in newAudio) {
                        rxAudioSeq = pkt.seq
                        val decrypted = runCatching {
                            cryptoManager.decryptBytes(pkt.ciphertext, pkt.iv, sessionKey)
                        }.getOrNull()
                        if (decrypted != null) {
                            callAudioEngine.playRemoteEncodedAudio(decrypted)
                            _callLiveState.value = _callLiveState.value.copy(rxPackets = _callLiveState.value.rxPackets + 1)
                            receivedMediaPacket = true
                        }
                    }

                    // Process latest video frame only (drop stale frames so latency stays ultra-low)
                    val latestVideo = remotePackets
                        .filter { it.mediaKind == "video" && it.seq > rxVideoSeq && it.ciphertext.isNotBlank() && it.iv.isNotBlank() }
                        .maxByOrNull { it.seq }
                    if (latestVideo != null) {
                        rxVideoSeq = latestVideo.seq
                        val bmp = withContext(Dispatchers.Default) {
                            runCatching {
                                val decryptedJpeg = cryptoManager.decryptBytes(latestVideo.ciphertext, latestVideo.iv, sessionKey)
                                decryptedJpeg?.let { CallVideoCodec.decodeJpegToBitmap(it) }
                            }.getOrNull()
                        }
                        if (bmp != null && !bmp.isRecycled) {
                            _remoteCallVideoBitmap.value = bmp
                            _callLiveState.value = _callLiveState.value.copy(
                                peerCameraOn = true,
                                rxPackets = _callLiveState.value.rxPackets + 1,
                            )
                            receivedMediaPacket = true
                        }
                    }

                    if (receivedMediaPacket) {
                        val now = System.currentTimeMillis()
                        val prevRx = lastRemoteCallPacketMs
                        lastRemoteCallPacketMs = now
                        if (prevRx > 0L) {
                            val deltaMs = (now - prevRx).coerceIn(50L, 10_000L).toInt()
                            val cur = _callLiveState.value
                            val smoothed = if (cur.packetIntervalMs == 0) deltaMs else ((cur.packetIntervalMs * 2 + deltaMs) / 3)
                            val quality = when {
                                smoothed <= 750 -> "HD"
                                smoothed <= 1450 -> "GOOD"
                                else -> "WEAK"
                            }
                            _callLiveState.value = cur.copy(
                                networkQuality = quality,
                                packetIntervalMs = smoothed,
                                adaptiveDataSaver = quality == "WEAK",
                            )
                        }
                    }

                    // Process peer mute / camera / live reaction updates
                    val latestState = remotePackets
                        .filter { it.mediaKind == "state" && it.seq > rxStateSeq }
                        .maxByOrNull { it.seq }
                    if (latestState != null) {
                        rxStateSeq = latestState.seq
                        val prev = _callLiveState.value
                        val peerCam = latestState.cameraOn ?: prev.peerCameraOn
                        if (!peerCam) {
                            _remoteCallVideoBitmap.value = null
                        }
                        val incomingEmoji = latestState.reaction?.takeIf { it.isNotBlank() }
                        _callLiveState.value = prev.copy(
                            peerMuted = latestState.muted ?: prev.peerMuted,
                            peerCameraOn = peerCam,
                            latestReaction = incomingEmoji ?: prev.latestReaction,
                            latestReactionId = if (incomingEmoji != null) System.currentTimeMillis() else prev.latestReactionId,
                        )
                    }
                }
        }
    }

    private fun publishCallControlState(call: CallSession, reaction: String? = null) {
        val live = _callLiveState.value
        val seq = ++txStateSeq
        val slotId = "${currentUserId}_state"
        viewModelScope.launch(Dispatchers.IO + callCoroutineExceptionHandler) {
            repository.publishCallMediaPacket(
                callId = call.id,
                slotId = slotId,
                participantUids = call.participantUids,
                mediaKind = "state",
                seq = seq,
                ciphertext = "",
                iv = "",
                muted = live.isMuted,
                cameraOn = live.isCameraOn && call.callType == "video",
                reaction = reaction,
            )
        }
    }

    private fun teardownCallMedia(preserveCallId: String? = null) {
        callMediaObserverJob?.cancel()
        callMediaObserverJob = null
        callTimerJob?.cancel()
        callTimerJob = null
        callRingTimeoutJob?.cancel()
        callRingTimeoutJob = null
        callQualityMonitorJob?.cancel()
        callQualityMonitorJob = null
        callAudioEngine.releaseAll()
        if (preserveCallId == null) {
            activeCallCoordinatedId = null
            activeCallCoordinatedStatus = null
            activeCallSessionKey = null
            _callLiveState.value = CallLiveState()
        }
        _remoteCallVideoBitmap.value = null
        txAudioSeq = 0L
        txVideoSeq = 0L
        txStateSeq = 0L
        rxAudioSeq = -1L
        rxVideoSeq = -1L
        rxStateSeq = -1L
        lastVideoTxMs = 0L
        lastRemoteCallPacketMs = 0L
    }

    fun onCallMicPermissionGranted() {
        val call = activeCallSession.value ?: return
        if (call.status != "connected") return
        if (callAudioEngine.isConnectedAudioRunning()) {
            // Non-destructive: only activate mic capture without restarting AudioTrack or media streams
            callAudioEngine.ensureMicCaptureIfConnected()
        } else {
            startConnectedCallStreams(call)
        }
    }

    fun onLocalVideoFrameCaptured(jpegBytes: ByteArray) {
        val call = activeCallSession.value ?: return
        if (call.status != "connected" || call.callType != "video") return
        if (!_callLiveState.value.isCameraOn) return
        val now = System.currentTimeMillis()
        // Auto-throttle frame rate under weak network conditions so voice stays crystal-clear
        val minIntervalMs = if (_callLiveState.value.adaptiveDataSaver) 560L else 290L
        if (now - lastVideoTxMs < minIntervalMs) return
        lastVideoTxMs = now

        val sessionKey = activeCallSessionKey
            ?: cryptoManager.deriveChatSessionKey(call.id, call.participantUids).also { activeCallSessionKey = it }
        viewModelScope.launch(Dispatchers.Default + callCoroutineExceptionHandler) {
            val encrypted = runCatching {
                cryptoManager.encryptBytes(jpegBytes, sessionKey)
            }.getOrNull() ?: return@launch
            val seq = ++txVideoSeq
            val slotId = "${currentUserId}_v${seq % 3L}"
            repository.publishCallMediaPacket(
                callId = call.id,
                slotId = slotId,
                participantUids = call.participantUids,
                mediaKind = "video",
                seq = seq,
                ciphertext = encrypted.ciphertextBase64,
                iv = encrypted.ivBase64,
                cameraOn = true,
            ).onSuccess {
                _callLiveState.value = _callLiveState.value.copy(txPackets = _callLiveState.value.txPackets + 1)
            }
        }
    }

    fun toggleCallMute() {
        val nextMuted = !_callLiveState.value.isMuted
        callAudioEngine.setMuted(nextMuted)
        _callLiveState.value = _callLiveState.value.copy(isMuted = nextMuted)
        activeCallSession.value?.let { publishCallControlState(it) }
    }

    fun toggleCallSpeaker() {
        val nextSpeaker = !_callLiveState.value.isSpeakerOn
        callAudioEngine.setSpeakerphone(nextSpeaker)
        _callLiveState.value = _callLiveState.value.copy(isSpeakerOn = nextSpeaker)
    }

    fun toggleCallCamera() {
        val nextCam = !_callLiveState.value.isCameraOn
        _callLiveState.value = _callLiveState.value.copy(isCameraOn = nextCam)
        activeCallSession.value?.let { publishCallControlState(it) }
    }

    fun flipCallCamera() {
        _callLiveState.value = _callLiveState.value.copy(isFrontCamera = !_callLiveState.value.isFrontCamera)
    }

    fun setCallMinimized(minimized: Boolean) {
        _callLiveState.value = _callLiveState.value.copy(isMinimized = minimized)
    }

    fun sendCallReaction(emoji: String) {
        val call = activeCallSession.value ?: return
        _callLiveState.value = _callLiveState.value.copy(
            latestReaction = emoji,
            latestReactionId = System.currentTimeMillis(),
        )
        publishCallControlState(call, reaction = emoji)
    }

    fun upgradeActiveCallToVideo() {
        val call = activeCallSession.value ?: return
        if (call.callType == "video") return
        val cfg = platformConfig.value
        if (!cfg.allowVideoCalls && !isManisoftAdmin) {
            _statusBanner.value = "Video calling is temporarily paused by Mani\$oft"
            return
        }
        viewModelScope.launch {
            repository.upgradeCallToVideo(call.id)
                .onSuccess {
                    callAudioEngine.setSpeakerphone(true)
                    _callLiveState.value = _callLiveState.value.copy(isSpeakerOn = true, isCameraOn = true)
                    publishCallControlState(call.copy(callType = "video"))
                    _statusBanner.value = "Switched to E2EE Video Call"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Unable to switch to video"
                }
        }
    }

    fun startCall(peerUid: String, peerName: String, callType: String) {
        if (peerUid.isBlank() || peerUid == currentUserId) {
            _statusBanner.value = "Select another Elzi contact to place a call"
            return
        }
        if (peerUid in userAccount.value?.blockedUids.orEmpty()) {
            _statusBanner.value = "Unblock $peerName to place a call"
            return
        }
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowCalls) && !isManisoftAdmin) {
            _statusBanner.value = "Calling is temporarily paused by Mani\$oft"
            return
        }
        if (callType == "video" && !cfg.allowVideoCalls && !isManisoftAdmin) {
            _statusBanner.value = "Video calling is temporarily paused by Mani\$oft"
            return
        }
        val me = ownProfile.value ?: return
        stopVoicePlayback()
        viewModelScope.launch {
            repository.startCall(me.displayName, peerUid, peerName, callType)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to start call" }
        }
    }

    fun acceptCall(callId: String) {
        stopVoicePlayback()
        viewModelScope.launch { repository.updateCallStatus(callId, "connected", 0) }
    }

    fun declineCall(callId: String) {
        teardownCallMedia()
        viewModelScope.launch { repository.updateCallStatus(callId, "declined", 0) }
    }

    fun endCall(callId: String, durationSec: Int, wasConnected: Boolean) {
        val elapsed = maxOf(durationSec, _callLiveState.value.elapsedSec)
        teardownCallMedia()
        viewModelScope.launch {
            val finalStatus = if (wasConnected) "ended" else "missed"
            repository.updateCallStatus(callId, finalStatus, elapsed)
        }
    }

    fun adminForceEndCall(call: CallSession) {
        viewModelScope.launch {
            repository.adminForceEndCall(call.id, call.durationSec.toInt())
                .onSuccess {
                    _statusBanner.value = "Terminated active call (${call.callerName} ↔ ${call.calleeName})"
                    logAdminAudit(
                        action = "FORCE_END_CALL",
                        category = "moderation",
                        severity = "warning",
                        targetLabel = "${call.callerName} ↔ ${call.calleeName}",
                        summary = "Force-terminated active ${call.callType} call via Mani\$oft Call Ops.",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to terminate call" }
        }
    }

    fun adminForceEndAllLiveCalls() {
        val liveCalls = adminAllCalls.value.filter { it.status == "ringing" || it.status == "connected" }
        if (liveCalls.isEmpty()) {
            _statusBanner.value = "No live calls active right now"
            return
        }
        viewModelScope.launch {
            var endedCount = 0
            liveCalls.forEach { call ->
                if (repository.adminForceEndCall(call.id, call.durationSec.toInt()).isSuccess) {
                    endedCount++
                }
            }
            if (endedCount > 0) {
                _statusBanner.value = "Emergency stop: terminated $endedCount live ${if (endedCount == 1) "call" else "calls"}"
                logAdminAudit(
                    action = "FORCE_END_ALL_CALLS",
                    category = "moderation",
                    severity = "critical",
                    targetLabel = "$endedCount live calls",
                    summary = "Executed emergency bulk call termination from Mani\$oft Call Ops.",
                )
            } else {
                _statusBanner.value = "Unable to terminate live calls"
            }
        }
    }

    // --- USER REPORTS & SECRET MANI$OFT EXECUTIVE COMMAND CENTER ---

    fun updateSecretPanelSettings(newPin: String, stealthMode: Boolean) {
        viewModelScope.launch {
            repository.updateSecretPanelSettings(newPin, stealthMode)
                .onSuccess { _statusBanner.value = "Command Center security updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Invalid passcode" }
        }
    }

    fun submitUserReport(
        reportedUid: String,
        reportedName: String,
        chatId: String?,
        reason: String,
        details: String,
        alsoBlock: Boolean = false,
    ) {
        val reporter = ownProfile.value ?: DirectoryProfile(
            userId = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Elzi User",
        )
        val enrichedDetails = if (alsoBlock) {
            val base = details.trim()
            if (base.isBlank()) REPORT_ALSO_BLOCKED_TAG
            else "$base\n$REPORT_ALSO_BLOCKED_TAG".take(600)
        } else {
            details
        }
        viewModelScope.launch {
            val reportResult = repository.submitUserReport(
                reporter = reporter,
                reportedUid = reportedUid,
                reportedName = reportedName,
                chatId = chatId,
                reason = reason,
                details = enrichedDetails,
            )
            if (alsoBlock && reportedUid.isNotBlank() && reportedUid != currentUserId) {
                val alreadyBlocked = reportedUid in userAccount.value?.blockedUids.orEmpty()
                if (!alreadyBlocked) {
                    repository.toggleBlockUser(reportedUid, currentlyBlocked = false)
                }
            }
            reportResult
                .onSuccess {
                    _statusBanner.value = if (alsoBlock) {
                        "Reported & blocked $reportedName — Mani\$oft Safety Team notified"
                    } else {
                        "Report sent to Mani\$oft Safety Team"
                    }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to submit report" }
        }
    }

    private fun logAdminAudit(
        action: String,
        category: String,
        severity: String,
        targetLabel: String,
        summary: String,
    ) {
        if (!isManisoftAdmin) return
        viewModelScope.launch {
            repository.recordAdminAuditEvent(
                action = action,
                category = category,
                severity = severity,
                targetLabel = targetLabel,
                summary = summary,
            )
        }
    }

    fun adminDeleteAuditLog(eventId: String) {
        viewModelScope.launch {
            repository.deleteAdminAuditEvent(eventId)
                .onSuccess { _statusBanner.value = "Audit entry pruned" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to delete audit entry" }
        }
    }

    fun adminUpdateReportStatus(reportId: String, status: String, adminNote: String? = null) {
        viewModelScope.launch {
            repository.updateReportStatus(reportId, status, adminNote)
                .onSuccess {
                    val label = when (status) {
                        "resolved" -> "Report marked resolved"
                        "dismissed" -> "Report dismissed"
                        else -> "Report reopened"
                    }
                    _statusBanner.value = label
                    logAdminAudit(
                        action = "REPORT_${status.uppercase()}",
                        category = "moderation",
                        severity = if (status == "resolved") "info" else "warning",
                        targetLabel = reportId,
                        summary = "$label${if (!adminNote.isNullOrBlank()) " — $adminNote" else ""}",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Admin privileges required" }
        }
    }

    fun adminDeleteReport(reportId: String) {
        viewModelScope.launch {
            repository.deleteReport(reportId)
                .onSuccess {
                    _statusBanner.value = "Report removed"
                    logAdminAudit(
                        action = "DELETE_REPORT",
                        category = "moderation",
                        severity = "warning",
                        targetLabel = reportId,
                        summary = "Deleted safety report from queue.",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to delete report" }
        }
    }

    fun adminDeleteUser(target: DirectoryProfile) {
        viewModelScope.launch {
            repository.adminDeleteUser(target.userId)
                .onSuccess {
                    _statusBanner.value = "Removed ${target.displayName} from Elzi"
                    logAdminAudit(
                        action = "DELETE_USER",
                        category = "moderation",
                        severity = "critical",
                        targetLabel = "${target.displayName} (@${target.handle})",
                        summary = "Permanently removed account and directory listing.",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to delete user" }
        }
    }

    fun adminToggleUserVisibility(target: DirectoryProfile) {
        val nextDiscoverable = !target.discoverable
        val nextBio = if (nextDiscoverable) {
            target.statusBio.removePrefix("[Hidden by Mani\$oft] ").ifBlank { "Hey there! I am using Elzi." }
        } else {
            "[Hidden by Mani\$oft] ${target.statusBio}".take(140)
        }
        viewModelScope.launch {
            repository.adminSetUserDiscoverable(target.userId, nextDiscoverable, nextBio)
                .onSuccess {
                    _statusBanner.value = if (nextDiscoverable) {
                        "${target.displayName} restored to directory"
                    } else {
                        "${target.displayName} suspended from directory"
                    }
                    logAdminAudit(
                        action = if (nextDiscoverable) "RESTORE_USER" else "SUSPEND_USER",
                        category = "moderation",
                        severity = if (nextDiscoverable) "info" else "warning",
                        targetLabel = "${target.displayName} (@${target.handle})",
                        summary = if (nextDiscoverable) "Restored directory discoverability." else "Hidden from public directory.",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to update user visibility" }
        }
    }

    fun adminDeleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.adminDeleteStatus(statusId)
                .onSuccess {
                    _statusBanner.value = "Story removed by Mani\$oft"
                    logAdminAudit(
                        action = "DELETE_STORY",
                        category = "moderation",
                        severity = "warning",
                        targetLabel = statusId,
                        summary = "Moderated and removed active story update.",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to remove story" }
        }
    }

    fun adminSendOfficialMessage(target: DirectoryProfile, plaintext: String) {
        val adminProfile = ownProfile.value ?: DirectoryProfile(
            userId = currentUserId,
            displayName = OFFICIAL_ADMIN_SENDER,
            publicKey = _identityKeys.value.publicKeyBase64,
        )
        viewModelScope.launch {
            repository.sendOfficialAdminMessage(
                adminProfile = adminProfile,
                targetProfile = target,
                plaintext = plaintext,
                cryptoManager = cryptoManager,
            )
                .onSuccess {
                    _statusBanner.value = "Sent as $OFFICIAL_ADMIN_SENDER to ${target.displayName}"
                    logAdminAudit(
                        action = "OFFICIAL_DM",
                        category = "comms",
                        severity = "info",
                        targetLabel = "${target.displayName} (@${target.handle})",
                        summary = "Sent official notice: ${plaintext.trim().take(120)}",
                    )
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Unable to send official message"
                }
        }
    }

    fun adminBroadcastOfficialMessage(targets: List<DirectoryProfile>, plaintext: String) {
        val clean = plaintext.trim()
        val recipients = targets.filter { it.userId.isNotBlank() && it.userId != currentUserId }
        if (clean.isEmpty() || recipients.isEmpty()) {
            _statusBanner.value = "No target users available for official broadcast"
            return
        }
        val adminProfile = ownProfile.value ?: DirectoryProfile(
            userId = currentUserId,
            displayName = OFFICIAL_ADMIN_SENDER,
            publicKey = _identityKeys.value.publicKeyBase64,
        )
        viewModelScope.launch {
            var delivered = 0
            recipients.forEach { target ->
                val res = repository.sendOfficialAdminMessage(
                    adminProfile = adminProfile,
                    targetProfile = target,
                    plaintext = clean,
                    cryptoManager = cryptoManager,
                )
                if (res.isSuccess) delivered++
            }
            if (delivered > 0) {
                _statusBanner.value = "Official $OFFICIAL_ADMIN_SENDER notice sent to $delivered user${if (delivered == 1) "" else "s"}"
                logAdminAudit(
                    action = "OFFICIAL_BROADCAST",
                    category = "comms",
                    severity = "info",
                    targetLabel = "$delivered users",
                    summary = "Broadcasted notice: ${clean.take(120)}",
                )
            } else {
                _statusBanner.value = "Unable to deliver official broadcast"
            }
        }
    }

    fun adminPostOfficialStatus(text: String, bgColorIndex: Int, durationHours: Long = 24L) {
        viewModelScope.launch {
            repository.postOfficialAdminStatus(text, bgColorIndex, durationHours)
                .onSuccess {
                    _statusBanner.value = "Posted official $OFFICIAL_ADMIN_SENDER story (${durationHours}h)"
                    logAdminAudit(
                        action = "OFFICIAL_STORY",
                        category = "comms",
                        severity = "info",
                        targetLabel = "Global Stories Feed",
                        summary = "Posted ${durationHours}h official story: ${text.trim().take(120)}",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to post official story" }
        }
    }

    fun adminUpdatePlatformConfig(config: PlatformConfig) {
        viewModelScope.launch {
            repository.adminUpdatePlatformConfig(config)
                .onSuccess {
                    _statusBanner.value = "Live platform controls synced globally"
                    val summaryParts = buildList {
                        if (config.appKillSwitch) add("REMOTE KILL-SWITCH ON")
                        if (config.minRequiredVersionCode > 1L) add("MinVer>=${config.minRequiredVersionCode}")
                        if (config.latestVersionCode > 1L) add("WarnVer<${config.latestVersionCode}")
                        if (config.maintenanceMode) add("Maintenance ON")
                        if (config.slowModeSeconds > 0L) add("SlowMode=${config.slowModeSeconds}s")
                        if (config.enforceAntiSpamShield) add("AntiSpamShield=ON")
                        if (config.bannerText.isNotBlank()) add("Banner: \"${config.bannerText.take(60)}\"")
                        add("Burn=${config.allowBurnMessages}, Stories=${config.allowStories}, VideoStories=${config.allowVideoStories}(${config.effectiveMaxVideoStorySeconds}s), VideoMsgs=${config.allowVideoMessages}(${config.effectiveMaxVideoMessageSeconds}s), SharedPins=${config.allowSharedPins}(max ${config.effectiveMaxPinnedMessages}), GroupInvites=${config.allowGroupInvites}, Channels=${config.allowChannels}, Calls=${config.allowCalls}, Video=${config.allowVideoCalls}, CallLinks=${config.allowCallLinks}, MaxCall=${config.maxCallMinutes}m, Voice=${config.allowVoiceNotes}, Media=${config.allowMediaUploads}, Contacts=${config.allowContactDiscovery}, Broadcasts=${config.allowBroadcasts}")
                    }
                    val actionLabel = when {
                        config.appKillSwitch -> "APP_KILL_SWITCH"
                        config.minRequiredVersionCode > 1L -> "VERSION_GATE_UPDATE"
                        config.maintenanceMode -> "MAINTENANCE_MODE"
                        else -> "UPDATE_PLATFORM_CONFIG"
                    }
                    val severityLabel = when {
                        config.appKillSwitch || config.maintenanceMode -> "critical"
                        config.minRequiredVersionCode > 1L || config.latestVersionCode > 1L -> "warning"
                        else -> "info"
                    }
                    logAdminAudit(
                        action = actionLabel,
                        category = "controls",
                        severity = severityLabel,
                        targetLabel = "Global Config",
                        summary = summaryParts.joinToString(" • "),
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Owner admin required" }
        }
    }

    fun adminToggleUserSuspension(target: DirectoryProfile) {
        if (target.userId == currentUserId) {
            _statusBanner.value = "Cannot freeze your own owner account"
            return
        }
        val cfg = platformConfig.value
        val alreadyFrozen = target.userId in cfg.suspendedUids
        val nextSuspended = if (alreadyFrozen) {
            cfg.suspendedUids.filterNot { it == target.userId }
        } else {
            (cfg.suspendedUids + target.userId).distinct().take(200)
        }
        val updatedConfig = cfg.copy(suspendedUids = nextSuspended)
        viewModelScope.launch {
            repository.adminUpdatePlatformConfig(updatedConfig)
                .onSuccess {
                    _statusBanner.value = if (alreadyFrozen) {
                        "Unfroze ${target.displayName}'s account"
                    } else {
                        "Frozen ${target.displayName} — messaging & calls blocked globally"
                    }
                    logAdminAudit(
                        action = if (alreadyFrozen) "UNFREEZE_USER" else "FREEZE_USER",
                        category = "moderation",
                        severity = if (alreadyFrozen) "info" else "critical",
                        targetLabel = target.displayName.ifBlank { target.userId.take(10) },
                        summary = if (alreadyFrozen) {
                            "Restored full messaging, stories, and calling privileges for @${target.handle}"
                        } else {
                            "Globally suspended messaging, stories, broadcasts, and calls for @${target.handle}"
                        },
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Owner admin required" }
        }
    }

    fun adminUnfreezeAllUsers() {
        val cfg = platformConfig.value
        val count = cfg.suspendedUids.size
        if (count == 0) return
        viewModelScope.launch {
            repository.adminUpdatePlatformConfig(cfg.copy(suspendedUids = emptyList()))
                .onSuccess {
                    _statusBanner.value = "Unfroze all $count suspended account${if (count == 1) "" else "s"}"
                    logAdminAudit(
                        action = "UNFREEZE_ALL_USERS",
                        category = "moderation",
                        severity = "info",
                        targetLabel = "$count accounts",
                        summary = "Cleared global account suspension list across Elzi",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Owner admin required" }
        }
    }

    fun adminToggleGroupLock(chat: ChatThread) {
        val nextLocked = !chat.isAdminOnlyPosting
        val title = chat.groupName?.ifBlank { chat.peerName } ?: "Group"
        viewModelScope.launch {
            repository.updateGroupGovernanceQuick(chatId = chat.id, adminOnlyPosting = nextLocked)
                .onSuccess {
                    _statusBanner.value = if (nextLocked) {
                        "Locked \"$title\" to admin-only announcements"
                    } else {
                        "Unlocked \"$title\" for all members"
                    }
                    logAdminAudit(
                        action = if (nextLocked) "LOCK_GROUP" else "UNLOCK_GROUP",
                        category = "moderation",
                        severity = if (nextLocked) "warning" else "info",
                        targetLabel = title,
                        summary = if (nextLocked) {
                            "Enabled Admin-Only posting lock for group (${chat.participantUids.size} members)"
                        } else {
                            "Restored open member posting for group (${chat.participantUids.size} members)"
                        },
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Owner admin required" }
        }
    }

    fun adminSetGroupSlowMode(chat: ChatThread, seconds: Long) {
        val title = chat.groupName?.ifBlank { chat.peerName } ?: "Group"
        viewModelScope.launch {
            repository.updateGroupGovernanceQuick(chatId = chat.id, groupSlowModeSeconds = seconds)
                .onSuccess {
                    _statusBanner.value = if (seconds > 0L) {
                        "Set ${seconds}s slow-mode on \"$title\""
                    } else {
                        "Cleared slow-mode on \"$title\""
                    }
                    logAdminAudit(
                        action = "GROUP_SLOW_MODE",
                        category = "controls",
                        severity = "info",
                        targetLabel = title,
                        summary = if (seconds > 0L) "Applied ${seconds}s per-group slow-mode cooldown" else "Disabled per-group slow-mode",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Owner admin required" }
        }
    }

    fun adminRemoveGroupMember(chat: ChatThread, targetUid: String, targetName: String) {
        val nextParticipants = chat.participantUids.filterNot { it == targetUid }
        if (nextParticipants.isEmpty()) {
            adminDissolveGroup(chat)
            return
        }
        val nextAdmins = chat.effectiveAdminUids.filter { it in nextParticipants }
        val title = chat.groupName?.ifBlank { chat.peerName } ?: "Group"
        viewModelScope.launch {
            repository.updateGroupMembersAndAdmins(
                chatId = chat.id,
                participantUids = nextParticipants,
                adminUids = nextAdmins,
            ).onSuccess {
                _statusBanner.value = "Removed $targetName from \"$title\""
                logAdminAudit(
                    action = "GROUP_REMOVE_MEMBER",
                    category = "moderation",
                    severity = "warning",
                    targetLabel = "$targetName @ $title",
                    summary = "Removed member from encrypted group via Mani\$oft Command Center",
                )
            }.onFailure { _statusBanner.value = it.localizedMessage ?: "Owner admin required" }
        }
    }

    fun adminDissolveGroup(chat: ChatThread) {
        val title = chat.groupName?.ifBlank { chat.peerName } ?: "Group"
        viewModelScope.launch {
            repository.deleteGroupChat(chat.id)
                .onSuccess {
                    if (_selectedChatId.value == chat.id) {
                        _selectedChatId.value = null
                    }
                    _statusBanner.value = "Dissolved group \"$title\""
                    logAdminAudit(
                        action = "DISSOLVE_GROUP",
                        category = "moderation",
                        severity = "critical",
                        targetLabel = title,
                        summary = "Permanently dissolved group (${chat.participantUids.size} members)",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Owner admin required" }
        }
    }

    // --- GROUP INVITE PASSES (EXPIRING & SEAT-CAPPED) ---

    fun lookupGroupInvite(
        rawCode: String,
        onResult: (Result<GroupInvite?>) -> Unit,
    ) {
        val cfg = platformConfig.value
        if (!cfg.allowGroupInvites && !isManisoftAdmin) {
            onResult(Result.failure(IllegalStateException("Group invite passes are temporarily paused by Mani\$oft.")))
            return
        }
        viewModelScope.launch {
            val res = repository.getGroupInvite(rawCode)
            onResult(res)
        }
    }

    fun createOrRotateGroupInvite(
        chat: ChatThread,
        maxUses: Long,
        durationHours: Long,
        onResult: (Result<GroupInvite>) -> Unit = {},
    ) {
        if (isCurrentUserSuspended) {
            val err = IllegalStateException("Account suspended by $OFFICIAL_ADMIN_SENDER")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        val cfg = platformConfig.value
        if (cfg.maintenanceMode && !isManisoftAdmin) {
            val err = IllegalStateException("Maintenance mode active — invite creation paused")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        if (!cfg.allowGroupInvites && !isManisoftAdmin) {
            val err = IllegalStateException("Group invite passes are temporarily paused by Mani\$oft")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        if (!chat.isUserGroupAdmin(currentUserId) && !isManisoftAdmin) {
            val err = IllegalStateException("Only group admins can create or rotate invite passes")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        val creatorName = ownProfile.value?.displayName?.ifBlank { "Group Admin" } ?: "Group Admin"
        val expiresAtMs = if (durationHours > 0L) {
            System.currentTimeMillis() + durationHours * 3_600_000L
        } else {
            0L
        }
        viewModelScope.launch {
            val res = repository.createOrRotateGroupInvite(
                chat = chat,
                creatorName = creatorName,
                maxUses = maxUses,
                expiresAtMs = expiresAtMs,
            )
            res.onSuccess { invite ->
                _statusBanner.value = "Group invite pass ready: ${invite.formattedCode}"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not create invite pass"
            }
            onResult(res)
        }
    }

    fun revokeGroupInvite(
        chat: ChatThread,
        onDone: () -> Unit = {},
    ) {
        if (!chat.isUserGroupAdmin(currentUserId) && !isManisoftAdmin) {
            _statusBanner.value = "Only group admins can revoke invite passes"
            return
        }
        viewModelScope.launch {
            repository.revokeGroupInvite(chatId = chat.id, code = chat.inviteCode)
                .onSuccess {
                    _statusBanner.value = "Invite pass revoked — old link will no longer work"
                    onDone()
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Could not revoke invite pass"
                }
        }
    }

    fun joinGroupByInvite(
        invite: GroupInvite,
        onResult: (Result<String>) -> Unit,
    ) {
        if (isCurrentUserSuspended) {
            val err = IllegalStateException("Account suspended by $OFFICIAL_ADMIN_SENDER")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        val cfg = platformConfig.value
        if (cfg.maintenanceMode && !isManisoftAdmin) {
            val err = IllegalStateException("Maintenance mode active — joining groups paused")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        if (!cfg.allowGroupInvites && !isManisoftAdmin) {
            val err = IllegalStateException("Group invite passes are temporarily paused by Mani\$oft")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        val existingChat = (chatsState.value as? UiState.Success)?.data?.firstOrNull { it.thread.id == invite.chatId }
        if (existingChat != null) {
            selectChat(existingChat.thread.id)
            _statusBanner.value = "You are already in \"${existingChat.title}\""
            onResult(Result.success(existingChat.thread.id))
            return
        }
        viewModelScope.launch {
            val res = repository.joinGroupWithInvite(invite)
            res.onSuccess { joinedChatId ->
                selectChat(joinedChatId)
                _statusBanner.value = "Joined \"${invite.groupName.ifBlank { "Encrypted Group" }}\""
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not join group with this pass"
            }
            onResult(res)
        }
    }

    fun adminRevokeGroupInvite(chat: ChatThread, invite: GroupInvite? = null) {
        val codeToRevoke = invite?.code?.ifBlank { chat.inviteCode } ?: chat.inviteCode
        val title = chat.groupName?.ifBlank { chat.peerName } ?: "Group"
        viewModelScope.launch {
            repository.revokeGroupInvite(chatId = chat.id, code = codeToRevoke)
                .onSuccess {
                    _statusBanner.value = "Revoked invite pass for \"$title\""
                    logAdminAudit(
                        action = "REVOKE_GROUP_INVITE",
                        category = "moderation",
                        severity = "warning",
                        targetLabel = title,
                        summary = "Force-revoked invite pass ${codeToRevoke?.let { com.example.data.formatGroupInviteCode(it) } ?: ""} via Mani\$oft Command Center",
                    )
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Owner admin required"
                }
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
            repository.updateProfile(
                displayName = displayName,
                handle = handle,
                statusBio = statusBio,
                avatarColor = avatarColor,
                discoverable = discoverable,
                existingProfile = ownProfile.value,
            )
                .onSuccess { _statusBanner.value = "Profile updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to update profile" }
        }
    }

    fun savePhoneAndPrivacy(
        rawPhoneNumber: String,
        isPrivateAccount: Boolean,
        onComplete: () -> Unit = {},
    ) {
        val profile = ownProfile.value
        val trimmed = rawPhoneNumber.trim()
        if (trimmed.isNotEmpty() && !PhoneContactsManager.isValidPhoneInput(trimmed)) {
            _statusBanner.value = "Enter a valid phone number (7–15 digits)"
            return
        }
        viewModelScope.launch {
            if (profile != null) {
                repository.savePhoneAndPrivacy(
                    rawPhoneNumber = trimmed.ifBlank { null },
                    discoverable = !isPrivateAccount,
                    ownProfile = profile,
                ).onSuccess { normalized ->
                    val modeLabel = if (isPrivateAccount) "Private (contacts only)" else "Public (everyone on Elzi)"
                    _statusBanner.value = if (normalized != null) {
                        "Phone linked • Account set to $modeLabel"
                    } else {
                        "Account visibility set to $modeLabel"
                    }
                    onComplete()
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to save phone & privacy settings"
                }
            } else {
                repository.markPrivacyPromptDone(discoverable = !isPrivateAccount)
                    .onSuccess {
                        _statusBanner.value = if (isPrivateAccount) {
                            "Account set to Private (contacts only)"
                        } else {
                            "Account set to Public"
                        }
                        onComplete()
                    }
                    .onFailure { err ->
                        _statusBanner.value = err.localizedMessage ?: "Unable to save privacy setting"
                    }
            }
        }
    }

    fun completePrivacyOnboardingDefault(isPrivateAccount: Boolean = false) {
        viewModelScope.launch {
            repository.markPrivacyPromptDone(discoverable = !isPrivateAccount)
                .onSuccess {
                    if (isPrivateAccount) {
                        _statusBanner.value = "Private account active — add your phone in Settings so friends can find you"
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to save privacy preference"
                }
        }
    }

    fun syncDeviceContacts(context: Context) {
        if (!platformConfig.value.allowContactDiscovery && !isManisoftAdmin) {
            _statusBanner.value = "Contact discovery is temporarily paused by Mani\$oft"
            return
        }
        if (!PhoneContactsManager.hasContactsPermission(context)) {
            _statusBanner.value = "Allow Contacts access to see who is on Elzi"
            return
        }
        if (_isSyncingContacts.value) return

        viewModelScope.launch {
            _isSyncingContacts.value = true
            try {
                val deviceContacts = PhoneContactsManager.readDeviceContacts(context)
                if (deviceContacts.isEmpty()) {
                    _matchedContactsOnElzi.value = emptyList()
                    _contactsToInvite.value = emptyList()
                    _hasSyncedContacts.value = true
                    return@launch
                }

                val lookupHashes = buildList {
                    deviceContacts.forEach { c ->
                        add(c.phoneHash)
                        c.shortHash?.let { add(it) }
                    }
                }.distinct()

                val hashMatches = repository.lookupPhoneHashes(lookupHashes)

                val matched = mutableListOf<MatchedElziContact>()
                val toInvite = mutableListOf<DeviceContact>()
                val seenMatchedUids = mutableSetOf<String>()

                deviceContacts.forEach { contact ->
                    val found = hashMatches[contact.phoneHash]
                        ?: contact.shortHash?.let { hashMatches[it] }
                    if (found != null) {
                        if (found.userId != currentUserId && seenMatchedUids.add(found.userId)) {
                            matched.add(
                                MatchedElziContact(
                                    contactName = contact.name,
                                    contactNumber = contact.displayNumber,
                                    profile = found,
                                )
                            )
                        }
                    } else {
                        toInvite.add(contact)
                    }
                }

                _matchedContactsOnElzi.value = matched.sortedBy { it.contactName.lowercase() }
                _contactsToInvite.value = toInvite.sortedBy { it.name.lowercase() }
                _hasSyncedContacts.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Contact sync failed: ${e.localizedMessage}")
                _statusBanner.value = "Could not sync contacts right now"
            } finally {
                _isSyncingContacts.value = false
            }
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
        messageParticipantUids: List<String> = emptyList(),
    ): List<SecretKey> {
        val result = mutableListOf<SecretKey>()
        // Primary: deterministic chat-scoped AES-256-GCM key (identical on all phones/reinstalls)
        result.add(cryptoManager.deriveChatSessionKey(thread.id, thread.participantUids))
        // Preserve decryption for historical group messages created before members joined/left
        if (messageParticipantUids.isNotEmpty() && messageParticipantUids != thread.participantUids) {
            result.add(cryptoManager.deriveChatSessionKey(thread.id, messageParticipantUids))
        }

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
        blockedSet: Set<String>,
        keys: IdentityKeyBundle,
    ): ChatListItem {
        val isVault = thread.chatType == "vault"
        val isGroup = thread.chatType == "group"
        val peerUid = when {
            isVault || isGroup -> currentUserId
            thread.creatorUid == currentUserId -> thread.peerUid
            else -> thread.creatorUid
        }
        val isOfficialAdmin = thread.creatorName == OFFICIAL_ADMIN_SENDER
        val livePeerProfile = directoryByUid[peerUid]
        val title = when {
            isVault -> "${livePeerProfile?.displayName ?: "You"} (You)"
            isGroup -> thread.groupName?.ifBlank { thread.peerName } ?: "Group"
            isOfficialAdmin && thread.creatorUid != currentUserId -> OFFICIAL_ADMIN_SENDER
            isOfficialAdmin && thread.creatorUid == currentUserId -> "${livePeerProfile?.displayName ?: thread.peerName} (Official)"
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
                    thread.lastMessageType == "video" -> "Video"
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
            isOfficialAdmin = isOfficialAdmin,
            isBlocked = !isVault && !isGroup && !isOfficialAdmin && peerUid in blockedSet,
        )
    }

    // --- PRIVACY-FIRST BROADCAST CHANNELS ---

    fun openChannel(channelId: String?) {
        _activeChannelId.value = channelId
    }

    fun createChannel(
        name: String,
        handle: String,
        description: String,
        category: String,
        accentColor: Int,
        asOfficial: Boolean = false,
        onCreated: (BroadcastChannel) -> Unit = {},
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowChannels) && !isManisoftAdmin) {
            _statusBanner.value = "Broadcast Channels are temporarily paused by Mani\$oft"
            return
        }
        val officialFlag = asOfficial && isManisoftAdmin
        val me = ownProfile.value
        viewModelScope.launch {
            repository.createChannel(
                name = name,
                handle = handle,
                description = description,
                category = category,
                accentColor = accentColor.toLong(),
                ownerName = me?.displayName ?: "Creator",
                asOfficial = officialFlag,
            )
                .onSuccess { channel ->
                    _statusBanner.value = if (officialFlag) {
                        "Official verified channel \"${channel.name}\" launched"
                    } else {
                        "Channel \"${channel.name}\" created"
                    }
                    if (officialFlag) {
                        logAdminAudit(
                            action = "CREATE_OFFICIAL_CHANNEL",
                            category = "comms",
                            severity = "info",
                            targetLabel = channel.formattedHandle,
                            summary = "Launched Official Verified Channel \"${channel.name}\"",
                        )
                    }
                    onCreated(channel)
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not create channel" }
        }
    }

    fun toggleFollowChannel(channel: BroadcastChannel) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val following = currentUserId in channel.followerUids
        viewModelScope.launch {
            repository.toggleFollowChannel(channel.id, following)
                .onSuccess {
                    _statusBanner.value = if (following) {
                        "Unfollowed ${channel.name}"
                    } else {
                        "Following ${channel.name} privately"
                    }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update follow status" }
        }
    }

    fun publishChannelPost(
        channel: BroadcastChannel,
        text: String,
        imageUri: Uri? = null,
    ) {
        if (isCurrentUserSuspended) {
            _statusBanner.value = "Account suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowChannels) && !isManisoftAdmin) {
            _statusBanner.value = "Broadcast Channels are temporarily paused by Mani\$oft"
            return
        }
        if (channel.suspended && !isManisoftAdmin) {
            _statusBanner.value = "This channel is suspended by $OFFICIAL_ADMIN_SENDER"
            return
        }
        val me = ownProfile.value
        val dataSaver = userAccount.value?.dataSaverEnabled ?: false
        viewModelScope.launch {
            _isPublishingChannelPost.value = true
            try {
                var imgB64: String? = null
                if (imageUri != null) {
                    val prepared = mediaProcessor.prepareFromUri(imageUri, dataSaver)
                    if (prepared.isFailure) {
                        _statusBanner.value = prepared.exceptionOrNull()?.localizedMessage ?: "Could not process photo"
                        return@launch
                    }
                    imgB64 = Base64.encodeToString(prepared.getOrThrow().jpegBytes, Base64.NO_WRAP)
                }
                repository.publishChannelPost(
                    channel = channel,
                    authorName = me?.displayName ?: channel.name,
                    text = text,
                    imageBase64 = imgB64,
                )
                    .onSuccess { _statusBanner.value = "Broadcast published to ${channel.name}" }
                    .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not publish broadcast" }
            } finally {
                _isPublishingChannelPost.value = false
            }
        }
    }

    fun toggleChannelPostReaction(channelId: String, post: ChannelPost, emoji: String) {
        if (isCurrentUserSuspended) return
        viewModelScope.launch {
            repository.toggleChannelPostReaction(
                channelId = channelId,
                postId = post.id,
                currentReactions = post.reactions,
                emoji = emoji,
            )
        }
    }

    fun markChannelPostViewed(channelId: String, post: ChannelPost) {
        if (currentUserId in post.viewerUids) return
        viewModelScope.launch {
            repository.markChannelPostViewed(channelId, post.id)
        }
    }

    fun pinChannelPost(channel: BroadcastChannel, post: ChannelPost?) {
        viewModelScope.launch {
            val preview = post?.let { p ->
                when {
                    p.text.isNotBlank() -> p.text.take(140)
                    !p.imageBase64.isNullOrBlank() -> "📷 Pinned photo update"
                    else -> "Pinned broadcast"
                }
            }
            repository.pinChannelPost(channel.id, post?.id, preview)
                .onSuccess {
                    _statusBanner.value = if (post == null) "Announcement unpinned" else "Pinned to top of ${channel.name}"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update pinned post" }
        }
    }

    fun deleteChannelPost(channel: BroadcastChannel, post: ChannelPost) {
        viewModelScope.launch {
            repository.deleteChannelPost(channel.id, post.id)
                .onSuccess {
                    if (channel.pinnedPostId == post.id) {
                        repository.pinChannelPost(channel.id, null, null)
                    }
                    _statusBanner.value = "Channel post deleted"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not delete post" }
        }
    }

    fun deleteChannel(channel: BroadcastChannel) {
        viewModelScope.launch {
            repository.deleteChannel(channel.id)
                .onSuccess {
                    if (_activeChannelId.value == channel.id) _activeChannelId.value = null
                    _statusBanner.value = "Channel \"${channel.name}\" deleted"
                    if (isManisoftAdmin && channel.ownerUid != currentUserId) {
                        logAdminAudit(
                            action = "DELETE_CHANNEL",
                            category = "moderation",
                            severity = "critical",
                            targetLabel = channel.formattedHandle,
                            summary = "Deleted channel \"${channel.name}\" (${channel.followerCount} followers)",
                        )
                    }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not delete channel" }
        }
    }

    fun adminToggleChannelVerified(channel: BroadcastChannel, verified: Boolean) {
        if (!isManisoftAdmin) return
        viewModelScope.launch {
            repository.adminUpdateChannelGovernance(
                channelId = channel.id,
                verified = verified,
                suspended = channel.suspended,
            )
                .onSuccess {
                    _statusBanner.value = if (verified) {
                        "Verified badge granted to ${channel.name}"
                    } else {
                        "Verified badge removed from ${channel.name}"
                    }
                    logAdminAudit(
                        action = if (verified) "VERIFY_CHANNEL" else "UNVERIFY_CHANNEL",
                        category = "moderation",
                        severity = "info",
                        targetLabel = channel.formattedHandle,
                        summary = "${if (verified) "Granted" else "Revoked"} official verification on \"${channel.name}\"",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update verification" }
        }
    }

    fun adminToggleChannelSuspended(channel: BroadcastChannel, suspended: Boolean) {
        if (!isManisoftAdmin) return
        viewModelScope.launch {
            repository.adminUpdateChannelGovernance(
                channelId = channel.id,
                verified = channel.verified,
                suspended = suspended,
            )
                .onSuccess {
                    _statusBanner.value = if (suspended) {
                        "Channel \"${channel.name}\" suspended"
                    } else {
                        "Channel \"${channel.name}\" restored"
                    }
                    logAdminAudit(
                        action = if (suspended) "SUSPEND_CHANNEL" else "RESTORE_CHANNEL",
                        category = "moderation",
                        severity = if (suspended) "warning" else "info",
                        targetLabel = channel.formattedHandle,
                        summary = "${if (suspended) "Suspended" else "Restored"} broadcast channel \"${channel.name}\"",
                    )
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update channel status" }
        }
    }

    // --- EXPIRING E2EE CALL INVITE LINKS & VERIFIED CONTACT CARD SHARING ---

    fun createCallInvite(
        callType: String,
        topic: String,
        ttlHours: Long,
        onResult: (Result<CallInvite>) -> Unit = {},
    ) {
        if (isCurrentUserSuspended) {
            val err = IllegalStateException("Account suspended by $OFFICIAL_ADMIN_SENDER")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowCalls || !cfg.allowCallLinks) && !isManisoftAdmin) {
            val err = IllegalStateException("Shareable call links are temporarily paused by Mani\$oft")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        if (callType == "video" && !cfg.allowVideoCalls && !isManisoftAdmin) {
            val err = IllegalStateException("Video calling is temporarily paused by Mani\$oft")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        val me = ownProfile.value ?: DirectoryProfile(
            userId = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Elzi Host",
        )
        viewModelScope.launch {
            val res = repository.createCallInvite(
                hostName = me.displayName,
                hostColor = me.avatarColor,
                callType = callType,
                topic = topic,
                ttlHours = ttlHours,
            )
            res.onSuccess { invite ->
                _statusBanner.value = "Created E2EE call link ${invite.formattedCode}"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Unable to create call link"
            }
            onResult(res)
        }
    }

    fun lookupCallInvite(
        rawCode: String,
        onResult: (Result<CallInvite?>) -> Unit,
    ) {
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowCallLinks) && !isManisoftAdmin) {
            onResult(Result.failure(IllegalStateException("Shareable call links are temporarily paused by Mani\$oft")))
            return
        }
        viewModelScope.launch {
            onResult(repository.lookupCallInvite(rawCode))
        }
    }

    fun joinCallByInvite(
        invite: CallInvite,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        if (isCurrentUserSuspended) {
            val err = IllegalStateException("Account suspended by $OFFICIAL_ADMIN_SENDER")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        if (invite.hostUid == currentUserId) {
            val err = IllegalStateException("This is your own call link — share it with a contact to join.")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        if (!invite.isUsableAt()) {
            val err = IllegalStateException("This call link has expired or been revoked.")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        val cfg = platformConfig.value
        if ((cfg.maintenanceMode || !cfg.allowCalls || !cfg.allowCallLinks) && !isManisoftAdmin) {
            val err = IllegalStateException("Call links are temporarily paused by Mani\$oft")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        if (invite.callType == "video" && !cfg.allowVideoCalls && !isManisoftAdmin) {
            val err = IllegalStateException("Video calling is temporarily paused by Mani\$oft")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        if (invite.hostUid in userAccount.value?.blockedUids.orEmpty()) {
            val err = IllegalStateException("Unblock ${invite.hostName} to connect via this link.")
            _statusBanner.value = err.message
            onResult(Result.failure(err))
            return
        }
        viewModelScope.launch {
            repository.redeemCallInvite(invite.code)
                .onSuccess {
                    startCall(invite.hostUid, invite.hostName, invite.callType)
                    _statusBanner.value = "Connecting E2EE ${invite.callType} call with ${invite.hostName}…"
                    onResult(Result.success(Unit))
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to redeem call link"
                    onResult(Result.failure(err))
                }
        }
    }

    fun revokeCallInvite(invite: CallInvite, isAdminAction: Boolean = false) {
        viewModelScope.launch {
            repository.revokeCallInvite(invite.code)
                .onSuccess {
                    _statusBanner.value = "Revoked call link ${invite.formattedCode}"
                    if (isAdminAction && isManisoftAdmin) {
                        logAdminAudit(
                            action = "REVOKE_CALL_INVITE",
                            category = "moderation",
                            severity = "warning",
                            targetLabel = invite.formattedCode,
                            summary = "Revoked ${invite.callType} call link hosted by ${invite.hostName} (${invite.usesCount} uses)",
                        )
                    }
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to revoke call link" }
        }
    }

    fun sendContactCard(
        chatItem: ChatListItem,
        contact: DirectoryProfile,
        replyTo: ReplyContext? = null,
    ) {
        val fingerprint = when {
            contact.keyFingerprint.isNotBlank() -> contact.keyFingerprint
            contact.publicKey.isNotBlank() -> cryptoManager.computeOwnFingerprint(contact.publicKey)
            else -> "ELZI-VERIFIED"
        }
        val payload = ElziMessageFormatter.encodeContactCard(
            userId = contact.userId,
            displayName = contact.displayName,
            handle = contact.handle,
            avatarColor = contact.avatarColor.toInt(),
            keyFingerprint = fingerprint,
            statusBio = contact.statusBio,
        )
        sendTextMessage(chatItem = chatItem, plaintext = payload, replyTo = replyTo)
    }

    fun openDirectChatFromContactCard(card: ElziContactCard) {
        if (card.userId.isBlank() || card.userId == currentUserId) {
            _statusBanner.value = "That's your own verified Elzi identity card"
            return
        }
        val directoryList = (directoryState.value as? UiState.Success)?.data.orEmpty()
        val cached = directoryList.firstOrNull { it.userId == card.userId }
            ?: matchedContactsOnElzi.value.firstOrNull { it.profile.userId == card.userId }?.profile
        if (cached != null) {
            openDirectChat(cached)
            return
        }
        viewModelScope.launch {
            val fetched = repository.fetchDirectoryProfile(card.userId)
            val target = fetched ?: DirectoryProfile(
                userId = card.userId,
                displayName = card.displayName,
                handle = card.handle,
                statusBio = card.statusBio,
                avatarColor = card.avatarColor.toLong(),
            )
            openDirectChat(target)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceNoteManager.releaseAll()
        teardownCallMedia()
    }

    private companion object {
        const val TAG = "ElziVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
