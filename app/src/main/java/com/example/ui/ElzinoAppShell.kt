package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutFromElzi
import com.example.crypto.ElziCryptoManager
import com.example.data.AppLifecycleGateState
import com.example.data.ChatListItem
import com.example.data.ChatReadCursorStore
import com.example.data.DEFAULT_SECRET_PIN
import com.example.data.ElziCallAudioEngine
import com.example.data.ElziNotificationManager
import com.example.data.ElziRepository
import com.example.data.MediaProcessor
import com.example.data.NetworkMonitor
import com.example.data.NotificationDeepLinkBus
import com.example.data.ScheduledMessageStore
import com.example.data.UiState
import com.example.data.VoiceNoteManager
import com.example.viewmodel.ElziViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

private enum class ElziTab { CHATS, UPDATES, CALLS, SETTINGS }

fun shareElziInvite(
    context: Context,
    handle: String?,
    downloadUrl: String? = null,
    contactName: String? = null,
) {
    com.example.data.PhoneContactsManager.shareElziAppInvite(
        context = context,
        contactName = contactName,
        senderHandle = handle,
        downloadUrl = downloadUrl,
        attachAppFile = true,
    )
}

@Composable
fun ElziRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var checkingAutoSignIn by remember { mutableStateOf(auth.currentUser == null) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
            if (firebaseAuth.currentUser != null) {
                checkingAutoSignIn = false
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    currentUser = auth.currentUser
                    checkingAutoSignIn = false
                },
                onUnauthenticated = { checkingAutoSignIn = false },
            )
        } else {
            currentUser = auth.currentUser
            checkingAutoSignIn = false
        }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                AuthenticatedElziShell(
                    currentUserId = user.uid,
                    onSignOut = { preCleanup ->
                        signOutFromElzi(
                            credentialManager = credentialManager,
                            scope = scope,
                            beforeSignOut = preCleanup,
                            onSignOutComplete = { currentUser = null },
                        )
                    },
                )
            }
        }
        checkingAutoSignIn -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = { currentUser = auth.currentUser },
            )
        }
    }
}

