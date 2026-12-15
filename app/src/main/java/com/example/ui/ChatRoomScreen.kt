package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatListItem
import com.example.data.DecryptedMessage
import com.example.data.ReplyContext
import com.example.data.UiState
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LocalElzinoColors

private val QuickReactions = listOf("❤️", "👍", "😂", "😮", "😢", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    chatItem: ChatListItem,
    allChats: List<ChatListItem>,
    messagesState: UiState<List<DecryptedMessage>>,
    currentUserId: String,
    isOnline: Boolean,
    isSendingMedia: Boolean,
    isRecordingVoice: Boolean,
    recordingSeconds: Int,
    playingVoiceMessageId: String?,
    showBackButton: Boolean,
    safetyNumberGroups: List<String>,
    onBack: () -> Unit,
    onSendText: (String, ReplyContext?) -> Unit,
    onSendPhotoUri: (Uri, String, ReplyContext?) -> Unit,
    onSendCameraBitmap: (Bitmap, String, ReplyContext?) -> Unit,
    onSendDocumentUri: (Uri, ReplyContext?) -> Unit,
    onSaveDecryptedFile: (Uri, ByteArray) -> Unit,
    onStartVoiceRecording: () -> Unit,
    onCancelVoiceRecording: () -> Unit,
    onStopAndSendVoiceNote: (ReplyContext?) -> Unit,
    onToggleVoicePlayback: (DecryptedMessage) -> Unit,
    onToggleReaction: (DecryptedMessage, String) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onForwardMessage: (ChatListItem, DecryptedMessage) -> Unit,
    onStarMessage: (DecryptedMessage) -> Unit,
    onRecallMessage: (String) -> Unit,
    onTypingChanged: (Boolean) -> Unit,
    onSetDisappearingTimer: (Long) -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onMarkVisibleRead: (List<DecryptedMessage>) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val elzinoColors = LocalElzinoColors.current
    val listState = rememberLazyListState()

    var messageDraft by remember(chatItem.thread.id) { mutableStateOf("") }
    var pendingPhotoUri by remember(chatItem.thread.id) { mutableStateOf<Uri?>(null) }
    var pendingCameraBitmap by remember(chatItem.thread.id) { mutableStateOf<Bitmap?>(null) }
    var replyTarget by remember(chatItem.thread.id) { mutableStateOf<ReplyContext?>(null) }
    var editingTarget by remember(chatItem.thread.id) { mutableStateOf<DecryptedMessage?>(null) }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showSafetySheet by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var lightboxMessage by remember { mutableStateOf<DecryptedMessage?>(null) }
    var actionTarget by remember { mutableStateOf<DecryptedMessage?>(null) }
    var forwardTarget by remember { mutableStateOf<DecryptedMessage?>(null) }
    var pendingExportFile by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCameraBitmap = null
            pendingPhotoUri = uri
        }
    }

    // Zero-permission system camera thumbnail capture
    val cameraSnapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            pendingPhotoUri = null
            pendingCameraBitmap = bitmap
        }
    }

    // Zero-permission SAF document picker
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onSendDocumentUri(uri, replyTarget)
            replyTarget = null
        }
    }

    // Zero-permission SAF document saver for decrypted files
    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fileToSave = pendingExportFile
        pendingExportFile = null
        if (uri != null && fileToSave != null) {
            onSaveDecryptedFile(uri, fileToSave.second)
        }
    }

    // Runtime permission flow for RECORD_AUDIO (Voice Notes)
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoiceRecording()
        } else {
            onShowMessage("Microphone permission is required to record encrypted voice notes.")
        }
    }

    val messagesList = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messagesList.size) {
        if (messagesList.isNotEmpty()) {
            listState.animateScrollToItem(messagesList.lastIndex)
            onMarkVisibleRead(messagesList)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Chat Room Top Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }

                MonogramAvatar(
                    name = chatItem.title,
                    colorIndex = chatItem.avatarColorIndex,
                    size = 40.dp,
                    isVault = chatItem.isVault,
                    isGroup = chatItem.isGroup,
                    showOnlineDot = chatItem.peerOnline,
                )

                Spacer(Modifier.width(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSafetySheet = true },
                ) {
                    Text(
                        text = chatItem.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (chatItem.disappearingSeconds > 0L) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        val subtitle = when {
                            chatItem.typingLabel != null -> chatItem.typingLabel
                            chatItem.isVault -> "Message yourself"
                            !isOnline -> "connecting…"
                            chatItem.isGroup -> "${chatItem.thread.participantUids.size} members"
                            chatItem.peerOnline -> "online"
                            else -> "tap for info"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                chatItem.typingLabel != null || chatItem.peerOnline -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!chatItem.isVault && !chatItem.isGroup) {
                    IconButton(
                        onClick = onStartVoiceCall,
                        modifier = Modifier.testTag("chat_voice_call_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = stringResource(R.string.cd_voice_call),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = onStartVideoCall,
                        modifier = Modifier.testTag("chat_video_call_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = stringResource(R.string.cd_video_call),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("chat_more_options_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Chat options",
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Verify Security Number") },
                            leadingIcon = { Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = elzinoColors.goldBadge) },
                            onClick = {
                                showOverflowMenu = false
                                showSafetySheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Disappearing Messages") },
                            leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                showDisappearingDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (chatItem.isPinned) "Unpin Chat" else "Pin Chat") },
                            leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onTogglePin()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (chatItem.isMuted) "Unmute Chat" else "Mute Chat") },
                            leadingIcon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null) },
                            onClick = {
                                showOverflowMenu = false
                                onToggleMute()
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = !isOnline) {
            OfflineStatusBanner()
        }

        // Messages Feed over bespoke blush silk & cherry-blossom wallpaper
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_elzino_chat_wallpaper_1797326448918),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = if (elzinoColors.isDark) 0.22f else 0.72f,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (elzinoColors.isDark) MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
                        else MaterialTheme.colorScheme.background.copy(alpha = 0.28f)
                    )
            )
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    )
                }

                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "e2ee_notice_pill") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    modifier = Modifier.clickable { showSafetySheet = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (chatItem.disappearingSeconds > 0L) {
                                                val timerStr = if (chatItem.disappearingSeconds == 86_400L) "24 hours" else "7 days"
                                                "Disappearing messages are on ($timerStr)"
                                            } else {
                                                stringResource(R.string.e2ee_banner_text)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        items(messagesState.data, key = { it.id }) { msg ->
                            val isOutgoing = msg.senderUid == currentUserId
                            MessageBubble(
                                message = msg,
                                isOutgoing = isOutgoing,
                                isVault = chatItem.isVault,
                                isGroup = chatItem.isGroup,
                                isPlayingVoice = playingVoiceMessageId == msg.id,
                                onImageClick = {
                                    if (msg.decryptedMediaBytes != null) {
                                        lightboxMessage = msg
                                    }
                                },
                                onVoicePlayToggle = { onToggleVoicePlayback(msg) },
                                onFileSaveClick = {
                                    val bytes = msg.decryptedMediaBytes
                                    if (bytes != null) {
                                        val name = msg.mediaFileName.ifBlank { "elzino_file" }
                                        pendingExportFile = name to bytes
                                        saveDocumentLauncher.launch(name)
                                    }
                                },
                                onReactionClick = { emoji -> onToggleReaction(msg, emoji) },
                                onLongPress = {
                                    if (!msg.deleted) {
                                        actionTarget = msg
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // Active Reply or Edit Strip
        AnimatedVisibility(visible = replyTarget != null || editingTarget != null) {
            val activeEdit = editingTarget
            val activeReply = replyTarget
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeEdit != null) "Editing message"
                            else "Replying to ${activeReply?.senderName.orEmpty()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = activeEdit?.plaintext ?: activeReply?.snippet.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = {
                        if (activeEdit != null) {
                            editingTarget = null
                            messageDraft = ""
                        } else {
                            replyTarget = null
                        }
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                    }
                }
            }
        }

        // Pending Photo Attachment Strip
        AnimatedVisibility(visible = pendingPhotoUri != null || pendingCameraBitmap != null || isSendingMedia) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (pendingPhotoUri != null) {
                        AsyncImage(
                            model = pendingPhotoUri,
                            contentDescription = "Selected photo preview",
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    } else if (pendingCameraBitmap != null) {
                        Image(
                            bitmap = pendingCameraBitmap!!.asImageBitmap(),
                            contentDescription = "Camera snapshot preview",
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSendingMedia) "Encrypting & sending media…" else "Ready to encrypt photo",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "AES-256-GCM encrypted before upload",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (isSendingMedia) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        IconButton(onClick = {
                            pendingPhotoUri = null
                            pendingCameraBitmap = null
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove attachment")
                        }
                    }
                }
            }
        }

        // Composer Bar OR Live Voice Recording Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            if (isRecordingVoice) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onCancelVoiceRecording,
                        modifier = Modifier.testTag("cancel_voice_recording_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Cancel voice note",
                            tint = ErrorRed,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(ErrorRed)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatDuration(recordingSeconds),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Recording E2EE voice note…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                onStopAndSendVoiceNote(replyTarget)
                                replyTarget = null
                            }
                            .testTag("send_voice_note_button"),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_stop_voice),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Box {
                        IconButton(
                            onClick = { showAttachMenu = true },
                            enabled = !isSendingMedia && editingTarget == null,
                            modifier = Modifier.testTag("attach_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AttachFile,
                                contentDescription = stringResource(R.string.cd_attach_file),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        DropdownMenu(
                            expanded = showAttachMenu,
                            onDismissRequest = { showAttachMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Photo from Gallery") },
                                leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = {
                                    showAttachMenu = false
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Camera Snapshot") },
                                leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = {
                                    showAttachMenu = false
                                    cameraSnapLauncher.launch(null)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Document") },
                                leadingIcon = { Icon(Icons.Filled.InsertDriveFile, contentDescription = null, tint = elzinoColors.goldBadge) },
                                onClick = {
                                    showAttachMenu = false
                                    documentPickerLauncher.launch(arrayOf("*/*"))
                                },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = messageDraft,
                        onValueChange = { next ->
                            if (next.length <= 3500) {
                                messageDraft = next
                                if (editingTarget == null) {
                                    onTypingChanged(next.isNotBlank())
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_input"),
                        placeholder = {
                            Text(
                                text = when {
                                    editingTarget != null -> "Edit message…"
                                    pendingPhotoUri != null || pendingCameraBitmap != null -> "Add a caption…"
                                    else -> stringResource(R.string.hint_message_input)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        )
                    )

                    Spacer(Modifier.width(6.dp))

                    val hasContentToSend = messageDraft.isNotBlank() || pendingPhotoUri != null || pendingCameraBitmap != null
                    val isEditing = editingTarget != null

                    if (hasContentToSend || isEditing) {
                        val canSend = !isSendingMedia && (messageDraft.isNotBlank() || pendingPhotoUri != null || pendingCameraBitmap != null)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .shadow(if (canSend) 6.dp else 0.dp, CircleShape, spotColor = MaterialTheme.colorScheme.primary)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) {
                                        Brush.linearGradient(listOf(elzinoColors.pinkGradientStart, elzinoColors.pinkGradientEnd))
                                    } else {
                                        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
                                    }
                                )
                                .clickable(enabled = canSend) {
                                    val editMsg = editingTarget
                                    val uri = pendingPhotoUri
                                    val bmp = pendingCameraBitmap
                                    val text = messageDraft
                                    val reply = replyTarget
                                    when {
                                        editMsg != null -> {
                                            editingTarget = null
                                            messageDraft = ""
                                            onEditMessage(editMsg.id, text)
                                        }
                                        uri != null -> {
                                            pendingPhotoUri = null
                                            replyTarget = null
                                            messageDraft = ""
                                            onSendPhotoUri(uri, text, reply)
                                        }
                                        bmp != null -> {
                                            pendingCameraBitmap = null
                                            replyTarget = null
                                            messageDraft = ""
                                            onSendCameraBitmap(bmp, text, reply)
                                        }
                                        text.isNotBlank() -> {
                                            replyTarget = null
                                            messageDraft = ""
                                            onSendText(text, reply)
                                        }
                                    }
                                }
                                .testTag("send_message_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isEditing) Icons.Filled.Check else Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_send_message),
                                tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        // Microphone button for Voice Notes
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .shadow(6.dp, CircleShape, spotColor = MaterialTheme.colorScheme.primary)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(elzinoColors.pinkGradientStart, elzinoColors.pinkGradientEnd))
                                )
                                .clickable(enabled = !isSendingMedia) {
                                    val hasPermission = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPermission) {
                                        onStartVoiceRecording()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                                .testTag("record_voice_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = stringResource(R.string.cd_record_voice),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // Message Long-Press Action Sheet (Reactions, Reply, Star, Forward, Edit, Recall)
    val selectedMsg = actionTarget
    if (selectedMsg != null) {
        val isOwn = selectedMsg.senderUid == currentUserId
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Quick Emoji Reactions Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    QuickReactions.forEach { emoji ->
                        val active = selectedMsg.reactions[currentUserId] == emoji
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onToggleReaction(selectedMsg, emoji)
                                    actionTarget = null
                                },
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                MessageActionRow(
                    icon = Icons.AutoMirrored.Filled.Reply,
                    label = "Reply",
                    onClick = {
                        replyTarget = ReplyContext(
                            messageId = selectedMsg.id,
                            senderName = selectedMsg.senderName,
                            snippet = selectedMsg.plaintext.ifBlank { selectedMsg.mediaFileName.ifBlank { selectedMsg.messageType } }.take(120),
                        )
                        editingTarget = null
                        actionTarget = null
                    },
                )

                MessageActionRow(
                    icon = Icons.Filled.Star,
                    label = "Star Message",
                    tint = elzinoColors.goldBadge,
                    onClick = {
                        onStarMessage(selectedMsg)
                        actionTarget = null
                    },
                )

                MessageActionRow(
                    icon = Icons.AutoMirrored.Filled.Forward,
                    label = "Forward to Chat…",
                    onClick = {
                        forwardTarget = selectedMsg
                        actionTarget = null
                    },
                )

                if (isOwn && selectedMsg.messageType == "text") {
                    MessageActionRow(
                        icon = Icons.Filled.Edit,
                        label = "Edit Message",
                        onClick = {
                            editingTarget = selectedMsg
                            replyTarget = null
                            messageDraft = selectedMsg.plaintext
                            actionTarget = null
                        },
                    )
                }

                if (isOwn) {
                    MessageActionRow(
                        icon = Icons.Filled.DeleteOutline,
                        label = "Recall for Everyone",
                        tint = ErrorRed,
                        onClick = {
                            onRecallMessage(selectedMsg.id)
                            actionTarget = null
                        },
                    )
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Forward-to-Chat Picker Dialog
    val msgToForward = forwardTarget
    if (msgToForward != null) {
        AlertDialog(
            onDismissRequest = { forwardTarget = null },
            icon = { Icon(Icons.AutoMirrored.Filled.Forward, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Forward Message") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(allChats, key = { it.thread.id }) { targetChat ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onForwardMessage(targetChat, msgToForward)
                                    forwardTarget = null
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MonogramAvatar(
                                    name = targetChat.title,
                                    colorIndex = targetChat.avatarColorIndex,
                                    size = 36.dp,
                                    isVault = targetChat.isVault,
                                    isGroup = targetChat.isGroup,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = targetChat.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Disappearing Messages Timer Dialog
    if (showDisappearingDialog) {
        AlertDialog(
            onDismissRequest = { showDisappearingDialog = false },
            icon = { Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Disappearing Messages") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Messages older than the selected timer are automatically hidden from this chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    listOf(
                        0L to "Off",
                        86_400L to "24 hours",
                        604_800L to "7 days",
                    ).forEach { (sec, label) ->
                        val selected = chatItem.disappearingSeconds == sec
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetDisappearingTimer(sec)
                                    showDisappearingDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(label, style = MaterialTheme.typography.titleSmall)
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDisappearingDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showSafetySheet) {
        SafetyNumberSheet(
            chatTitle = chatItem.title,
            safetyNumberGroups = safetyNumberGroups,
            onDismiss = { showSafetySheet = false },
        )
    }

    val mediaMsg = lightboxMessage
    if (mediaMsg != null && mediaMsg.decryptedMediaBytes != null) {
        FullScreenMediaDialog(
            imageBytes = mediaMsg.decryptedMediaBytes,
            caption = mediaMsg.plaintext,
            senderName = mediaMsg.senderName,
            onDismiss = { lightboxMessage = null },
        )
    }
}

@Composable
private fun MessageActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
            Text(text = label, style = MaterialTheme.typography.titleSmall, color = tint)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageBubble(
    message: DecryptedMessage,
    isOutgoing: Boolean,
    isVault: Boolean,
    isGroup: Boolean,
    isPlayingVoice: Boolean,
    onImageClick: () -> Unit,
    onVoicePlayToggle: () -> Unit,
    onFileSaveClick: () -> Unit,
    onReactionClick: (String) -> Unit,
    onLongPress: () -> Unit,
) {
    val elzinoColors = LocalElzinoColors.current
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isOutgoing) 20.dp else 5.dp,
        bottomEnd = if (isOutgoing) 5.dp else 20.dp,
    )
    val primaryBubbleTextColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryBubbleTextColor = if (isOutgoing) Color.White.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .shadow(
                    elevation = if (isOutgoing) 4.dp else 2.dp,
                    shape = bubbleShape,
                    spotColor = if (isOutgoing) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else Color.Black.copy(alpha = 0.08f),
                )
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {
                        if (!message.deleted) {
                            when (message.messageType) {
                                "image" -> if (message.decryptedMediaBytes != null) onImageClick()
                                "audio" -> onVoicePlayToggle()
                                "file" -> onFileSaveClick()
                            }
                        }
                    },
                    onLongClick = onLongPress,
                ),
            shape = bubbleShape,
            color = if (isOutgoing) Color.Transparent else elzinoColors.incomingBubble,
            border = if (!isOutgoing) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        ) {
            Column(
                modifier = Modifier
                    .then(
                        if (isOutgoing) {
                            Modifier.background(
                                Brush.linearGradient(
                                    listOf(elzinoColors.outgoingBubble, elzinoColors.outgoingBubbleEnd)
                                )
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                // Sender label inside group chats
                if (isGroup && !isOutgoing && !message.deleted) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }

                // Forwarded indicator
                if (message.forwarded && !message.deleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Forward,
                            contentDescription = null,
                            tint = secondaryBubbleTextColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Forwarded",
                            style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                            color = secondaryBubbleTextColor,
                        )
                    }
                }

                // Quoted Reply block
                if (!message.deleted && !message.replyToSender.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isOutgoing) Color.White.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    ) {
                        Row(modifier = Modifier.padding(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = message.replyToSender,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = message.replyToSnippet.orEmpty().ifBlank { "Message" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryBubbleTextColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // Media Payload by Message Type
                if (!message.deleted) {
                    when (message.messageType) {
                        "image" -> {
                            val imgBytes = message.decryptedMediaBytes
                            if (imgBytes != null) {
                                val bitmap = remember(message.id, imgBytes.size) {
                                    BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
                                }
                                if (bitmap != null) {
                                    val ratio = if (message.mediaWidth > 0 && message.mediaHeight > 0) {
                                        (message.mediaWidth.toFloat() / message.mediaHeight.toFloat()).coerceIn(0.65f, 1.75f)
                                    } else {
                                        1.25f
                                    }
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = message.plaintext.ifBlank { "Photo" },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(ratio)
                                            .clip(RoundedCornerShape(14.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                    if (message.plaintext.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                    }
                                }
                            }
                        }

                        "audio" -> {
                            val waveformHeights = remember(message.id) {
                                listOf(10, 18, 14, 24, 20, 12, 26, 16, 22, 14, 18, 10, 20, 16)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onVoicePlayToggle),
                                    shape = CircleShape,
                                    color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlayingVoice) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isPlayingVoice) "Pause voice note" else "Play voice note",
                                            tint = if (isOutgoing) MaterialTheme.colorScheme.primary else Color.White,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        waveformHeights.forEach { h ->
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(h.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(
                                                        when {
                                                            isOutgoing -> Color.White.copy(alpha = if (isPlayingVoice) 1f else 0.72f)
                                                            isPlayingVoice -> MaterialTheme.colorScheme.primary
                                                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (isPlayingVoice) "Playing • ${formatDuration(message.mediaDurationSec)}"
                                        else "Voice message • ${formatDuration(message.mediaDurationSec)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = secondaryBubbleTextColor,
                                    )
                                }
                            }
                        }

                        "file" -> {
                            val sizeKb = ((message.decryptedMediaBytes?.size ?: 0) / 1024).coerceAtLeast(1)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isOutgoing) Color.White.copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onFileSaveClick),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isOutgoing) Color.White.copy(alpha = 0.24f) else elzinoColors.goldContainer,
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.InsertDriveFile,
                                                contentDescription = null,
                                                tint = if (isOutgoing) Color.White else elzinoColors.goldBadge,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = message.mediaFileName.ifBlank { "Document" },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = primaryBubbleTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "$sizeKb KB • Tap to save",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secondaryBubbleTextColor,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = "Save document",
                                        tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Message Body Text (for text, captions, or recalled tombstone)
                val showText = message.deleted ||
                    message.messageType == "text" ||
                    (message.messageType == "image" && message.plaintext.isNotBlank())
                if (showText) {
                    Text(
                        text = message.plaintext,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontStyle = if (message.deleted) FontStyle.Italic else FontStyle.Normal
                        ),
                        color = if (message.deleted) secondaryBubbleTextColor else primaryBubbleTextColor,
                    )
                }

                Spacer(Modifier.height(4.dp))

                // Timestamp, Edited label, and Read Receipt Checks
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (message.edited && !message.deleted) {
                        Text(
                            text = "edited",
                            style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                            color = secondaryBubbleTextColor,
                        )
                    }
                    Text(
                        text = formatMessageTime(message.createdAtMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryBubbleTextColor,
                    )
                    if (isOutgoing) {
                        val isReadByPeer = if (isVault) !message.pendingSync else message.readBy.size >= 2
                        val statusIcon = when {
                            message.pendingSync -> Icons.Filled.Schedule
                            isReadByPeer -> Icons.Filled.DoneAll
                            else -> Icons.Filled.Check
                        }
                        val statusTint = when {
                            message.pendingSync -> elzinoColors.offlineAmber
                            isReadByPeer -> Color.White
                            else -> Color.White.copy(alpha = 0.72f)
                        }
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = when {
                                message.pendingSync -> "Sending"
                                isReadByPeer -> "Read"
                                else -> "Sent"
                            },
                            tint = statusTint,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        // Emoji Reaction Pills beneath bubble
        if (!message.deleted && message.reactions.isNotEmpty()) {
            val grouped = remember(message.reactions) {
                message.reactions.values.groupingBy { it }.eachCount().entries.toList()
            }
            FlowRow(
                modifier = Modifier.padding(top = 3.dp, start = 6.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                grouped.forEach { (emoji, count) ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onReactionClick(emoji) },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}
