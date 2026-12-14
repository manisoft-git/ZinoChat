package com.example.ui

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
import com.example.auth.signOutFromElzino
import com.example.crypto.ElzinoCryptoManager
import com.example.data.ChatListItem
import com.example.data.ElzinoRepository
import com.example.data.ElzinoSocialRepository
import com.example.data.MediaProcessor
import com.example.data.NetworkMonitor
import com.example.data.UiState
import com.example.data.VoiceNoteManager
import com.example.viewmodel.ElzinoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class ElzinoTab { CHATS, UPDATES, CALLS, SETTINGS }

@Composable
fun ElzinoRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        // Key both composition and ViewModel by uid so switching accounts disposes old listeners cleanly
        key(uid) {
            AuthenticatedElzinoShell(currentUserId = uid)
        }
    }
}

@Composable
private fun AuthenticatedElzinoShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ElzinoViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ElzinoViewModel(
                    repository = ElzinoRepository(db),
                    socialRepository = ElzinoSocialRepository(db),
                    cryptoManager = ElzinoCryptoManager(app),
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
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(ElzinoTab.CHATS) }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var showStarredDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val performSignOut: () -> Unit = {
        signOutFromElzino(
            credentialManager = credentialManager,
            scope = scope,
            beforeSignOut = { viewModel.markOfflineBeforeSignOut() },
        )
    }

    val allChatsList = (chatsState as? UiState.Success)?.data.orEmpty()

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
            showBackButton = showBack,
            safetyNumberGroups = viewModel.getSafetyNumber(openChat),
            onBack = { viewModel.selectChat(null) },
            onSendText = { text, reply -> viewModel.sendTextMessage(openChat, text, reply) },
            onSendPhotoUri = { uri, caption, reply -> viewModel.sendPhotoFromUri(openChat, uri, caption, reply) },
            onSendCameraBitmap = { bmp, caption, reply -> viewModel.sendPhotoFromBitmap(openChat, bmp, caption, reply) },
            onSendDocumentUri = { uri, reply -> viewModel.sendDocumentFromUri(openChat, uri, reply) },
            onSaveDecryptedFile = viewModel::saveDecryptedFile,
            onStartVoiceRecording = viewModel::startVoiceRecording,
            onCancelVoiceRecording = viewModel::cancelVoiceRecording,
            onStopAndSendVoiceNote = { reply -> viewModel.stopAndSendVoiceNote(openChat, reply) },
            onToggleVoicePlayback = viewModel::toggleVoiceNotePlayback,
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isExpanded = maxWidth >= 760.dp

        if (isExpanded) {
            // Adaptive Expanded Layout: NavigationRail + Canonical List-Detail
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
                            selected = currentTab == ElzinoTab.CHATS,
                            onClick = { currentTab = ElzinoTab.CHATS },
                            icon = {
                                Icon(
                                    if (currentTab == ElzinoTab.CHATS) Icons.Filled.Chat else Icons.Outlined.Chat,
                                    contentDescription = stringResource(R.string.nav_chats)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_chats)) },
                            modifier = Modifier.testTag("nav_chats"),
                        )
                        NavigationRailItem(
                            selected = currentTab == ElzinoTab.UPDATES,
                            onClick = { currentTab = ElzinoTab.UPDATES },
                            icon = {
                                Icon(
                                    if (currentTab == ElzinoTab.UPDATES) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge,
                                    contentDescription = stringResource(R.string.nav_updates)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_updates)) },
                            modifier = Modifier.testTag("nav_updates"),
                        )
                        NavigationRailItem(
                            selected = currentTab == ElzinoTab.CALLS,
                            onClick = { currentTab = ElzinoTab.CALLS },
                            icon = {
                                Icon(
                                    if (currentTab == ElzinoTab.CALLS) Icons.Filled.Call else Icons.Outlined.Call,
                                    contentDescription = stringResource(R.string.nav_calls)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_calls)) },
                            modifier = Modifier.testTag("nav_calls"),
                        )
                        NavigationRailItem(
                            selected = currentTab == ElzinoTab.SETTINGS,
                            onClick = { currentTab = ElzinoTab.SETTINGS },
                            icon = {
                                Icon(
                                    if (currentTab == ElzinoTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.nav_settings)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            modifier = Modifier.testTag("nav_settings"),
                        )
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (currentTab == ElzinoTab.SETTINGS) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .statusBarsPadding()
                        ) {
                            AnimatedVisibility(visible = !isOnline) { OfflineStatusBanner() }
                            SettingsScreen(
                                ownProfile = ownProfile,
                                userAccount = userAccount,
                                keyFingerprint = viewModel.identityKeys.fingerprint,
                                starredCount = starredMessages.size,
                                onOpenStarred = { showStarredDialog = true },
                                onSaveProfile = viewModel::updateProfile,
                                onUpdateAccountSettings = viewModel::updateAccountSettings,
                                onSignOutClick = performSignOut,
                            )
                        }
                    } else {
                        // Left Pane
                        Column(
                            modifier = Modifier
                                .width(350.dp)
                                .fillMaxHeight()
                                .statusBarsPadding()
                        ) {
                            AnimatedVisibility(visible = !isOnline) { OfflineStatusBanner() }
                            when (currentTab) {
                                ElzinoTab.CHATS -> ChatsListPane(
                                    chatsState = chatsState,
                                    selectedChatId = selectedChatId,
                                    searchQuery = searchQuery,
                                    starredCount = starredMessages.size,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onSelectChat = { viewModel.selectChat(it) },
                                    onNewChatClick = { showNewChatSheet = true },
                                    onOpenStarred = { showStarredDialog = true },
                                    onTogglePin = viewModel::togglePinChat,
                                    onToggleMute = viewModel::toggleMuteChat,
                                )

                                ElzinoTab.UPDATES -> UpdatesScreen(
                                    statusesState = statusesState,
                                    ownProfile = ownProfile,
                                    currentUserId = currentUserId,
                                    isUploading = isSendingMedia,
                                    onPostTextStatus = viewModel::postTextStatus,
                                    onPostImageStatus = viewModel::postImageStatus,
                                    onMarkStatusViewed = viewModel::markStatusViewed,
                                    onDeleteStatus = viewModel::deleteStatus,
                                )

                                ElzinoTab.CALLS -> CallsScreen(
                                    callsState = callsState,
                                    directoryState = directoryState,
                                    currentUserId = currentUserId,
                                    onStartCall = viewModel::startCall,
                                )

                                ElzinoTab.SETTINGS -> Unit
                            }
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Right Detail Pane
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
                                        text = "Elzino Encrypted Messenger",
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Select a chat, group, status, or call • Powered by Mani\$oft",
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
            // Compact Handheld Layout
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
                                    selected = currentTab == ElzinoTab.CHATS,
                                    onClick = { currentTab = ElzinoTab.CHATS },
                                    icon = {
                                        Icon(
                                            if (currentTab == ElzinoTab.CHATS) Icons.Filled.Chat else Icons.Outlined.Chat,
                                            contentDescription = stringResource(R.string.nav_chats)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_chats)) },
                                    modifier = Modifier.testTag("nav_chats"),
                                )
                                NavigationBarItem(
                                    selected = currentTab == ElzinoTab.UPDATES,
                                    onClick = { currentTab = ElzinoTab.UPDATES },
                                    icon = {
                                        Icon(
                                            if (currentTab == ElzinoTab.UPDATES) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge,
                                            contentDescription = stringResource(R.string.nav_updates)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_updates)) },
                                    modifier = Modifier.testTag("nav_updates"),
                                )
                                NavigationBarItem(
                                    selected = currentTab == ElzinoTab.CALLS,
                                    onClick = { currentTab = ElzinoTab.CALLS },
                                    icon = {
                                        Icon(
                                            if (currentTab == ElzinoTab.CALLS) Icons.Filled.Call else Icons.Outlined.Call,
                                            contentDescription = stringResource(R.string.nav_calls)
                                        )
                                    },
                                    label = { Text(stringResource(R.string.nav_calls)) },
                                    modifier = Modifier.testTag("nav_calls"),
                                )
                                NavigationBarItem(
                                    selected = currentTab == ElzinoTab.SETTINGS,
                                    onClick = { currentTab = ElzinoTab.SETTINGS },
                                    icon = {
                                        Icon(
                                            if (currentTab == ElzinoTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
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
                            ElzinoTab.CHATS -> ChatsListPane(
                                chatsState = chatsState,
                                selectedChatId = selectedChatId,
                                searchQuery = searchQuery,
                                starredCount = starredMessages.size,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectChat = { viewModel.selectChat(it) },
                                onNewChatClick = { showNewChatSheet = true },
                                onOpenStarred = { showStarredDialog = true },
                                onTogglePin = viewModel::togglePinChat,
                                onToggleMute = viewModel::toggleMuteChat,
                            )

                            ElzinoTab.UPDATES -> UpdatesScreen(
                                statusesState = statusesState,
                                ownProfile = ownProfile,
                                currentUserId = currentUserId,
                                isUploading = isSendingMedia,
                                onPostTextStatus = viewModel::postTextStatus,
                                onPostImageStatus = viewModel::postImageStatus,
                                onMarkStatusViewed = viewModel::markStatusViewed,
                                onDeleteStatus = viewModel::deleteStatus,
                            )

                            ElzinoTab.CALLS -> CallsScreen(
                                callsState = callsState,
                                directoryState = directoryState,
                                currentUserId = currentUserId,
                                onStartCall = viewModel::startCall,
                            )

                            ElzinoTab.SETTINGS -> SettingsScreen(
                                ownProfile = ownProfile,
                                userAccount = userAccount,
                                keyFingerprint = viewModel.identityKeys.fingerprint,
                                starredCount = starredMessages.size,
                                onOpenStarred = { showStarredDialog = true },
                                onSaveProfile = viewModel::updateProfile,
                                onUpdateAccountSettings = viewModel::updateAccountSettings,
                                onSignOutClick = performSignOut,
                            )
                        }
                    }
                }
            }
        }
    }

    // New Direct Chat or E2EE Group Modal Sheet
    if (showNewChatSheet) {
        NewChatAndGroupSheet(
            directoryState = directoryState,
            currentUserId = currentUserId,
            onStartDirectChat = { peer ->
                viewModel.openDirectChat(peer)
                currentTab = ElzinoTab.CHATS
            },
            onCreateGroup = { name, color, members ->
                viewModel.createGroupChat(name, color, members)
                currentTab = ElzinoTab.CHATS
            },
            onDismiss = { showNewChatSheet = false },
        )
    }

    // Starred Messages Dialog
    if (showStarredDialog) {
        StarredMessagesDialog(
            starredMessages = starredMessages,
            onOpenChat = { chatId ->
                viewModel.selectChat(chatId)
                currentTab = ElzinoTab.CHATS
            },
            onUnstar = viewModel::unstarMessage,
            onDismiss = { showStarredDialog = false },
        )
    }

    // Real-Time Active Voice/Video Call Overlay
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