@Composable
private fun AuthenticatedElziShell(
    currentUserId: String,
    onSignOut: (suspend () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val viewModel: ElziViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ElziViewModel(
                    repository = ElziRepository(db),
                    cryptoManager = ElziCryptoManager(app),
                    mediaProcessor = MediaProcessor(app),
                    voiceNoteManager = VoiceNoteManager(app),
                    callAudioEngine = ElziCallAudioEngine(app),
                    networkMonitor = NetworkMonitor(app),
                    notificationManager = ElziNotificationManager(app),
                    currentUserId = currentUserId,
                    appContext = app.applicationContext,
                )
            }
        }
    )

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminDirectoryUsers.collectAsStateWithLifecycle()
    val adminGroups by viewModel.adminGroups.collectAsStateWithLifecycle()
    val adminAllCalls by viewModel.adminAllCalls.collectAsStateWithLifecycle()
    val myCallInvites by viewModel.myCallInvites.collectAsStateWithLifecycle()
    val adminCallInvites by viewModel.adminCallInvites.collectAsStateWithLifecycle()
    val userReports by viewModel.userReports.collectAsStateWithLifecycle()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val activeCallSession by viewModel.activeCallSession.collectAsStateWithLifecycle()
    val callLiveState by viewModel.callLiveState.collectAsStateWithLifecycle()
    val remoteCallVideoBitmap by viewModel.remoteCallVideoBitmap.collectAsStateWithLifecycle()
    val localCallAudioLevel by viewModel.localCallAudioLevel.collectAsStateWithLifecycle()
    val remoteCallAudioLevel by viewModel.remoteCallAudioLevel.collectAsStateWithLifecycle()
    val callMicHardwareActive by viewModel.callMicHardwareActive.collectAsStateWithLifecycle()
    val starredMessages by viewModel.starredMessages.collectAsStateWithLifecycle()
    val rawCipherRecords by viewModel.rawCipherRecords.collectAsStateWithLifecycle()
    val vaultStats by viewModel.vaultStats.collectAsStateWithLifecycle()
    val ownProfile by viewModel.ownProfile.collectAsStateWithLifecycle()
    val userAccount by viewModel.userAccount.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val activeChatItem by viewModel.activeChatItem.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val queuedOutboxCount by viewModel.queuedOutboxCount.collectAsStateWithLifecycle()
    val isSendingMedia by viewModel.isSendingMedia.collectAsStateWithLifecycle()
    val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val isRecordingPaused by viewModel.isRecordingPaused.collectAsStateWithLifecycle()
    val recordingAmplitudes by viewModel.recordingAmplitudes.collectAsStateWithLifecycle()
    val recordingSeconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()
    val playingVoiceMessageId by viewModel.playingVoiceMessageId.collectAsStateWithLifecycle()
    val isVoicePlaybackPaused by viewModel.isVoicePlaybackPaused.collectAsStateWithLifecycle()
    val voicePlaybackSpeed by viewModel.voicePlaybackSpeed.collectAsStateWithLifecycle()
    val voicePlaybackProgress by viewModel.voicePlaybackProgress.collectAsStateWithLifecycle()
    val voicePlaybackPositionSec by viewModel.voicePlaybackPositionSec.collectAsStateWithLifecycle()
    val voicePlaybackDurationSec by viewModel.voicePlaybackDurationSec.collectAsStateWithLifecycle()
    val activeVoicePlayback by viewModel.activeVoicePlayback.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val identityKeys by viewModel.identityKeys.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()
    val adminAuditLogs by viewModel.adminAuditLogs.collectAsStateWithLifecycle()
    val adminGroupInvites by viewModel.adminGroupInvites.collectAsStateWithLifecycle()
    val adminChannels by viewModel.adminChannels.collectAsStateWithLifecycle()
    val channelsState by viewModel.channelsState.collectAsStateWithLifecycle()
    val activeChannelId by viewModel.activeChannelId.collectAsStateWithLifecycle()
    val activeChannelPostsState by viewModel.activeChannelPostsState.collectAsStateWithLifecycle()
    val isPublishingChannelPost by viewModel.isPublishingChannelPost.collectAsStateWithLifecycle()
    val globalSearchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
    val isSearchingGlobal by viewModel.isSearchingGlobal.collectAsStateWithLifecycle()
    val pendingJumpToMessageId by viewModel.pendingJumpToMessageId.collectAsStateWithLifecycle()
    val matchedContactsOnElzi by viewModel.matchedContactsOnElzi.collectAsStateWithLifecycle()
    val contactsToInvite by viewModel.contactsToInvite.collectAsStateWithLifecycle()
    val isSyncingContacts by viewModel.isSyncingContacts.collectAsStateWithLifecycle()
    val hasSyncedContacts by viewModel.hasSyncedContacts.collectAsStateWithLifecycle()
    val readCursors by ChatReadCursorStore.cursors.collectAsStateWithLifecycle()
    val pendingDeepLink by NotificationDeepLinkBus.pending.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    var currentTab by remember { mutableStateOf(ElziTab.CHATS) }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var showJoinGroupSheet by remember { mutableStateOf(false) }
    var showStarredDialog by remember { mutableStateOf(false) }
    var showSecretPinGate by remember { mutableStateOf(false) }
    var showSecretPanel by remember { mutableStateOf(false) }
    var showCreateOfficialChannelSheet by remember { mutableStateOf(false) }
    var dismissedOnboardingLocally by remember(currentUserId) { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Request Android 13+ POST_NOTIFICATIONS once after sign-in so alerts work out of the box
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* handled gracefully via Settings status */ }

    LaunchedEffect(currentUserId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Track foreground vs background so notifications fire whenever Elzi is backgrounded
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setAppInForeground(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> viewModel.setAppInForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Consume WhatsApp-style tap-to-open-chat notification deep links
    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        when {
            !link.chatId.isNullOrBlank() -> {
                currentTab = ElziTab.CHATS
                viewModel.selectChat(link.chatId)
            }
            link.tab == ElziNotificationManager.TAB_CALLS -> {
                viewModel.selectChat(null)
                currentTab = ElziTab.CALLS
            }
            link.tab == ElziNotificationManager.TAB_CHATS -> {
                currentTab = ElziTab.CHATS
            }
        }
        NotificationDeepLinkBus.consume(link.eventId)
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val allChatsList = (chatsState as? UiState.Success)?.data.orEmpty()
    val unreadChatsCount = remember(allChatsList, readCursors, currentUserId) {
        allChatsList.count { chat ->
            !chat.isVault && ChatReadCursorStore.hasUnread(
                chatId = chat.thread.id,
                lastMessageAtMs = chat.thread.lastMessageAtMs,
                lastSenderUid = chat.thread.lastSenderUid,
                currentUserId = currentUserId,
            )
        }
    }
    val stealthMode = userAccount?.stealthMode ?: false
    val isUserSuspended = !viewModel.isManisoftAdmin && (currentUserId in platformConfig.suspendedUids)
    val lifecycleGate = remember(platformConfig, viewModel.isManisoftAdmin) {
        platformConfig.evaluateLifecycleGate(
            installedVersionCode = BuildConfig.VERSION_CODE,
            isOwnerAdmin = viewModel.isManisoftAdmin,
        )
    }
    val showOwnerOverrideBanner = viewModel.isManisoftAdmin && (
        platformConfig.appKillSwitch ||
            platformConfig.minRequiredVersionCode > BuildConfig.VERSION_CODE ||
            platformConfig.latestVersionCode > BuildConfig.VERSION_CODE
        )

    // Automatic Send-Later dispatcher for Scheduled Messages
    LaunchedEffect(allChatsList, ownProfile?.userId) {
        if (ownProfile == null || allChatsList.isEmpty()) return@LaunchedEffect
        while (true) {
            val due = ScheduledMessageStore.dueMessages()
            if (due.isNotEmpty()) {
                due.forEach { queued ->
                    val targetChat = allChatsList.firstOrNull { it.thread.id == queued.chatId }
                    if (targetChat != null) {
                        ScheduledMessageStore.remove(context, queued.id)
                        viewModel.sendTextMessage(targetChat, queued.text, null)
                        viewModel.showBanner("Scheduled message sent")
                    }
                }
            }
            delay(5_000L)
        }
    }

    @Composable
    fun RenderChatRoom(openChat: ChatListItem, showBack: Boolean, modifier: Modifier) {
        ChatRoomScreen(
            chatItem = openChat,
            allChats = allChatsList,
            messagesState = activeMessagesState,
            currentUserId = currentUserId,
            isOnline = isOnline,
            isSendingMedia = isSendingMedia,
            isRecordingVoice = isRecordingVoice,
            recordingSeconds = recordingSeconds,
            playingVoiceMessageId = playingVoiceMessageId,
            voicePlaybackSpeed = voicePlaybackSpeed,
            showBackButton = showBack,
            safetyNumberGroups = viewModel.getSafetyNumber(openChat),
            onBack = { viewModel.selectChat(null) },
            onSendText = { text, reply -> viewModel.sendTextMessage(openChat, text, reply) },
            onSendPoll = { question, options -> viewModel.sendEncryptedPoll(openChat, question, options) },
            onSendChecklist = { title, items -> viewModel.sendEncryptedChecklist(openChat, title, items) },
            onToggleChecklistItem = viewModel::toggleChecklistItem,
            onSendEvent = { title, dt, loc, note -> viewModel.sendEncryptedEvent(openChat, title, dt, loc, note) },
            onSendSticker = { sticker -> viewModel.sendSticker(openChat, sticker) },
            onSendTicTacToe = { viewModel.sendTicTacToeGame(openChat) },
            onPlayTicTacToeMove = viewModel::playTicTacToeMove,
            onSendBillSplit = { title, cur, amt, count -> viewModel.sendBillSplit(openChat, title, cur, amt, count) },
            onSendCountdown = { title, epoch -> viewModel.sendCountdown(openChat, title, epoch) },
            onSendQuiz = { q, opts, idx -> viewModel.sendQuiz(openChat, q, opts, idx) },
            onSendPhotoUri = { uri, caption, reply -> viewModel.sendPhotoFromUri(openChat, uri, caption, reply) },
            onSendCameraBitmap = { bmp, caption, reply -> viewModel.sendPhotoFromBitmap(openChat, bmp, caption, reply) },
            onSendDocumentUri = { uri, reply -> viewModel.sendDocumentFromUri(openChat, uri, reply) },
            onSaveDecryptedFile = viewModel::saveDecryptedFile,
            onStartVoiceRecording = viewModel::startVoiceRecording,
            onCancelVoiceRecording = viewModel::cancelVoiceRecording,
            onStopAndSendVoiceNote = { reply -> viewModel.stopAndSendVoiceNote(openChat, reply) },
            onToggleVoicePlayback = viewModel::toggleVoiceNotePlayback,
            onCycleVoiceSpeed = viewModel::cycleVoicePlaybackSpeed,
            onToggleReaction = viewModel::toggleReaction,
            onEditMessage = { msgId, newText -> viewModel.editMessage(openChat, msgId, newText) },
            onForwardMessage = viewModel::forwardMessage,
            onStarMessage = { msg -> viewModel.starMessage(openChat, msg) },
            onRecallMessage = { msgId -> viewModel.recallMessage(openChat.thread.id, msgId) },
            onRecallMessages = { ids -> viewModel.recallMessages(openChat.thread.id, ids) },
            onTypingChanged = { active -> viewModel.notifyTyping(openChat.thread.id, active) },
            onSetDisappearingTimer = { sec -> viewModel.setDisappearingTimer(openChat.thread.id, sec) },
            onTogglePin = { viewModel.togglePinChat(openChat) },
            onToggleMute = { viewModel.toggleMuteChat(openChat) },
            onStartVoiceCall = { viewModel.startCall(openChat.peerUid, openChat.title, "voice") },
            onStartVideoCall = { viewModel.startCall(openChat.peerUid, openChat.title, "video") },
            onMarkVisibleRead = { viewModel.markVisibleMessagesRead(openChat.thread.id, it) },
            onReportUser = { reportedUid, reportedName, reason, details ->
                viewModel.submitUserReport(reportedUid, reportedName, openChat.thread.id, reason, details)
            },
            onReportUserWithBlock = { reportedUid, reportedName, reason, details, alsoBlock ->
                viewModel.submitUserReport(reportedUid, reportedName, openChat.thread.id, reason, details, alsoBlock)
            },
            onToggleBlockUser = { viewModel.toggleBlockUser(openChat.peerUid, openChat.title) },
            onShowMessage = viewModel::showBanner,
            allowBurnMessages = platformConfig.allowBurnMessages || viewModel.isManisoftAdmin,
            onSendBurnMessage = { sec, text, reply -> viewModel.sendBurnMessage(openChat, sec, text, reply) },
            slowModeSeconds = platformConfig.slowModeSeconds,
            isSlowModeExempt = viewModel.isManisoftAdmin,
            pendingJumpToMessageId = pendingJumpToMessageId,
            onClearPendingJump = viewModel::clearPendingJumpMessage,
            directoryProfiles = (directoryState as? UiState.Success)?.data.orEmpty(),
            onUpdateGroupSettings = { name, color, desc, adminOnly, slowSec ->
                viewModel.updateGroupSettings(openChat.thread, name, color, desc, adminOnly, slowSec)
            },
            onToggleGroupMemberAdmin = { targetUid ->
                val profiles = (directoryState as? UiState.Success)?.data.orEmpty()
                val targetName = profiles.firstOrNull { it.userId == targetUid }?.displayName?.ifBlank { "Member" } ?: "Member"
                viewModel.toggleGroupMemberAdmin(openChat.thread, targetUid, targetName)
            },
            onAddGroupMembers = { members ->
                viewModel.addGroupMembers(openChat.thread, members)
            },
            onRemoveGroupMember = { targetUid, targetName ->
                viewModel.removeGroupMember(openChat.thread, targetUid, targetName)
            },
            onLeaveGroup = { viewModel.leaveGroup(openChat.thread) },
            onRetryQueuedMessage = { msgId -> viewModel.retryQueuedMessage(openChat, msgId) },
            onDiscardQueuedMessage = viewModel::discardQueuedMessage,
            isRecordingPaused = isRecordingPaused,
            recordingAmplitudes = recordingAmplitudes,
            isVoicePlaybackPaused = isVoicePlaybackPaused,
            voicePlaybackProgress = voicePlaybackProgress,
            voicePlaybackPositionSec = voicePlaybackPositionSec,
            onTogglePauseRecording = viewModel::togglePauseVoiceRecording,
            onSeekVoicePlayback = viewModel::seekVoicePlayback,
            allowVoiceNotes = platformConfig.allowVoiceNotes || viewModel.isManisoftAdmin,
            allowMediaUploads = platformConfig.allowMediaUploads || viewModel.isManisoftAdmin,
            allowVideoMessages = platformConfig.allowVideoMessages || viewModel.isManisoftAdmin,
            maxVideoMessageSeconds = platformConfig.effectiveMaxVideoMessageSeconds,
            onInspectVideo = viewModel::inspectVideoForStory,
            onSendVideoUri = { uri, caption, startMs, endMs, reply ->
                viewModel.sendVideoFromUri(openChat, uri, caption, startMs, endMs, reply)
            },
            onResolveEncryptedVideoFile = { msg -> viewModel.resolveEncryptedVideoFile(openChat, msg) },
            sharedPins = remember(openChat.thread.pinnedMessages, openChat.thread.id, openChat.peerPublicKey) {
                viewModel.decryptSharedPins(openChat)
            },
            allowSharedPins = platformConfig.allowSharedPins || viewModel.isManisoftAdmin,
            maxPinnedMessages = platformConfig.effectiveMaxPinnedMessages,
            onPinMessageShared = { msg, durationHours ->
                viewModel.pinMessageShared(openChat, msg, durationHours)
            },
            onUnpinMessageShared = { messageId ->
                viewModel.unpinMessageShared(openChat, messageId)
            },
            allowGroupInvites = platformConfig.allowGroupInvites || viewModel.isManisoftAdmin,
            onLookupGroupInvite = { rawCode, cb ->
                viewModel.lookupGroupInvite(rawCode, cb)
            },
            onCreateOrRotateGroupInvite = { maxUses, durationHours, cb ->
                viewModel.createOrRotateGroupInvite(openChat.thread, maxUses, durationHours, cb)
            },
            onRevokeGroupInvite = { onDone ->
                viewModel.revokeGroupInvite(openChat.thread, onDone)
            },
            onSendContactCard = { profile, reply ->
                viewModel.sendContactCard(openChat, profile, reply)
            },
            onOpenContactCardChat = { card ->
                viewModel.openDirectChatFromContactCard(card)
            },
            onCallContactCard = { card ->
                viewModel.startCall(card.userId, card.displayName, "voice")
            },
            modifier = modifier,
        )
    }

    CompositionLocalProvider(LocalSecretPanelTrigger provides { showSecretPinGate = true }) {
        if (lifecycleGate == AppLifecycleGateState.KILL_SWITCHED || lifecycleGate == AppLifecycleGateState.VERSION_BLOCKED) {
            AppBlockedOrKilledScreen(
                gateState = lifecycleGate,
                platformConfig = platformConfig,
                onOpenUpdateUrl = { url -> openSafeHttpsUrl(context, url) },
                onSignOutClick = { onSignOut { viewModel.markOfflineBeforeSignOut() } },
                onOwnerSecretTrigger = { showSecretPinGate = true },
            )
        } else {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isExpanded = maxWidth >= 760.dp

            if (isExpanded) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.statusBarsPadding(),
                        ) {
                            Spacer(Modifier.height(12.dp))
                            NavigationRailItem(
                                selected = currentTab == ElziTab.CHATS,
                                onClick = { currentTab = ElziTab.CHATS },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (unreadChatsCount > 0) {
                                                Badge(modifier = Modifier.testTag("nav_chats_unread_badge")) {
                                                    Text(if (unreadChatsCount > 99) "99+" else unreadChatsCount.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            if (currentTab == ElziTab.CHATS) Icons.Filled.Chat else Icons.Outlined.Chat,
                                            contentDescription = stringResource(R.string.nav_chats)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_chats)) },
                                modifier = Modifier.testTag("nav_chats"),
                            )
                            NavigationRailItem(
                                selected = currentTab == ElziTab.UPDATES,
                                onClick = { currentTab = ElziTab.UPDATES },
                                icon = {
                                    Icon(
                                        if (currentTab == ElziTab.UPDATES) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge,
                                        contentDescription = stringResource(R.string.nav_updates)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_updates)) },
                                modifier = Modifier.testTag("nav_updates"),
                            )
                            NavigationRailItem(
                                selected = currentTab == ElziTab.CALLS,
                                onClick = { currentTab = ElziTab.CALLS },
                                icon = {
                                    Icon(
                                        if (currentTab == ElziTab.CALLS) Icons.Filled.Call else Icons.Outlined.Call,
                                        contentDescription = stringResource(R.string.nav_calls)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_calls)) },
                                modifier = Modifier.testTag("nav_calls"),
                            )
                            NavigationRailItem(
                                selected = currentTab == ElziTab.SETTINGS,
                                onClick = { currentTab = ElziTab.SETTINGS },
                                icon = {
                                    Icon(
                                        if (currentTab == ElziTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.nav_settings)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_settings)) },
                                modifier = Modifier.testTag("nav_settings"),
                            )
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        if (currentTab == ElziTab.SETTINGS) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .statusBarsPadding()
                            ) {
                                AnimatedVisibility(visible = !isOnline || queuedOutboxCount > 0) {
                                    OfflineStatusBanner(queuedOutboxCount = queuedOutboxCount)
                                }
                                AnimatedVisibility(visible = showOwnerOverrideBanner) {
                                    OwnerLifecycleOverrideBanner(
                                        platformConfig = platformConfig,
                                        onOpenCommandCenter = { showSecretPinGate = true },
                                    )
                                }
                                AnimatedVisibility(visible = lifecycleGate == AppLifecycleGateState.OUTDATED_WARNING) {
                                    OutdatedVersionWarningBanner(
                                        platformConfig = platformConfig,
                                        onOpenUpdateUrl = { url -> openSafeHttpsUrl(context, url) },
                                    )
                                }
                                AnimatedVisibility(
                                    visible = platformConfig.bannerText.isNotBlank() || platformConfig.maintenanceMode || isUserSuspended
                                ) {
                                    GlobalPlatformBanner(
                                        platformConfig = platformConfig,
                                        isUserSuspended = isUserSuspended,
                                    )
                                }
                                SettingsScreen(
                                    ownProfile = ownProfile,
                                    userAccount = userAccount,
                                    starredCount = starredMessages.size,
                                    onOpenStarred = { showStarredDialog = true },
                                    onInviteFriends = {
                                        shareElziInvite(
                                            context = context,
                                            handle = ownProfile?.handle,
                                            downloadUrl = platformConfig.safeHttpsUpdateUrl,
                                        )
                                    },
                                    onSaveProfile = viewModel::updateProfile,
                                    onSavePhoneAndPrivacy = { phone, isPrivate ->
                                        viewModel.savePhoneAndPrivacy(phone, isPrivate)
                                    },
                                    onUpdateAccountSettings = viewModel::updateAccountSettings,
                                    onGhostPresenceChanged = viewModel::syncGhostPresence,
                                    onSendTestNotification = viewModel::sendTestNotification,
                                    knownProfiles = ((directoryState as? UiState.Success)?.data.orEmpty() +
                                        matchedContactsOnElzi.map { it.profile }).distinctBy { it.userId },
                                    enforceAntiSpamShieldGlobal = platformConfig.enforceAntiSpamShield,
                                    onUnblockUser = viewModel::toggleBlockUser,
                                    onToggleSilenceUnknownCallers = viewModel::setSilenceUnknownCallers,
                                    onSignOutClick = { onSignOut { viewModel.markOfflineBeforeSignOut() } },
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .width(350.dp)
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                            ) {
                                AnimatedVisibility(visible = !isOnline || queuedOutboxCount > 0) {
                                    OfflineStatusBanner(queuedOutboxCount = queuedOutboxCount)
                                }
                                AnimatedVisibility(visible = showOwnerOverrideBanner) {
                                    OwnerLifecycleOverrideBanner(
                                        platformConfig = platformConfig,
                                        onOpenCommandCenter = { showSecretPinGate = true },
                                    )
                                }
                                AnimatedVisibility(visible = lifecycleGate == AppLifecycleGateState.OUTDATED_WARNING) {
                                    OutdatedVersionWarningBanner(
                                        platformConfig = platformConfig,
                                        onOpenUpdateUrl = { url -> openSafeHttpsUrl(context, url) },
                                    )
                                }
                                AnimatedVisibility(
                                    visible = platformConfig.bannerText.isNotBlank() || platformConfig.maintenanceMode || isUserSuspended
                                ) {
                                    GlobalPlatformBanner(
                                        platformConfig = platformConfig,
                                        isUserSuspended = isUserSuspended,
                                    )
                                }
                                when (currentTab) {
                                    ElziTab.CHATS -> ChatsListPane(
                                        chatsState = chatsState,
                                        currentUserId = currentUserId,
                                        selectedChatId = selectedChatId,
                                        searchQuery = searchQuery,
                                        starredCount = starredMessages.size,
                                        stealthMode = stealthMode,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onSelectChat = { viewModel.selectChat(it) },
                                        onNewChatClick = { showNewChatSheet = true },
                                        onOpenStarred = { showStarredDialog = true },
                                        onBroadcastMessage = viewModel::broadcastTextMessage,
                                        onTogglePin = viewModel::togglePinChat,
                                        onToggleMute = viewModel::toggleMuteChat,
                                        globalSearchResults = globalSearchResults,
                                        isSearchingGlobal = isSearchingGlobal,
                                        onJumpToMessage = { chatId, msgId -> viewModel.jumpToChatMessage(chatId, msgId) },
                                        onOpenJoinGroup = { showJoinGroupSheet = true },
                                    )

                                    ElziTab.UPDATES -> UpdatesScreen(
                                        statusesState = statusesState,
                                        ownProfile = ownProfile,
                                        currentUserId = currentUserId,
                                        isUploading = isSendingMedia,
                                        knownProfiles = (directoryState as? UiState.Success)?.data.orEmpty() + matchedContactsOnElzi.map { it.profile },
                                        allowVideoStories = platformConfig.allowVideoStories || viewModel.isManisoftAdmin,
                                        maxVideoStorySeconds = platformConfig.effectiveMaxVideoStorySeconds,
                                        onPostTextStatus = viewModel::postTextStatus,
                                        onPostImageStatus = viewModel::postImageStatus,
                                        onInspectVideo = viewModel::inspectVideoForStory,
                                        onPostVideoStatus = viewModel::postVideoStatus,
                                        onResolveStatusVideoFile = viewModel::resolveStatusVideoFile,
                                        onMarkStatusViewed = viewModel::markStatusViewed,
                                        onToggleStatusReaction = viewModel::toggleStatusReaction,
                                        onReplyToStatus = viewModel::replyToStatus,
                                        onDeleteStatus = viewModel::deleteStatus,
                                        channelsState = channelsState,
                                        isOwnerAdmin = viewModel.isManisoftAdmin,
                                        allowChannels = platformConfig.allowChannels || viewModel.isManisoftAdmin,
                                        onOpenChannel = { ch -> viewModel.openChannel(ch.id) },
                                        onToggleFollowChannel = viewModel::toggleFollowChannel,
                                        onCreateChannel = viewModel::createChannel,
                                    )

                                    ElziTab.CALLS -> CallsScreen(
                                        callsState = callsState,
                                        directoryState = directoryState,
                                        currentUserId = currentUserId,
                                        onStartCall = viewModel::startCall,
                                        myCallInvites = myCallInvites,
                                        allowCallLinks = (platformConfig.allowCalls && platformConfig.allowCallLinks) || viewModel.isManisoftAdmin,
                                        allowVideoCalls = platformConfig.allowVideoCalls || viewModel.isManisoftAdmin,
                                        onCreateCallInvite = viewModel::createCallInvite,
                                        onLookupCallInvite = viewModel::lookupCallInvite,
                                        onJoinCallByInvite = viewModel::joinCallByInvite,
                                        onRevokeCallInvite = { inv -> viewModel.revokeCallInvite(inv, isAdminAction = false) },
                                        onShowMessage = viewModel::showBanner,
                                    )

                                    ElziTab.SETTINGS -> Unit
                                }
                            }

                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            val openChat = activeChatItem
                            if (openChat != null) {
                                RenderChatRoom(openChat = openChat, showBack = false, modifier = Modifier.weight(1f))
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                            modifier = Modifier.size(56.dp),
                                        )
                                        Spacer(Modifier.height(14.dp))
                                        Text(
                                            text = "Elzi",
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Select a chat to start messaging",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val openChat = activeChatItem
                if (openChat != null) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    ) { innerPadding ->
                        RenderChatRoom(
                            openChat = openChat,
                            showBack = true,
                            modifier = Modifier.padding(innerPadding),
                        )
                    }
                } else {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ) {
                                    NavigationBarItem(
                                        selected = currentTab == ElziTab.CHATS,
                                        onClick = { currentTab = ElziTab.CHATS },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (unreadChatsCount > 0) {
                                                        Badge(modifier = Modifier.testTag("nav_chats_unread_badge")) {
                                                            Text(if (unreadChatsCount > 99) "99+" else unreadChatsCount.toString())
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    if (currentTab == ElziTab.CHATS) Icons.Filled.Chat else Icons.Outlined.Chat,
                                                    contentDescription = stringResource(R.string.nav_chats)
                                                )
                                            }
                                        },
                                        label = { Text(stringResource(R.string.nav_chats)) },
                                        modifier = Modifier.testTag("nav_chats"),
                                    )
                                    NavigationBarItem(
                                        selected = currentTab == ElziTab.UPDATES,
                                        onClick = { currentTab = ElziTab.UPDATES },
                                        icon = {
                                            Icon(
                                                if (currentTab == ElziTab.UPDATES) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge,
                                                contentDescription = stringResource(R.string.nav_updates)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_updates)) },
                                        modifier = Modifier.testTag("nav_updates"),
                                    )
                                    NavigationBarItem(
                                        selected = currentTab == ElziTab.CALLS,
                                        onClick = { currentTab = ElziTab.CALLS },
                                        icon = {
                                            Icon(
                                                if (currentTab == ElziTab.CALLS) Icons.Filled.Call else Icons.Outlined.Call,
                                                contentDescription = stringResource(R.string.nav_calls)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_calls)) },
                                        modifier = Modifier.testTag("nav_calls"),
                                    )
                                    NavigationBarItem(
                                        selected = currentTab == ElziTab.SETTINGS,
                                        onClick = { currentTab = ElziTab.SETTINGS },
                                        icon = {
                                            Icon(
                                                if (currentTab == ElziTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                                contentDescription = stringResource(R.string.nav_settings)
                                            )
                                        },
                                        label = { Text(stringResource(R.string.nav_settings)) },
                                        modifier = Modifier.testTag("nav_settings"),
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            AnimatedVisibility(visible = !isOnline || queuedOutboxCount > 0) {
                                OfflineStatusBanner(queuedOutboxCount = queuedOutboxCount)
                            }
                            AnimatedVisibility(visible = showOwnerOverrideBanner) {
                                OwnerLifecycleOverrideBanner(
                                    platformConfig = platformConfig,
                                    onOpenCommandCenter = { showSecretPinGate = true },
                                )
                            }
                            AnimatedVisibility(visible = lifecycleGate == AppLifecycleGateState.OUTDATED_WARNING) {
                                OutdatedVersionWarningBanner(
                                    platformConfig = platformConfig,
                                    onOpenUpdateUrl = { url -> openSafeHttpsUrl(context, url) },
                                )
                            }
                            AnimatedVisibility(
                                visible = platformConfig.bannerText.isNotBlank() || platformConfig.maintenanceMode || isUserSuspended
                            ) {
                                GlobalPlatformBanner(
                                    platformConfig = platformConfig,
                                    isUserSuspended = isUserSuspended,
                                )
                            }
                            when (currentTab) {
                                ElziTab.CHATS -> ChatsListPane(
                                    chatsState = chatsState,
                                    currentUserId = currentUserId,
                                    selectedChatId = selectedChatId,
                                    searchQuery = searchQuery,
                                    starredCount = starredMessages.size,
                                    stealthMode = stealthMode,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onSelectChat = { viewModel.selectChat(it) },
                                    onNewChatClick = { showNewChatSheet = true },
                                    onOpenStarred = { showStarredDialog = true },
                                    onBroadcastMessage = viewModel::broadcastTextMessage,
                                    onTogglePin = viewModel::togglePinChat,
                                    onToggleMute = viewModel::toggleMuteChat,
                                    globalSearchResults = globalSearchResults,
                                    isSearchingGlobal = isSearchingGlobal,
                                    onJumpToMessage = { chatId, msgId -> viewModel.jumpToChatMessage(chatId, msgId) },
                                    onOpenJoinGroup = { showJoinGroupSheet = true },
                                )

                                ElziTab.UPDATES -> UpdatesScreen(
                                    statusesState = statusesState,
                                    ownProfile = ownProfile,
                                    currentUserId = currentUserId,
                                    isUploading = isSendingMedia,
                                    knownProfiles = (directoryState as? UiState.Success)?.data.orEmpty() + matchedContactsOnElzi.map { it.profile },
                                    allowVideoStories = platformConfig.allowVideoStories || viewModel.isManisoftAdmin,
                                    maxVideoStorySeconds = platformConfig.effectiveMaxVideoStorySeconds,
                                    onPostTextStatus = viewModel::postTextStatus,
                                    onPostImageStatus = viewModel::postImageStatus,
                                    onInspectVideo = viewModel::inspectVideoForStory,
                                    onPostVideoStatus = viewModel::postVideoStatus,
                                    onResolveStatusVideoFile = viewModel::resolveStatusVideoFile,
                                    onMarkStatusViewed = viewModel::markStatusViewed,
                                    onToggleStatusReaction = viewModel::toggleStatusReaction,
                                    onReplyToStatus = viewModel::replyToStatus,
                                    onDeleteStatus = viewModel::deleteStatus,
                                    channelsState = channelsState,
                                    isOwnerAdmin = viewModel.isManisoftAdmin,
                                    allowChannels = platformConfig.allowChannels || viewModel.isManisoftAdmin,
                                    onOpenChannel = { ch -> viewModel.openChannel(ch.id) },
                                    onToggleFollowChannel = viewModel::toggleFollowChannel,
                                    onCreateChannel = viewModel::createChannel,
                                )

                                ElziTab.CALLS -> CallsScreen(
                                    callsState = callsState,
                                    directoryState = directoryState,
                                    currentUserId = currentUserId,
                                    onStartCall = viewModel::startCall,
                                    myCallInvites = myCallInvites,
                                    allowCallLinks = (platformConfig.allowCalls && platformConfig.allowCallLinks) || viewModel.isManisoftAdmin,
                                    allowVideoCalls = platformConfig.allowVideoCalls || viewModel.isManisoftAdmin,
                                    onCreateCallInvite = viewModel::createCallInvite,
                                    onLookupCallInvite = viewModel::lookupCallInvite,
                                    onJoinCallByInvite = viewModel::joinCallByInvite,
                                    onRevokeCallInvite = { inv -> viewModel.revokeCallInvite(inv, isAdminAction = false) },
                                    onShowMessage = viewModel::showBanner,
                                )

                                ElziTab.SETTINGS -> SettingsScreen(
                                    ownProfile = ownProfile,
                                    userAccount = userAccount,
                                    starredCount = starredMessages.size,
                                    onOpenStarred = { showStarredDialog = true },
                                    onInviteFriends = {
                                        shareElziInvite(
                                            context = context,
                                            handle = ownProfile?.handle,
                                            downloadUrl = platformConfig.safeHttpsUpdateUrl,
                                        )
                                    },
                                    onSaveProfile = viewModel::updateProfile,
                                    onSavePhoneAndPrivacy = { phone, isPrivate ->
                                        viewModel.savePhoneAndPrivacy(phone, isPrivate)
                                    },
                                    onUpdateAccountSettings = viewModel::updateAccountSettings,
                                    onGhostPresenceChanged = viewModel::syncGhostPresence,
                                    onSendTestNotification = viewModel::sendTestNotification,
                                    knownProfiles = ((directoryState as? UiState.Success)?.data.orEmpty() +
                                        matchedContactsOnElzi.map { it.profile }).distinctBy { it.userId },
                                    enforceAntiSpamShieldGlobal = platformConfig.enforceAntiSpamShield,
                                    onUnblockUser = viewModel::toggleBlockUser,
                                    onToggleSilenceUnknownCallers = viewModel::setSilenceUnknownCallers,
                                    onSignOutClick = { onSignOut { viewModel.markOfflineBeforeSignOut() } },
                                )
                            }
                        }
                    }
                }
            }

            // Top floating overlays: Minimized Call Bar + Cross-Chat Global Voice Note Mini-Player
            val minimizedCall = activeCallSession
            val activeVoice = activeVoicePlayback
            val showVoiceMiniPlayer = activeVoice != null &&
                (selectedChatId == null || selectedChatId != activeVoice.chatId)
            if ((minimizedCall != null && callLiveState.isMinimized) || showVoiceMiniPlayer) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding(),
                ) {
                    if (minimizedCall != null && callLiveState.isMinimized) {
                        MinimizedCallFloatingBar(
                            call = minimizedCall,
                            currentUserId = currentUserId,
                            callLiveState = callLiveState,
                            onExpand = { viewModel.setCallMinimized(false) },
                            onToggleMute = viewModel::toggleCallMute,
                            onEnd = { durationSec, wasConnected ->
                                viewModel.endCall(minimizedCall.id, durationSec, wasConnected)
                            },
                        )
                    }
                    if (showVoiceMiniPlayer && activeVoice != null) {
                        GlobalVoiceMiniPlayerBar(
                            meta = activeVoice,
                            isPaused = isVoicePlaybackPaused,
                            progress = voicePlaybackProgress,
                            positionSec = voicePlaybackPositionSec,
                            durationSec = voicePlaybackDurationSec,
                            playbackSpeed = voicePlaybackSpeed,
                            onTogglePauseResume = viewModel::togglePauseResumeVoicePlayback,
                            onCycleSpeed = viewModel::cycleVoicePlaybackSpeed,
                            onSeek = viewModel::seekVoicePlayback,
                            onJumpToChat = {
                                if (activeVoice.chatId.isNotBlank()) {
                                    currentTab = ElziTab.CHATS
                                    viewModel.jumpToChatMessage(activeVoice.chatId, activeVoice.messageId)
                                }
                            },
                            onClose = viewModel::stopVoicePlayback,
                        )
                    }
                }
            }
        }
        }
    }

    // Post-signup popup prompting the user to add their phone number & choose Public (default) vs Private
    val showFirstTimePrivacyModal = userAccount != null &&
        ownProfile != null &&
        !userAccount!!.privacyPromptDone &&
        !dismissedOnboardingLocally &&
        lifecycleGate != AppLifecycleGateState.KILL_SWITCHED &&
        lifecycleGate != AppLifecycleGateState.VERSION_BLOCKED
    if (showFirstTimePrivacyModal) {
        PhoneAndPrivacyOnboardingDialog(
            initialPhone = userAccount?.phoneNumber.orEmpty(),
            initialIsPrivate = !(ownProfile?.discoverable ?: true),
            isFirstTimeOnboarding = true,
            onSave = { phone, isPrivate ->
                dismissedOnboardingLocally = true
                viewModel.savePhoneAndPrivacy(phone, isPrivate)
            },
            onKeepPublicDefault = {
                dismissedOnboardingLocally = true
                viewModel.completePrivacyOnboardingDefault(isPrivateAccount = false)
            },
            onDismiss = {
                dismissedOnboardingLocally = true
                viewModel.completePrivacyOnboardingDefault(isPrivateAccount = false)
            },
        )
    }

    if (showNewChatSheet) {
        NewChatAndGroupSheet(
            directoryState = directoryState,
            currentUserId = currentUserId,
            matchedContactsOnElzi = matchedContactsOnElzi,
            contactsToInvite = contactsToInvite,
            isSyncingContacts = isSyncingContacts,
            hasSyncedContacts = hasSyncedContacts,
            allowContactDiscovery = platformConfig.allowContactDiscovery || viewModel.isManisoftAdmin,
            senderHandle = ownProfile?.handle,
            officialDownloadUrl = platformConfig.safeHttpsUpdateUrl,
            onSyncContacts = { viewModel.syncDeviceContacts(context) },
            onStartDirectChat = { peer ->
                viewModel.openDirectChat(peer)
                currentTab = ElziTab.CHATS
            },
            onCreateGroup = { name, color, members ->
                viewModel.createGroupChat(name, color, members)
                currentTab = ElziTab.CHATS
            },
            onInviteFriends = {
                shareElziInvite(
                    context = context,
                    handle = ownProfile?.handle,
                    downloadUrl = platformConfig.safeHttpsUpdateUrl,
                )
            },
            onInviteContactWithApp = { contact ->
                shareElziInvite(
                    context = context,
                    handle = ownProfile?.handle,
                    downloadUrl = platformConfig.safeHttpsUpdateUrl,
                    contactName = contact.name,
                )
            },
            onInviteContactSms = { contact ->
                com.example.data.PhoneContactsManager.openSmsInvite(
                    context = context,
                    phoneNumber = contact.normalizedNumber,
                    contactName = contact.name,
                    senderHandle = ownProfile?.handle,
                    downloadUrl = platformConfig.safeHttpsUpdateUrl,
                )
            },
            onDismiss = { showNewChatSheet = false },
        )
    }

    if (showJoinGroupSheet) {
        val existingGroupIds = remember(allChatsList) {
            allChatsList.filter { it.isGroup }.map { it.thread.id }.toSet()
        }
        JoinGroupByInviteSheet(
            allowGroupInvites = platformConfig.allowGroupInvites || viewModel.isManisoftAdmin,
            existingGroupChatIds = existingGroupIds,
            onLookupInvite = viewModel::lookupGroupInvite,
            onJoinGroup = { invite, onRes ->
                viewModel.joinGroupByInvite(invite) { res ->
                    if (res.isSuccess) {
                        currentTab = ElziTab.CHATS
                    }
                    onRes(res)
                }
            },
            onOpenExistingGroup = { chatId ->
                currentTab = ElziTab.CHATS
                viewModel.selectChat(chatId)
            },
            onDismiss = { showJoinGroupSheet = false },
        )
    }

    if (showStarredDialog) {
        StarredMessagesDialog(
            starredMessages = starredMessages,
            onOpenChat = { chatId ->
                viewModel.selectChat(chatId)
                currentTab = ElziTab.CHATS
            },
            onUnstar = viewModel::unstarMessage,
            onDismiss = { showStarredDialog = false },
        )
    }

    if (showSecretPinGate) {
        val rawPin = userAccount?.secretPin.orEmpty()
        SecretPinGateDialog(
            expectedPin = if (rawPin.isBlank() || rawPin == "2025") DEFAULT_SECRET_PIN else rawPin,
            onUnlocked = {
                showSecretPinGate = false
                showSecretPanel = true
            },
            onDismiss = { showSecretPinGate = false },
        )
    }

    if (showSecretPanel) {
        val activeStatusesList = (statusesState as? UiState.Success)?.data.orEmpty()
        ManisoftSecretPanelDialog(
            isOwnerAdmin = viewModel.isManisoftAdmin,
            currentUserId = currentUserId,
            userAccount = userAccount,
            keyFingerprint = identityKeys.fingerprint,
            vaultStats = vaultStats,
            allUsers = adminUsers,
            adminGroups = adminGroups,
            adminGroupInvites = adminGroupInvites,
            adminChannels = adminChannels,
            adminCalls = adminAllCalls,
            adminCallInvites = adminCallInvites,
            userReports = userReports,
            activeStatuses = activeStatusesList,
            rawCipherRecords = rawCipherRecords,
            platformConfig = platformConfig,
            auditLogs = adminAuditLogs,
            onDeleteUser = viewModel::adminDeleteUser,
            onToggleUserVisibility = viewModel::adminToggleUserVisibility,
            onToggleUserSuspension = viewModel::adminToggleUserSuspension,
            onUnfreezeAllUsers = viewModel::adminUnfreezeAllUsers,
            onToggleGroupLock = { group, _ -> viewModel.adminToggleGroupLock(group) },
            onSetGroupSlowMode = viewModel::adminSetGroupSlowMode,
            onRemoveGroupMember = viewModel::adminRemoveGroupMember,
            onRevokeGroupInvite = viewModel::adminRevokeGroupInvite,
            onDissolveGroup = viewModel::adminDissolveGroup,
            onCreateOfficialChannel = { showCreateOfficialChannelSheet = true },
            onOpenChannelFeed = { ch ->
                showSecretPanel = false
                viewModel.openChannel(ch.id)
            },
            onToggleChannelVerified = viewModel::adminToggleChannelVerified,
            onToggleChannelSuspended = viewModel::adminToggleChannelSuspended,
            onDeleteChannel = viewModel::deleteChannel,
            onForceEndCall = viewModel::adminForceEndCall,
            onForceEndAllLiveCalls = viewModel::adminForceEndAllLiveCalls,
            onRevokeCallInvite = { inv -> viewModel.revokeCallInvite(inv, isAdminAction = true) },
            onSendOfficialMessage = viewModel::adminSendOfficialMessage,
            onBroadcastOfficialMessage = viewModel::adminBroadcastOfficialMessage,
            onPostOfficialStatus = viewModel::adminPostOfficialStatus,
            onDeleteStatus = viewModel::adminDeleteStatus,
            onUpdateReportStatus = viewModel::adminUpdateReportStatus,
            onDeleteReport = viewModel::adminDeleteReport,
            onUpdatePlatformConfig = viewModel::adminUpdatePlatformConfig,
            onDeleteAuditLog = viewModel::adminDeleteAuditLog,
            onSaveSecretSettings = viewModel::updateSecretPanelSettings,
            onDismiss = { showSecretPanel = false },
        )
    }

    if (showCreateOfficialChannelSheet) {
        CreateChannelSheet(
            isOwnerAdmin = viewModel.isManisoftAdmin,
            defaultOfficial = true,
            onCreate = { name, handle, description, category, accentColor, asOfficial ->
                viewModel.createChannel(name, handle, description, category, accentColor, asOfficial)
                showCreateOfficialChannelSheet = false
            },
            onDismiss = { showCreateOfficialChannelSheet = false },
        )
    }

    val openChannel = remember(activeChannelId, adminChannels, channelsState) {
        val targetId = activeChannelId ?: return@remember null
        adminChannels.firstOrNull { it.id == targetId }
            ?: (channelsState as? UiState.Success)?.data?.firstOrNull { it.id == targetId }
    }
    if (openChannel != null) {
        ChannelFeedOverlayDialog(
            channel = openChannel,
            postsState = activeChannelPostsState,
            currentUserId = currentUserId,
            isOwnerAdmin = viewModel.isManisoftAdmin,
            isPublishing = isPublishingChannelPost,
            allowChannels = platformConfig.allowChannels || viewModel.isManisoftAdmin,
            onToggleFollow = { viewModel.toggleFollowChannel(openChannel) },
            onPublishPost = { text, uri -> viewModel.publishChannelPost(openChannel, text, uri) },
            onToggleReaction = { post, emoji -> viewModel.toggleChannelPostReaction(openChannel.id, post, emoji) },
            onMarkPostViewed = { post -> viewModel.markChannelPostViewed(openChannel.id, post) },
            onPinPost = { post -> viewModel.pinChannelPost(openChannel, post) },
            onDeletePost = { post -> viewModel.deleteChannelPost(openChannel, post) },
            onDeleteChannel = { viewModel.deleteChannel(openChannel) },
            onDismiss = { viewModel.openChannel(null) },
        )
    }

    val callSession = activeCallSession
    if (callSession != null && !callLiveState.isMinimized) {
        ActiveCallOverlay(
            call = callSession,
            currentUserId = currentUserId,
            callLiveState = callLiveState,
            localAudioLevel = localCallAudioLevel,
            remoteAudioLevel = remoteCallAudioLevel,
            micHardwareActive = callMicHardwareActive,
            remoteVideoBitmap = remoteCallVideoBitmap,
            dataSaverEnabled = userAccount?.dataSaverEnabled ?: false,
            onAccept = { viewModel.acceptCall(callSession.id) },
            onDecline = { viewModel.declineCall(callSession.id) },
            onEnd = { durationSec, wasConnected ->
                viewModel.endCall(callSession.id, durationSec, wasConnected)
            },
            onToggleMute = viewModel::toggleCallMute,
            onToggleSpeaker = viewModel::toggleCallSpeaker,
            onToggleCamera = viewModel::toggleCallCamera,
            onFlipCamera = viewModel::flipCallCamera,
            onUpgradeToVideo = viewModel::upgradeActiveCallToVideo,
            onMinimize = { viewModel.setCallMinimized(true) },
            onSendReaction = viewModel::sendCallReaction,
            onMicPermissionGranted = viewModel::onCallMicPermissionGranted,
            onLocalVideoFrameCaptured = viewModel::onLocalVideoFrameCaptured,
        )
    }
}
