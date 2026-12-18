package com.example.ui

import android.content.Context
import android.content.Intent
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutFromElzi
import com.example.crypto.ElziCryptoManager
import com.example.data.ChatListItem
import com.example.data.DEFAULT_SECRET_PIN
import com.example.data.ElziRepository
import com.example.data.MediaProcessor
import com.example.data.NetworkMonitor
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

fun shareElziInvite(context: Context, handle: String?) {
    val handleLine = if (!handle.isNullOrBlank()) "\nFind me on Elzi as @$handle" else ""
    val text = "Hey! Join me on Elzi — a cute, fast, private pink messenger from Mani\$oft!$handleLine"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Join me on Elzi")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Invite friends to Elzi"))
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
                    networkMonitor = NetworkMonitor(app),
                    currentUserId = currentUserId,
                )
            }
        }
    )

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val activeCallSession by viewModel.activeCallSession.collectAsStateWithLifecycle()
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
    val isSendingMedia by viewModel.isSendingMedia.collectAsStateWithLifecycle()
    val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val recordingSeconds by viewModel.recordingSeconds.collectAsStateWithLifecycle()
    val playingVoiceMessageId by viewModel.playingVoiceMessageId.collectAsStateWithLifecycle()
    val voicePlaybackSpeed by viewModel.voicePlaybackSpeed.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val identityKeys by viewModel.identityKeys.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(ElziTab.CHATS) }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var showStarredDialog by remember { mutableStateOf(false) }
    var showSecretPinGate by remember { mutableStateOf(false) }
    var showSecretPanel by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val allChatsList = (chatsState as? UiState.Success)?.data.orEmpty()
    val stealthMode = userAccount?.stealthMode ?: false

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
            onTypingChanged = { active -> viewModel.notifyTyping(openChat.thread.id, active) },
            onSetDisappearingTimer = { sec -> viewModel.setDisappearingTimer(openChat.thread.id, sec) },
            onTogglePin = { viewModel.togglePinChat(openChat) },
            onToggleMute = { viewModel.toggleMuteChat(openChat) },
            onStartVoiceCall = { viewModel.startCall(openChat.peerUid, openChat.title, "voice") },
            onStartVideoCall = { viewModel.startCall(openChat.peerUid, openChat.title, "video") },
            onMarkVisibleRead = { viewModel.markVisibleMessagesRead(openChat.thread.id, it) },
            onShowMessage = viewModel::showBanner,
            modifier = modifier,
        )
    }

    CompositionLocalProvider(LocalSecretPanelTrigger provides { showSecretPinGate = true }) {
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
                                    Icon(
                                        if (currentTab == ElziTab.CHATS) Icons.Filled.Chat else Icons.Outlined.Chat,
                                        contentDescription = stringResource(R.string.nav_chats)
                                    )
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
                                AnimatedVisibility(visible = !isOnline) { OfflineStatusBanner() }
                                SettingsScreen(
                                    ownProfile = ownProfile,
                                    userAccount = userAccount,
                                    starredCount = starredMessages.size,
                                    onOpenStarred = { showStarredDialog = true },
                                    onInviteFriends = { shareElziInvite(context, ownProfile?.handle) },
                                    onSaveProfile = viewModel::updateProfile,
                                    onUpdateAccountSettings = viewModel::updateAccountSettings,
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
                                AnimatedVisibility(visible = !isOnline) { OfflineStatusBanner() }
                                when (currentTab) {
                                    ElziTab.CHATS -> ChatsListPane(
                                        chatsState = chatsState,
                                        selectedChatId = selectedChatId,
                                        searchQuery = searchQuery,
                                        starredCount = starredMessages.size,
                                        stealthMode = stealthMode,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onSelectChat = { viewModel.selectChat(it) },
                                        onNewChatClick = { showNewChatSheet = true },
                                        onOpenStarred = { showStarredDialog = true },
                                        onTogglePin = viewModel::togglePinChat,
                                        onToggleMute = viewModel::toggleMuteChat,
                                    )

                                    ElziTab.UPDATES -> UpdatesScreen(
                                        statusesState = statusesState,
                                        ownProfile = ownProfile,
                                        currentUserId = currentUserId,
                                        isUploading = isSendingMedia,
                                        onPostTextStatus = viewModel::postTextStatus,
                                        onPostImageStatus = viewModel::postImageStatus,
                                        onMarkStatusViewed = viewModel::markStatusViewed,
                                        onDeleteStatus = viewModel::deleteStatus,
                                    )

                                    ElziTab.CALLS -> CallsScreen(
                                        callsState = callsState,
                                        directoryState = directoryState,
                                        currentUserId = currentUserId,
                                        onStartCall = viewModel::startCall,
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
                                            Icon(
                                                if (currentTab == ElziTab.CHATS) Icons.Filled.Chat else Icons.Outlined.Chat,
                                                contentDescription = stringResource(R.string.nav_chats)
                                            )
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
                            AnimatedVisibility(visible = !isOnline) {
                                OfflineStatusBanner()
                            }
                            when (currentTab) {
                                ElziTab.CHATS -> ChatsListPane(
                                    chatsState = chatsState,
                                    selectedChatId = selectedChatId,
                                    searchQuery = searchQuery,
                                    starredCount = starredMessages.size,
                                    stealthMode = stealthMode,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onSelectChat = { viewModel.selectChat(it) },
                                    onNewChatClick = { showNewChatSheet = true },
                                    onOpenStarred = { showStarredDialog = true },
                                    onTogglePin = viewModel::togglePinChat,
                                    onToggleMute = viewModel::toggleMuteChat,
                                )

                                ElziTab.UPDATES -> UpdatesScreen(
                                    statusesState = statusesState,
                                    ownProfile = ownProfile,
                                    currentUserId = currentUserId,
                                    isUploading = isSendingMedia,
                                    onPostTextStatus = viewModel::postTextStatus,
                                    onPostImageStatus = viewModel::postImageStatus,
                                    onMarkStatusViewed = viewModel::markStatusViewed,
                                    onDeleteStatus = viewModel::deleteStatus,
                                )

                                ElziTab.CALLS -> CallsScreen(
                                    callsState = callsState,
                                    directoryState = directoryState,
                                    currentUserId = currentUserId,
                                    onStartCall = viewModel::startCall,
                                )

                                ElziTab.SETTINGS -> SettingsScreen(
                                    ownProfile = ownProfile,
                                    userAccount = userAccount,
                                    starredCount = starredMessages.size,
                                    onOpenStarred = { showStarredDialog = true },
                                    onInviteFriends = { shareElziInvite(context, ownProfile?.handle) },
                                    onSaveProfile = viewModel::updateProfile,
                                    onUpdateAccountSettings = viewModel::updateAccountSettings,
                                    onSignOutClick = { onSignOut { viewModel.markOfflineBeforeSignOut() } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewChatSheet) {
        NewChatAndGroupSheet(
            directoryState = directoryState,
            currentUserId = currentUserId,
            onStartDirectChat = { peer ->
                viewModel.openDirectChat(peer)
                currentTab = ElziTab.CHATS
            },
            onCreateGroup = { name, color, members ->
                viewModel.createGroupChat(name, color, members)
                currentTab = ElziTab.CHATS
            },
            onInviteFriends = { shareElziInvite(context, ownProfile?.handle) },
            onDismiss = { showNewChatSheet = false },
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
        ManisoftSecretPanelDialog(
            userAccount = userAccount,
            keyFingerprint = identityKeys.fingerprint,
            vaultStats = vaultStats,
            rawCipherRecords = rawCipherRecords,
            onSaveSecretSettings = viewModel::updateSecretPanelSettings,
            onDismiss = { showSecretPanel = false },
        )
    }

    val callSession = activeCallSession
    if (callSession != null) {
        ActiveCallOverlay(
            call = callSession,
            currentUserId = currentUserId,
            onAccept = { viewModel.acceptCall(callSession.id) },
            onDecline = { viewModel.declineCall(callSession.id) },
            onEnd = { durationSec, wasConnected ->
                viewModel.endCall(callSession.id, durationSec, wasConnected)
            },
        )
    }
}
