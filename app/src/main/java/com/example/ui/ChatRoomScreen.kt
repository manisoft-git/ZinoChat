package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppPersonalizationStore
import com.example.data.BurnMessageStore
import com.example.data.ChatDraftStore
import com.example.data.ChatFontScaleStore
import com.example.data.ChatListItem
import com.example.data.ChatMoodTheme
import com.example.data.ChatNicknameStore
import com.example.data.ChatReadCursorStore
import com.example.data.ChatThemeStore
import com.example.data.DecryptedMessage
import com.example.data.DecryptedPinnedMessage
import com.example.data.DirectoryProfile
import com.example.data.ElziContactCard
import com.example.data.ElziMessageFormatter
import com.example.data.ElziSticker
import com.example.data.GroupInvite
import com.example.data.MessageReminderStore
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.PinnedMessageStore
import com.example.data.QuickReplySnippetStore
import com.example.data.ReplyContext
import com.example.data.ScheduledMessageStore
import com.example.data.UiState
import com.example.data.VideoStoryMetadata
import com.example.data.ViewOnceStore
import com.example.data.VoiceWaveformGenerator
import com.example.data.computeUnreadDividerPosition
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LocalElziColors
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private val QuickReactions = listOf("❤️", "👍", "😂", "😮", "😢", "🙏")
private val ExtraReactions = listOf(
    "🔥", "🎉", "🥰", "🤯", "👏", "💯",
    "🤩", "🥹", "🙌", "✨", "🌸", "💖",
    "🫡", "🤝", "🥳", "💅", "☕", "🫶",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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
    voicePlaybackSpeed: Float,
    showBackButton: Boolean,
    safetyNumberGroups: List<String>,
    onBack: () -> Unit,
    onSendText: (String, ReplyContext?) -> Unit,
    onSendPoll: (String, List<String>) -> Unit,
    onSendChecklist: (String, List<String>) -> Unit,
    onToggleChecklistItem: (DecryptedMessage, Int) -> Unit,
    onSendEvent: (String, String, String, String) -> Unit,
    onSendSticker: (ElziSticker) -> Unit,
    onSendTicTacToe: () -> Unit,
    onPlayTicTacToeMove: (DecryptedMessage, Int, String) -> Unit,
    onSendBillSplit: (String, String, Double, Int) -> Unit,
    onSendCountdown: (String, Long) -> Unit,
    onSendQuiz: (String, List<String>, Int) -> Unit,
    onSendPhotoUri: (Uri, String, ReplyContext?) -> Unit,
    onSendCameraBitmap: (Bitmap, String, ReplyContext?) -> Unit,
    onSendDocumentUri: (Uri, ReplyContext?) -> Unit,
    onSaveDecryptedFile: (Uri, ByteArray) -> Unit,
    onStartVoiceRecording: () -> Unit,
    onCancelVoiceRecording: () -> Unit,
    onStopAndSendVoiceNote: (ReplyContext?) -> Unit,
    onToggleVoicePlayback: (DecryptedMessage) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onToggleReaction: (DecryptedMessage, String) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onForwardMessage: (ChatListItem, DecryptedMessage) -> Unit,
    onStarMessage: (DecryptedMessage) -> Unit,
    onRecallMessage: (String) -> Unit,
    onRecallMessages: (List<String>) -> Unit = { ids -> ids.forEach(onRecallMessage) },
    onTypingChanged: (Boolean) -> Unit,
    onSetDisappearingTimer: (Long) -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onMarkVisibleRead: (List<DecryptedMessage>) -> Unit,
    onReportUser: (reportedUid: String, reportedName: String, reason: String, details: String) -> Unit,
    onReportUserWithBlock: ((reportedUid: String, reportedName: String, reason: String, details: String, alsoBlock: Boolean) -> Unit)? = null,
    onToggleBlockUser: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    allowBurnMessages: Boolean = true,
    onSendBurnMessage: (Int, String, ReplyContext?) -> Unit = { _, _, _ -> },
    slowModeSeconds: Long = 0L,
    isSlowModeExempt: Boolean = false,
    pendingJumpToMessageId: String? = null,
    onClearPendingJump: () -> Unit = {},
    directoryProfiles: List<DirectoryProfile> = emptyList(),
    onUpdateGroupSettings: (name: String, color: Int, description: String, adminOnly: Boolean, slowModeSec: Long) -> Unit = { _, _, _, _, _ -> },
    onToggleGroupMemberAdmin: (String) -> Unit = {},
    onAddGroupMembers: (List<DirectoryProfile>) -> Unit = {},
    onRemoveGroupMember: (String, String) -> Unit = { _, _ -> },
    onLeaveGroup: () -> Unit = {},
    onRetryQueuedMessage: (String) -> Unit = {},
    onDiscardQueuedMessage: (String) -> Unit = {},
    isRecordingPaused: Boolean = false,
    recordingAmplitudes: List<Float> = emptyList(),
    isVoicePlaybackPaused: Boolean = false,
    voicePlaybackProgress: Float = 0f,
    voicePlaybackPositionSec: Int = 0,
    onTogglePauseRecording: () -> Unit = {},
    onSeekVoicePlayback: (Float) -> Unit = {},
    allowVoiceNotes: Boolean = true,
    allowMediaUploads: Boolean = true,
    allowVideoMessages: Boolean = true,
    maxVideoMessageSeconds: Long = 30L,
    onInspectVideo: suspend (Uri) -> Result<VideoStoryMetadata> = { Result.failure(UnsupportedOperationException()) },
    onSendVideoUri: (Uri, String, Long, Long, ReplyContext?) -> Unit = { _, _, _, _, _ -> },
    onResolveEncryptedVideoFile: suspend (DecryptedMessage) -> File? = { null },
    sharedPins: List<DecryptedPinnedMessage> = emptyList(),
    allowSharedPins: Boolean = true,
    maxPinnedMessages: Int = 3,
    onPinMessageShared: (DecryptedMessage, Long) -> Unit = { _, _ -> },
    onUnpinMessageShared: (String) -> Unit = {},
    allowGroupInvites: Boolean = true,
    onLookupGroupInvite: (rawCode: String, onResult: (Result<GroupInvite?>) -> Unit) -> Unit = { _, cb -> cb(Result.success(null)) },
    onCreateOrRotateGroupInvite: (maxUses: Long, durationHours: Long, onResult: (Result<GroupInvite>) -> Unit) -> Unit = { _, _, _ -> },
    onRevokeGroupInvite: (onDone: () -> Unit) -> Unit = { it() },
    onSendContactCard: (DirectoryProfile, ReplyContext?) -> Unit = { _, _ -> },
    onOpenContactCardChat: (ElziContactCard) -> Unit = {},
    onCallContactCard: (ElziContactCard) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val elziColors = LocalElziColors.current
    val listState = rememberLazyListState()
    val uiScope = rememberCoroutineScope()
    val themeStore = remember(context) { ChatThemeStore(context) }

    val chatFontSize by ChatFontScaleStore.fontSize.collectAsStateWithLifecycle()
    val personalization by AppPersonalizationStore.prefs.collectAsStateWithLifecycle()
    val pinnedMessagesMap by PinnedMessageStore.pins.collectAsStateWithLifecycle()
    val allScheduled by ScheduledMessageStore.scheduled.collectAsStateWithLifecycle()
    val openedViewOnceIds by ViewOnceStore.openedIds.collectAsStateWithLifecycle()
    val burnExpirations by BurnMessageStore.expirations.collectAsStateWithLifecycle()
    val quickSnippets by QuickReplySnippetStore.snippets.collectAsStateWithLifecycle()
    val nicknamesMap by ChatNicknameStore.entries.collectAsStateWithLifecycle()
    val chatNickNote = nicknamesMap[chatItem.thread.id]
    val resolvedChatTitle = chatNickNote?.nickname?.takeIf { it.isNotBlank() } ?: chatItem.title
    val chatScheduled = remember(allScheduled, chatItem.thread.id) {
        allScheduled.filter { it.chatId == chatItem.thread.id }
    }
    val pinnedSummary = pinnedMessagesMap[chatItem.thread.id]

    var chatTheme by remember(chatItem.thread.id) { mutableStateOf(themeStore.getTheme(chatItem.thread.id)) }
    var messageDraft by remember(chatItem.thread.id) {
        mutableStateOf(ChatDraftStore.getDraft(context, chatItem.thread.id))
    }
    var whisperMode by remember(chatItem.thread.id) { mutableStateOf(false) }
    var burnTimerSec by remember(chatItem.thread.id) { mutableIntStateOf(0) }
    var viewOncePhoto by remember(chatItem.thread.id) { mutableStateOf(false) }
    var pendingPhotoUri by remember(chatItem.thread.id) { mutableStateOf<Uri?>(null) }
    var pendingCameraBitmap by remember(chatItem.thread.id) { mutableStateOf<Bitmap?>(null) }
    var replyTarget by remember(chatItem.thread.id) { mutableStateOf<ReplyContext?>(null) }
    var editingTarget by remember(chatItem.thread.id) { mutableStateOf<DecryptedMessage?>(null) }

    var isSearchOpen by remember(chatItem.thread.id) { mutableStateOf(false) }
    var inChatSearchQuery by remember(chatItem.thread.id) { mutableStateOf("") }
    var inChatSearchFilter by remember(chatItem.thread.id) { mutableStateOf("all") }
    var activeSearchMatchIdx by remember(chatItem.thread.id) { mutableIntStateOf(0) }

    var selectedMessageIds by remember(chatItem.thread.id) { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkForwardDialog by remember { mutableStateOf(false) }
    var showManageSnippetsSheet by remember { mutableStateOf(false) }
    var activeThreadRootId by remember(chatItem.thread.id) { mutableStateOf<String?>(null) }
    var pinDurationTarget by remember(chatItem.thread.id) { mutableStateOf<DecryptedMessage?>(null) }
    var showPinnedVaultSheet by remember(chatItem.thread.id) { mutableStateOf(false) }
    var infoTarget by remember(chatItem.thread.id) { mutableStateOf<DecryptedMessage?>(null) }
    var lastLocalSendMs by remember(chatItem.thread.id) { mutableLongStateOf(0L) }
    var remainingSlowModeSec by remember(chatItem.thread.id) { mutableIntStateOf(0) }

    val combinedPins = remember(sharedPins, pinnedSummary) {
        val merged = mutableListOf<DecryptedPinnedMessage>()
        merged.addAll(sharedPins)
        if (pinnedSummary != null && merged.none { it.messageId == pinnedSummary.messageId }) {
            merged.add(
                DecryptedPinnedMessage(
                    messageId = pinnedSummary.messageId,
                    senderName = pinnedSummary.senderName,
                    pinnedByUid = currentUserId,
                    pinnedByName = "You (Local)",
                    snippet = pinnedSummary.snippet,
                    pinnedAtMs = 0L,
                    expiresAtMs = 0L,
                    isShared = false,
                )
            )
        }
        merged
    }

    val groupMentionMembers = remember(chatItem.isGroup, chatItem.thread.participantUids, directoryProfiles, currentUserId) {
        if (!chatItem.isGroup) emptyList()
        else {
            val uidSet = chatItem.thread.participantUids.toSet()
            directoryProfiles
                .filter { it.userId in uidSet && it.userId != currentUserId }
                .sortedBy { it.displayName.lowercase() }
        }
    }

    BackHandler(enabled = selectedMessageIds.isNotEmpty()) {
        selectedMessageIds = emptySet()
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showGroupGovernanceSheet by remember(chatItem.thread.id) { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showContactPickerSheet by remember { mutableStateOf(false) }
    var showEmojiStickerTray by remember(chatItem.thread.id) { mutableStateOf(false) }
    var showCreatePollSheet by remember { mutableStateOf(false) }
    var showCreateChecklistSheet by remember { mutableStateOf(false) }
    var showCreateEventSheet by remember { mutableStateOf(false) }
    var showCreateBillSplitSheet by remember { mutableStateOf(false) }
    var showCreateCountdownSheet by remember { mutableStateOf(false) }
    var showCreateQuizSheet by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var showMediaHubSheet by remember { mutableStateOf(false) }
    var showInsightsSheet by remember { mutableStateOf(false) }
    var showThemePickerSheet by remember { mutableStateOf(false) }
    var showSafetySheet by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var lightboxMessage by remember { mutableStateOf<DecryptedMessage?>(null) }
    var activeVideoMessage by remember { mutableStateOf<DecryptedMessage?>(null) }
    var pendingVideoUri by remember(chatItem.thread.id) { mutableStateOf<Uri?>(null) }
    var actionTarget by remember { mutableStateOf<DecryptedMessage?>(null) }
    var reminderTarget by remember { mutableStateOf<DecryptedMessage?>(null) }
    var highlightedMessageId by remember(chatItem.thread.id) { mutableStateOf<String?>(null) }
    var showMoreReactions by remember(actionTarget?.id) { mutableStateOf(false) }
    var forwardTarget by remember { mutableStateOf<DecryptedMessage?>(null) }
    var pendingExportFile by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }
    var reportContext by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var showBlockConfirmDialog by remember(chatItem.thread.id) { mutableStateOf(false) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCameraBitmap = null
            pendingPhotoUri = uri
        }
    }

    // Zero-permission Android Video Picker (Play Policy compliant)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingVideoUri = uri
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

    // Runtime permission flow for CAMERA (Camera Snapshot now that CAMERA is declared in manifest for Video Calls)
    val cameraSnapPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraSnapLauncher.launch(null)
        } else {
            onShowMessage("Camera permission is required to take a camera snapshot.")
        }
    }

    val messagesList = (messagesState as? UiState.Success)?.data.orEmpty()
    val repliesByParentId = remember(messagesList) {
        messagesList
            .filter { !it.deleted && !it.replyToId.isNullOrBlank() }
            .groupBy { it.replyToId!! }
    }
    val isGroupAdmin = chatItem.isGroup && (chatItem.thread.isUserGroupAdmin(currentUserId) || isSlowModeExempt)
    val isBlockedByGroupLock = chatItem.isGroup && chatItem.thread.isAdminOnlyPosting && !isGroupAdmin
    val isPeerBlocked = !chatItem.isVault && !chatItem.isGroup && !chatItem.isOfficialAdmin && chatItem.isBlocked
    val effectiveSlowModeSec = maxOf(
        slowModeSeconds,
        if (chatItem.isGroup && !isGroupAdmin) chatItem.thread.effectiveGroupSlowModeSeconds else 0L,
    )
    val lastOwnMessageMs = remember(messagesList, currentUserId, lastLocalSendMs) {
        maxOf(
            lastLocalSendMs,
            messagesList.lastOrNull { it.senderUid == currentUserId && !it.deleted }?.createdAtMs ?: 0L,
        )
    }
    LaunchedEffect(effectiveSlowModeSec, isSlowModeExempt, chatItem.isVault, lastOwnMessageMs) {
        if (effectiveSlowModeSec <= 0L || isSlowModeExempt || chatItem.isVault || lastOwnMessageMs <= 0L) {
            remainingSlowModeSec = 0
            return@LaunchedEffect
        }
        while (true) {
            val remainingMs = (effectiveSlowModeSec * 1000L) - (System.currentTimeMillis() - lastOwnMessageMs)
            if (remainingMs <= 0L) {
                remainingSlowModeSec = 0
                break
            }
            remainingSlowModeSec = ((remainingMs + 999L) / 1000L).toInt()
            kotlinx.coroutines.delay(500L)
        }
    }
    val searchMatchIndices = remember(messagesList, inChatSearchQuery, inChatSearchFilter) {
        val q = inChatSearchQuery.trim()
        if (q.isEmpty() && inChatSearchFilter == "all") emptyList()
        else messagesList.mapIndexedNotNull { index, msg ->
            if (msg.deleted) return@mapIndexedNotNull null
            val matchesFilter = when (inChatSearchFilter) {
                "photos" -> msg.messageType == "image"
                "voice" -> msg.messageType == "audio"
                "files" -> msg.messageType == "file"
                "links" -> ElziMessageFormatter.extractUrls(msg.plaintext).isNotEmpty()
                else -> true
            }
            val matchesText = q.isEmpty() ||
                msg.plaintext.contains(q, ignoreCase = true) ||
                msg.mediaFileName.contains(q, ignoreCase = true)
            if (matchesFilter && matchesText) index else null
        }
    }
    val initialReadCursorMs = remember(chatItem.thread.id) {
        ChatReadCursorStore.cursors.value[chatItem.thread.id] ?: 0L
    }
    val unreadDividerInfo = remember(messagesList, currentUserId, initialReadCursorMs) {
        computeUnreadDividerPosition(messagesList, currentUserId, initialReadCursorMs)
    }
    var hasInitialScrolled by remember(chatItem.thread.id) { mutableStateOf(false) }

    val showJumpToBottom by remember(messagesList.size) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            messagesList.size > 4 && lastVisible < messagesList.size - 2
        }
    }
    val unreadBelowCount by remember(messagesList, currentUserId) {
        derivedStateOf {
            if (messagesList.isEmpty()) 0
            else {
                val lastVisibleItemIdx = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                val lastVisibleMsgIdx = (lastVisibleItemIdx - 1).coerceAtLeast(-1)
                if (lastVisibleMsgIdx >= messagesList.lastIndex) 0
                else messagesList.subList(lastVisibleMsgIdx + 1, messagesList.size).count { msg ->
                    msg.senderUid != currentUserId && !msg.deleted
                }
            }
        }
    }

    LaunchedEffect(pendingJumpToMessageId, messagesList) {
        val jumpId = pendingJumpToMessageId ?: return@LaunchedEffect
        val idx = messagesList.indexOfFirst { it.id == jumpId }
        if (idx >= 0) {
            highlightedMessageId = jumpId
            listState.animateScrollToItem(idx + 1)
            onClearPendingJump()
            kotlinx.coroutines.delay(2_600L)
            if (highlightedMessageId == jumpId) highlightedMessageId = null
        }
    }

    LaunchedEffect(chatItem.thread.id, messagesList.size) {
        val latestTs = maxOf(
            System.currentTimeMillis(),
            chatItem.thread.lastMessageAtMs,
            messagesList.lastOrNull()?.createdAtMs ?: 0L,
        )
        ChatReadCursorStore.markRead(context, chatItem.thread.id, latestTs)
        if (messagesList.isNotEmpty() && !isSearchOpen && pendingJumpToMessageId == null) {
            if (!hasInitialScrolled) {
                hasInitialScrolled = true
                val dividerPos = unreadDividerInfo
                if (dividerPos != null && dividerPos.second >= 4) {
                    listState.scrollToItem((dividerPos.first + 1).coerceAtMost(messagesList.size))
                } else {
                    listState.animateScrollToItem(messagesList.size)
                }
            } else if (!showJumpToBottom) {
                listState.animateScrollToItem(messagesList.size)
            }
            onMarkVisibleRead(messagesList)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Chat Room Top Header OR Contextual Multi-Select Action Bar
        val selectedMessages = remember(messagesList, selectedMessageIds) {
            if (selectedMessageIds.isEmpty()) emptyList()
            else messagesList.filter { it.id in selectedMessageIds && !it.deleted }
        }
        val ownSelectedIds = remember(selectedMessages, currentUserId) {
            selectedMessages.filter { it.senderUid == currentUserId }.map { it.id }
        }

        if (selectedMessageIds.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 4.dp,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.testTag("multiselect_top_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { selectedMessageIds = emptySet() },
                        modifier = Modifier.testTag("multiselect_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Exit multi-select",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = "${selectedMessages.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp),
                    )
                    IconButton(
                        onClick = {
                            val copied = selectedMessages.joinToString("\n") { m ->
                                val body = ElziMessageFormatter.formatChatListPreview(
                                    m.plaintext.ifBlank { m.mediaFileName.ifBlank { m.messageType } }
                                )
                                "${m.senderName}: $body"
                            }
                            if (copied.isNotBlank()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Elzi messages", copied))
                                onShowMessage("Copied ${selectedMessages.size} ${if (selectedMessages.size == 1) "message" else "messages"}")
                            }
                            selectedMessageIds = emptySet()
                        },
                        modifier = Modifier.testTag("multiselect_copy_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy selected messages",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    IconButton(
                        onClick = {
                            selectedMessages.forEach { onStarMessage(it) }
                            onShowMessage("Starred ${selectedMessages.size} ${if (selectedMessages.size == 1) "message" else "messages"}")
                            selectedMessageIds = emptySet()
                        },
                        modifier = Modifier.testTag("multiselect_star_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Star selected messages",
                            tint = elziColors.goldBadge,
                        )
                    }
                    IconButton(
                        onClick = { showBulkForwardDialog = true },
                        modifier = Modifier.testTag("multiselect_forward_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Forward,
                            contentDescription = "Forward selected messages",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (ownSelectedIds.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onRecallMessages(ownSelectedIds)
                                selectedMessageIds = emptySet()
                            },
                            modifier = Modifier.testTag("multiselect_recall_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Recall selected messages",
                                tint = ErrorRed,
                            )
                        }
                    }
                }
            }
        } else {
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
                    name = resolvedChatTitle,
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
                        .clickable {
                            if (chatItem.isGroup) showGroupGovernanceSheet = true
                            else showMediaHubSheet = true
                        }
                        .testTag("chat_header_info_button"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = resolvedChatTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (chatItem.isOfficialAdmin) ManisoftBluePalette.RoyalBlue else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (chatItem.isOfficialAdmin) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (chatItem.isOfficialAdmin) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified Official Elzi Account",
                                tint = ManisoftBluePalette.RoyalBlue,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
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
                            chatItem.isGroup -> buildString {
                                append("${chatItem.thread.participantUids.size} members")
                                if (chatItem.thread.isAdminOnlyPosting) append(" • Admins only")
                                else if (chatItem.thread.effectiveGroupSlowModeSeconds > 0L) {
                                    append(" • ${chatItem.thread.effectiveGroupSlowModeSeconds}s slow")
                                }
                            }
                            isPeerBlocked -> "Blocked • tap menu to unblock"
                            chatItem.peerOnline -> "online"
                            else -> "tap for info"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isPeerBlocked -> ErrorRed
                                chatItem.typingLabel != null || chatItem.peerOnline -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!chatItem.isVault && !chatItem.isGroup) {
                    val callIconTint = if (isPeerBlocked) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    IconButton(
                        onClick = {
                            if (isPeerBlocked) onShowMessage("Unblock $resolvedChatTitle to place a call")
                            else onStartVoiceCall()
                        },
                        modifier = Modifier.testTag("chat_voice_call_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = stringResource(R.string.cd_voice_call),
                            tint = callIconTint,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isPeerBlocked) onShowMessage("Unblock $resolvedChatTitle to place a video call")
                            else onStartVideoCall()
                        },
                        modifier = Modifier.testTag("chat_video_call_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = stringResource(R.string.cd_video_call),
                            tint = callIconTint,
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
                        if (chatItem.isGroup) {
                            DropdownMenuItem(
                                text = { Text("Group Info & Governance") },
                                leadingIcon = { Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = {
                                    showOverflowMenu = false
                                    showGroupGovernanceSheet = true
                                },
                                modifier = Modifier.testTag("group_info_menu_item"),
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Media, Links & Docs") },
                            leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                showOverflowMenu = false
                                showMediaHubSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Chat Insights & Stats") },
                            leadingIcon = { Icon(Icons.Filled.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                showOverflowMenu = false
                                showInsightsSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Search in Chat") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                showOverflowMenu = false
                                isSearchOpen = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Chat Theme & Wallpaper") },
                            leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                showOverflowMenu = false
                                showThemePickerSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Verify Security Number") },
                            leadingIcon = { Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = elziColors.goldBadge) },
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
                        DropdownMenuItem(
                            text = { Text("Nickname & Private Note") },
                            leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                showOverflowMenu = false
                                showNicknameDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Export Chat") },
                            leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                showOverflowMenu = false
                                if (messagesList.isEmpty()) {
                                    onShowMessage("No messages to export yet")
                                } else {
                                    val transcript = ElziMessageFormatter.formatExportTranscript(resolvedChatTitle, messagesList)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Elzi Chat — $resolvedChatTitle")
                                        putExtra(Intent.EXTRA_TEXT, transcript)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(shareIntent, "Export Elzi Chat"))
                                    }.onFailure {
                                        onShowMessage("Unable to open share sheet")
                                    }
                                }
                            },
                        )
                        if (!chatItem.isVault && !chatItem.isGroup && !chatItem.isOfficialAdmin) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isPeerBlocked) "Unblock User" else "Block User",
                                        color = if (isPeerBlocked) MaterialTheme.colorScheme.primary else ErrorRed,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Block,
                                        contentDescription = null,
                                        tint = if (isPeerBlocked) MaterialTheme.colorScheme.primary else ErrorRed,
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    if (isPeerBlocked) {
                                        onToggleBlockUser()
                                    } else {
                                        showBlockConfirmDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("block_user_menu_item"),
                            )
                        }
                        if (!chatItem.isVault && !chatItem.isOfficialAdmin) {
                            DropdownMenuItem(
                                text = { Text("Report User", color = ErrorRed) },
                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = ErrorRed) },
                                onClick = {
                                    showOverflowMenu = false
                                    reportContext = Triple(chatItem.peerUid, resolvedChatTitle, "")
                                },
                            )
                        }
                    }
                }
            }
        }
        }

        // Group Description / Announcement Mode Banner
        val groupDesc = chatItem.thread.groupDescription.orEmpty().trim()
        AnimatedVisibility(visible = chatItem.isGroup && (groupDesc.isNotEmpty() || chatItem.thread.isAdminOnlyPosting)) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGroupGovernanceSheet = true }
                    .testTag("chat_group_info_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (chatItem.thread.isAdminOnlyPosting) Icons.Filled.Campaign else Icons.Filled.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = buildString {
                            if (chatItem.thread.isAdminOnlyPosting) append("Announcement Mode • ")
                            append(groupDesc.ifBlank { "Only group admins can post • Tap for info" })
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Private Local Memo Strip when user saved a personal note for this chat
        val savedNoteText = chatNickNote?.note.orEmpty()
        AnimatedVisibility(visible = savedNoteText.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showNicknameDialog = true }
                    .testTag("chat_private_note_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.EditNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = savedNoteText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        AnimatedVisibility(visible = isSearchOpen) {
            ChatSearchBar(
                query = inChatSearchQuery,
                matchCount = searchMatchIndices.size,
                activeMatchIndex = activeSearchMatchIdx.coerceIn(0, (searchMatchIndices.size - 1).coerceAtLeast(0)),
                activeFilter = inChatSearchFilter,
                onFilterChange = { nextFilter ->
                    inChatSearchFilter = nextFilter
                    activeSearchMatchIdx = 0
                    val q = inChatSearchQuery.trim()
                    val firstIdx = messagesList.indexOfFirst { msg ->
                        if (msg.deleted) false
                        else {
                            val matchesFilter = when (nextFilter) {
                                "photos" -> msg.messageType == "image"
                                "voice" -> msg.messageType == "audio"
                                "files" -> msg.messageType == "file"
                                "links" -> ElziMessageFormatter.extractUrls(msg.plaintext).isNotEmpty()
                                else -> true
                            }
                            val matchesText = q.isEmpty() ||
                                msg.plaintext.contains(q, ignoreCase = true) ||
                                msg.mediaFileName.contains(q, ignoreCase = true)
                            (q.isNotEmpty() || nextFilter != "all") && matchesFilter && matchesText
                        }
                    }
                    if (firstIdx >= 0) {
                        uiScope.launch { listState.animateScrollToItem(firstIdx + 1) }
                    }
                },
                onQueryChange = { next ->
                    inChatSearchQuery = next
                    activeSearchMatchIdx = 0
                    val q = next.trim()
                    val firstIdx = messagesList.indexOfFirst { msg ->
                        if (msg.deleted) false
                        else {
                            val matchesFilter = when (inChatSearchFilter) {
                                "photos" -> msg.messageType == "image"
                                "voice" -> msg.messageType == "audio"
                                "files" -> msg.messageType == "file"
                                "links" -> ElziMessageFormatter.extractUrls(msg.plaintext).isNotEmpty()
                                else -> true
                            }
                            val matchesText = q.isEmpty() ||
                                msg.plaintext.contains(q, ignoreCase = true) ||
                                msg.mediaFileName.contains(q, ignoreCase = true)
                            (q.isNotEmpty() || inChatSearchFilter != "all") && matchesFilter && matchesText
                        }
                    }
                    if (firstIdx >= 0) {
                        uiScope.launch { listState.animateScrollToItem(firstIdx + 1) }
                    }
                },
                onPrevMatch = {
                    if (searchMatchIndices.isNotEmpty()) {
                        activeSearchMatchIdx = if (activeSearchMatchIdx <= 0) searchMatchIndices.lastIndex else activeSearchMatchIdx - 1
                        uiScope.launch { listState.animateScrollToItem(searchMatchIndices[activeSearchMatchIdx] + 1) }
                    }
                },
                onNextMatch = {
                    if (searchMatchIndices.isNotEmpty()) {
                        activeSearchMatchIdx = (activeSearchMatchIdx + 1) % searchMatchIndices.size
                        uiScope.launch { listState.animateScrollToItem(searchMatchIndices[activeSearchMatchIdx] + 1) }
                    }
                },
                onClose = {
                    isSearchOpen = false
                    inChatSearchQuery = ""
                    inChatSearchFilter = "all"
                    activeSearchMatchIdx = 0
                },
            )
        }

        AnimatedVisibility(visible = !isOnline) {
            OfflineStatusBanner()
        }

        if (combinedPins.isNotEmpty()) {
            SharedPinnedCarouselBanner(
                pins = combinedPins,
                canUnpin = !chatItem.isGroup || !chatItem.thread.isAdminOnlyPosting || isGroupAdmin,
                onJumpToMessage = { targetId ->
                    val idx = messagesList.indexOfFirst { it.id == targetId }
                    if (idx >= 0) {
                        uiScope.launch {
                            highlightedMessageId = targetId
                            listState.animateScrollToItem(idx + 1)
                            kotlinx.coroutines.delay(2_200L)
                            if (highlightedMessageId == targetId) highlightedMessageId = null
                        }
                    } else {
                        onShowMessage("Pinned message is outside the current window")
                    }
                },
                onOpenVaultSheet = { showPinnedVaultSheet = true },
                onUnpin = { pin ->
                    if (pin.isShared) {
                        onUnpinMessageShared(pin.messageId)
                    } else {
                        PinnedMessageStore.unpinMessage(context, chatItem.thread.id)
                        onShowMessage("Local pin removed")
                    }
                },
            )
        }

        // Messages Feed over customizable per-chat Mood Theme & Wallpaper
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (chatTheme.useBlossomWallpaper) {
                Image(
                    painter = painterResource(id = R.drawable.img_elzino_chat_wallpaper_1797326448918),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = if (elziColors.isDark) 0.22f else 0.72f,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (elziColors.isDark) MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.background.copy(alpha = 0.28f)
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (elziColors.isDark) {
                                    listOf(chatTheme.backdropDarkTop, chatTheme.backdropDarkBottom)
                                } else {
                                    listOf(chatTheme.backdropLightTop, chatTheme.backdropLightBottom)
                                }
                            )
                        )
                )
            }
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
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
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

                        itemsIndexed(messagesState.data, key = { _, it -> it.id }) { index, msg ->
                            val prevMsg = messagesState.data.getOrNull(index - 1)
                            val nextMsg = messagesState.data.getOrNull(index + 1)
                            val showDateDivider = prevMsg == null || !ElziMessageFormatter.isSameCalendarDay(
                                prevMsg.createdAtMs,
                                msg.createdAtMs,
                            )
                            val nextHasDateDivider = nextMsg == null || !ElziMessageFormatter.isSameCalendarDay(
                                msg.createdAtMs,
                                nextMsg.createdAtMs,
                            )
                            val groupedWithPrev = !showDateDivider &&
                                prevMsg != null &&
                                !prevMsg.deleted &&
                                !msg.deleted &&
                                prevMsg.senderUid == msg.senderUid &&
                                (msg.createdAtMs - prevMsg.createdAtMs) in 0L..180_000L
                            val groupedWithNext = !nextHasDateDivider &&
                                nextMsg != null &&
                                !nextMsg.deleted &&
                                !msg.deleted &&
                                nextMsg.senderUid == msg.senderUid &&
                                (nextMsg.createdAtMs - msg.createdAtMs) in 0L..180_000L
                            val threadReplies = repliesByParentId[msg.id].orEmpty()

                            if (showDateDivider) {
                                DateDividerPill(
                                    label = ElziMessageFormatter.formatDateHeader(msg.createdAtMs),
                                )
                            }
                            if (unreadDividerInfo != null && index == unreadDividerInfo.first) {
                                UnreadMessagesDividerBanner(unreadCount = unreadDividerInfo.second)
                            }
                            val isOutgoing = msg.senderUid == currentUserId
                            val isSelectionMode = selectedMessageIds.isNotEmpty()
                            val isSelected = msg.id in selectedMessageIds
                            MessageBubble(
                                message = msg,
                                currentUserId = currentUserId,
                                isOutgoing = isOutgoing,
                                isVault = chatItem.isVault,
                                isGroup = chatItem.isGroup,
                                isPlayingVoice = playingVoiceMessageId == msg.id,
                                voicePlaybackSpeed = voicePlaybackSpeed,
                                isVoicePaused = isVoicePlaybackPaused && playingVoiceMessageId == msg.id,
                                voicePlaybackProgress = if (playingVoiceMessageId == msg.id) voicePlaybackProgress else 0f,
                                voicePlaybackPositionSec = if (playingVoiceMessageId == msg.id) voicePlaybackPositionSec else 0,
                                chatTheme = chatTheme,
                                fontScale = chatFontSize.scale,
                                searchQuery = if (isSearchOpen) inChatSearchQuery else "",
                                isHighlighted = highlightedMessageId == msg.id,
                                groupedWithPrev = groupedWithPrev,
                                groupedWithNext = groupedWithNext,
                                threadReplyCount = threadReplies.size,
                                latestThreadReplier = threadReplies.lastOrNull()?.senderName.orEmpty(),
                                onOpenThread = { activeThreadRootId = msg.id },
                                selectionMode = isSelectionMode,
                                isSelected = isSelected,
                                onToggleSelect = {
                                    if (!msg.deleted) {
                                        selectedMessageIds = if (isSelected) {
                                            selectedMessageIds - msg.id
                                        } else {
                                            selectedMessageIds + msg.id
                                        }
                                    }
                                },
                                isViewOnceOpened = msg.id in openedViewOnceIds,
                                burnExpireAtMs = burnExpirations[msg.id],
                                onRevealBurn = { sec -> BurnMessageStore.startTimer(context, msg.id, sec) },
                                onBurnNow = { BurnMessageStore.expireNow(context, msg.id) },
                                onImageClick = {
                                    if (msg.decryptedMediaBytes != null) {
                                        if (ElziMessageFormatter.isViewOnceCaption(msg.plaintext)) {
                                            if (msg.id !in openedViewOnceIds) {
                                                ViewOnceStore.markOpened(context, msg.id)
                                                lightboxMessage = msg
                                            }
                                        } else {
                                            lightboxMessage = msg
                                        }
                                    }
                                },
                                onVideoClick = { activeVideoMessage = msg },
                                onVoicePlayToggle = { onToggleVoicePlayback(msg) },
                                onCycleVoiceSpeed = onCycleVoiceSpeed,
                                onSeekVoicePlayback = onSeekVoicePlayback,
                                onFileSaveClick = {
                                    val bytes = msg.decryptedMediaBytes
                                    if (bytes != null) {
                                        val name = msg.mediaFileName.ifBlank { "elzi_file" }
                                        pendingExportFile = name to bytes
                                        saveDocumentLauncher.launch(name)
                                    }
                                },
                                onReactionClick = { emoji -> onToggleReaction(msg, emoji) },
                                onToggleChecklistItem = { itemIdx -> onToggleChecklistItem(msg, itemIdx) },
                                onPlayTicTacToeMove = { cellIdx, symbol -> onPlayTicTacToeMove(msg, cellIdx, symbol) },
                                onRetrySend = { onRetryQueuedMessage(msg.id) },
                                onDiscardFailed = { onDiscardQueuedMessage(msg.id) },
                                onOpenContactCardChat = onOpenContactCardChat,
                                onCallContactCard = onCallContactCard,
                                onSwipeReply = {
                                    if (!msg.deleted && !isSelectionMode) {
                                        replyTarget = ReplyContext(
                                            messageId = msg.id,
                                            senderName = msg.senderName,
                                            snippet = ElziMessageFormatter.formatChatListPreview(
                                                msg.plaintext.ifBlank { msg.mediaFileName.ifBlank { msg.messageType } }
                                            ).take(120),
                                        )
                                        editingTarget = null
                                    }
                                },
                                onQuotedReplyClick = {
                                    val exactId = msg.replyToId
                                    val targetIdx = if (!exactId.isNullOrBlank()) {
                                        messagesState.data.indexOfFirst { it.id == exactId }
                                    } else {
                                        val quotedSender = msg.replyToSender
                                        val quotedSnippet = msg.replyToSnippet.orEmpty()
                                        messagesState.data.indexOfFirst { candidate ->
                                            !candidate.deleted &&
                                                candidate.senderName == quotedSender &&
                                                (quotedSnippet.isNotBlank() &&
                                                    ElziMessageFormatter.formatChatListPreview(candidate.plaintext)
                                                        .contains(quotedSnippet.take(24), ignoreCase = true))
                                        }
                                    }
                                    if (targetIdx >= 0) {
                                        val targetId = messagesState.data[targetIdx].id
                                        uiScope.launch {
                                            highlightedMessageId = targetId
                                            listState.animateScrollToItem(targetIdx + 1)
                                            kotlinx.coroutines.delay(2_200L)
                                            if (highlightedMessageId == targetId) highlightedMessageId = null
                                        }
                                    }
                                },
                                onLongPress = {
                                    if (!msg.deleted) {
                                        if (isSelectionMode) {
                                            selectedMessageIds = if (isSelected) selectedMessageIds - msg.id else selectedMessageIds + msg.id
                                        } else {
                                            actionTarget = msg
                                        }
                                    }
                                },
                            )
                        }
                    }

                    // Jump-to-Latest FAB with live unread count badge when scrolled up
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showJumpToBottom,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 14.dp),
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            SmallFloatingActionButton(
                                onClick = {
                                    if (messagesList.isNotEmpty()) {
                                        uiScope.launch { listState.animateScrollToItem(messagesList.size) }
                                    }
                                },
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = if (unreadBelowCount > 0) 6.dp else 0.dp, end = if (unreadBelowCount > 0) 4.dp else 0.dp)
                                    .testTag("jump_to_latest_fab"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = if (unreadBelowCount > 0) {
                                        "Scroll to $unreadBelowCount unread messages"
                                    } else {
                                        "Scroll to latest messages"
                                    },
                                )
                            }
                            if (unreadBelowCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("jump_to_latest_unread_badge"),
                                ) {
                                    Text(
                                        text = if (unreadBelowCount > 99) "99+" else unreadBelowCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scheduled Messages Banner for this chat
        ScheduledMessagesBanner(
            scheduled = chatScheduled,
            onSendNow = { queued ->
                ScheduledMessageStore.remove(context, queued.id)
                onSendText(queued.text, null)
                onShowMessage("Scheduled message sent")
            },
            onCancel = { queued ->
                ScheduledMessageStore.remove(context, queued.id)
                onShowMessage("Scheduled message cancelled")
            },
        )

        // Contextual Smart Quick Replies (when latest message is from someone else and draft is empty)
        val smartQuickReplies = remember(messagesList, currentUserId, messageDraft, editingTarget, isRecordingVoice, pendingPhotoUri, pendingCameraBitmap) {
            val latest = messagesList.lastOrNull()
            if (
                latest != null &&
                !latest.deleted &&
                latest.senderUid != currentUserId &&
                messageDraft.isBlank() &&
                editingTarget == null &&
                !isRecordingVoice &&
                pendingPhotoUri == null &&
                pendingCameraBitmap == null
            ) {
                ElziMessageFormatter.suggestQuickReplies(latest.plaintext, latest.messageType)
            } else {
                emptyList()
            }
        }
        AnimatedVisibility(visible = smartQuickReplies.isNotEmpty()) {
            QuickReplyChipsRow(
                suggestions = smartQuickReplies,
                onSelectReply = { quickText ->
                    onSendText(quickText, null)
                },
            )
        }

        // Live @Mention Autocomplete Bar for Group Chats
        val activeMentionQuery = remember(chatItem.isGroup, messageDraft, isRecordingVoice, editingTarget) {
            if (chatItem.isGroup && !isRecordingVoice && editingTarget == null) {
                ElziMessageFormatter.extractActiveMentionQuery(messageDraft)
            } else null
        }
        AnimatedVisibility(visible = activeMentionQuery != null) {
            if (activeMentionQuery != null) {
                GroupMentionSuggestionBar(
                    query = activeMentionQuery,
                    members = groupMentionMembers,
                    canMentionEveryone = isGroupAdmin,
                    onSelectToken = { token ->
                        val next = ElziMessageFormatter.applyMentionToDraft(messageDraft, token)
                        if (next.length <= 3500) {
                            messageDraft = next
                            ChatDraftStore.saveDraft(context, chatItem.thread.id, next)
                        }
                    },
                )
            }
        }

        // Quick Markdown Formatting Chips while typing
        AnimatedVisibility(visible = messageDraft.isNotBlank() && !isRecordingVoice) {
            QuickFormattingRow(
                onWrapFormat = { pre, suf ->
                    val next = if (messageDraft.isNotBlank()) {
                        val trimmed = messageDraft.trim()
                        if (trimmed.startsWith(pre) && trimmed.endsWith(suf) && trimmed.length > pre.length + suf.length) {
                            trimmed.removePrefix(pre).removeSuffix(suf)
                        } else {
                            "$pre$trimmed$suf"
                        }
                    } else "$pre$suf"
                    if (next.length <= 3500) {
                        messageDraft = next
                        if (editingTarget == null) {
                            ChatDraftStore.saveDraft(context, chatItem.thread.id, next)
                        }
                    }
                },
            )
        }

        // Active Whisper Mode Indicator Strip
        AnimatedVisibility(visible = whisperMode && editingTarget == null) {
            Surface(
                color = elziColors.goldContainer,
                border = BorderStroke(0.5.dp, elziColors.goldBadge.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.VisibilityOff,
                        contentDescription = null,
                        tint = elziColors.goldBadge,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Secret Whisper on — stays hidden until tapped",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { whisperMode = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "Turn off whisper mode")
                    }
                }
            }
        }

        // Active Burn-After-Reading Indicator Strip
        AnimatedVisibility(visible = burnTimerSec > 0 && editingTarget == null && allowBurnMessages) {
            Surface(
                color = Color(0xFFFF6D00).copy(alpha = 0.14f),
                border = BorderStroke(0.5.dp, Color(0xFFFF6D00).copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("burn_mode_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = Color(0xFFD84315),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Burn After Reading (${burnTimerSec}s) — self-destructs once read",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            burnTimerSec = when (burnTimerSec) {
                                15 -> 30
                                30 -> 60
                                else -> 15
                            }
                        },
                    ) {
                        Text("${burnTimerSec}s", color = Color(0xFFD84315), fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { burnTimerSec = 0 }) {
                        Icon(Icons.Filled.Close, contentDescription = "Turn off burn timer")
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
                            text = when {
                                isSendingMedia -> "Sending photo…"
                                viewOncePhoto -> "1× View-Once Photo ready"
                                else -> "Photo ready to send"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (viewOncePhoto) "Self-destructs after 1 view" else "End-to-end encrypted",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (viewOncePhoto) elziColors.goldBadge else MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (!isSendingMedia) {
                        FilterChip(
                            selected = viewOncePhoto,
                            onClick = { viewOncePhoto = !viewOncePhoto },
                            label = { Text("1× Once") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.LooksOne,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("toggle_view_once_photo"),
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
                            viewOncePhoto = false
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove attachment")
                        }
                    }
                }
            }
        }

        // Composer Bar OR Live Voice Recording Bar OR Locked Announcement Banner
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            if (isPeerBlocked) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("blocked_peer_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "You blocked $resolvedChatTitle",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Calls, stories & notifications from them are silenced.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = onToggleBlockUser,
                        modifier = Modifier.testTag("unblock_peer_banner_button"),
                    ) {
                        Text("Unblock", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (isBlockedByGroupLock) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .clickable { showGroupGovernanceSheet = true }
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .testTag("group_admin_only_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Only group admins can send messages • Tap for info",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )
                }
            } else if (isRecordingVoice) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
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
                            .background(if (isRecordingPaused) elziColors.offlineAmber else ErrorRed)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = formatDuration(recordingSeconds),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(10.dp))
                    // Live microphone amplitude waveform visualizer
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_voice_waveform"),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val displayBars = remember(recordingAmplitudes) {
                            val padded = if (recordingAmplitudes.size >= 18) {
                                recordingAmplitudes.takeLast(18)
                            } else {
                                List(18 - recordingAmplitudes.size) { 0.14f } + recordingAmplitudes
                            }
                            padded
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            displayBars.forEach { amp ->
                                val barDp = (4f + amp * 20f).coerceIn(4f, 24f).dp
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(barDp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            if (isRecordingPaused) {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                )
                            }
                        }
                        Text(
                            text = if (isRecordingPaused) "Paused • Tap mic to resume" else "Recording E2EE voice note…",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRecordingPaused) elziColors.offlineAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onTogglePauseRecording,
                        modifier = Modifier.testTag("pause_resume_voice_button"),
                    ) {
                        Icon(
                            imageVector = if (isRecordingPaused) Icons.Filled.Mic else Icons.Filled.Pause,
                            contentDescription = if (isRecordingPaused) "Resume recording" else "Pause recording",
                            tint = if (isRecordingPaused) MaterialTheme.colorScheme.primary else ErrorRed,
                        )
                    }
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    val slashMatches = remember(messageDraft, quickSnippets, editingTarget) {
                        if (editingTarget == null && messageDraft.startsWith("/")) {
                            QuickReplySnippetStore.matching(messageDraft)
                        } else {
                            emptyList()
                        }
                    }
                    AnimatedVisibility(visible = remainingSlowModeSec > 0 && editingTarget == null) {
                        Surface(
                            color = elziColors.offlineAmber.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("slow_mode_cooldown_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = elziColors.offlineAmber,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Slow mode active • Next message available in ${remainingSlowModeSec}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    AnimatedVisibility(visible = editingTarget == null && messageDraft.startsWith("/")) {
                        SlashSnippetsPopupBar(
                            matches = slashMatches,
                            onSelect = { snippet ->
                                messageDraft = snippet.text
                                ChatDraftStore.saveDraft(context, chatItem.thread.id, snippet.text)
                            },
                            onManageClick = { showManageSnippetsSheet = true },
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        IconButton(
                            onClick = { showEmojiStickerTray = !showEmojiStickerTray },
                            enabled = !isSendingMedia,
                            modifier = Modifier.testTag("emoji_sticker_tray_button"),
                        ) {
                            Icon(
                                imageVector = if (showEmojiStickerTray) Icons.Filled.Keyboard else Icons.Filled.EmojiEmotions,
                                contentDescription = if (showEmojiStickerTray) "Close emoji and sticker tray" else "Open emojis and stickers",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }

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
                        }

                        if (allowBurnMessages && editingTarget == null && pendingPhotoUri == null && pendingCameraBitmap == null) {
                            IconButton(
                                onClick = {
                                    burnTimerSec = when (burnTimerSec) {
                                        0 -> 15
                                        15 -> 30
                                        30 -> 60
                                        else -> 0
                                    }
                                    if (burnTimerSec > 0) whisperMode = false
                                },
                                modifier = Modifier.testTag("burn_timer_toggle"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = if (burnTimerSec > 0) "Burn timer ${burnTimerSec}s" else "Toggle burn after reading timer",
                                    tint = if (burnTimerSec > 0) Color(0xFFD84315) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { next ->
                                if (next.length <= 3500) {
                                    if (
                                        personalization.enterKeySends &&
                                        editingTarget == null &&
                                        remainingSlowModeSec == 0 &&
                                        next.length == messageDraft.length + 1 &&
                                        next.endsWith("\n") &&
                                        messageDraft.isNotBlank()
                                    ) {
                                        val clean = messageDraft.trim()
                                        if (clean.isNotEmpty()) {
                                            lastLocalSendMs = System.currentTimeMillis()
                                            val payload = if (whisperMode) ElziMessageFormatter.encodeWhisper(clean) else clean
                                            if (burnTimerSec > 0 && allowBurnMessages) {
                                                onSendBurnMessage(burnTimerSec, payload, replyTarget)
                                                burnTimerSec = 0
                                            } else {
                                                onSendText(payload, replyTarget)
                                            }
                                            messageDraft = ""
                                            whisperMode = false
                                            replyTarget = null
                                            ChatDraftStore.saveDraft(context, chatItem.thread.id, "")
                                            onTypingChanged(false)
                                            return@OutlinedTextField
                                        }
                                    }
                                    messageDraft = next
                                    if (editingTarget == null) {
                                        ChatDraftStore.saveDraft(context, chatItem.thread.id, next)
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
                                        burnTimerSec > 0 -> "Burn message (${burnTimerSec}s self-destruct)…"
                                        whisperMode -> "Type a secret whisper…"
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
                            val slowBlocked = !isEditing && remainingSlowModeSec > 0
                            val canSend = !isSendingMedia && !slowBlocked && (messageDraft.isNotBlank() || pendingPhotoUri != null || pendingCameraBitmap != null)
                            val sendStart = if (chatTheme == ChatMoodTheme.ROSE_SILK) elziColors.outgoingBubble else chatTheme.outgoingStart
                            val sendEnd = if (chatTheme == ChatMoodTheme.ROSE_SILK) elziColors.outgoingBubbleEnd else chatTheme.outgoingEnd
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .shadow(if (canSend) 6.dp else 0.dp, CircleShape, spotColor = MaterialTheme.colorScheme.primary)
                                    .clip(CircleShape)
                                    .background(
                                        if (canSend) {
                                            Brush.linearGradient(listOf(sendStart, sendEnd))
                                        } else {
                                            Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
                                        }
                                    )
                                    .combinedClickable(
                                        enabled = canSend,
                                        onClick = {
                                            val editMsg = editingTarget
                                            val uri = pendingPhotoUri
                                            val bmp = pendingCameraBitmap
                                            val text = messageDraft
                                            val reply = replyTarget
                                            val isWhisper = whisperMode
                                            showEmojiStickerTray = false
                                            when {
                                                editMsg != null -> {
                                                    editingTarget = null
                                                    messageDraft = ""
                                                    onEditMessage(editMsg.id, text)
                                                }
                                                uri != null -> {
                                                    val isOnce = viewOncePhoto
                                                    pendingPhotoUri = null
                                                    viewOncePhoto = false
                                                    replyTarget = null
                                                    messageDraft = ""
                                                    lastLocalSendMs = System.currentTimeMillis()
                                                    ChatDraftStore.saveDraft(context, chatItem.thread.id, "")
                                                    val finalCaption = if (isOnce) ElziMessageFormatter.encodeViewOnceCaption(text) else text
                                                    onSendPhotoUri(uri, finalCaption, reply)
                                                }
                                                bmp != null -> {
                                                    val isOnce = viewOncePhoto
                                                    pendingCameraBitmap = null
                                                    viewOncePhoto = false
                                                    replyTarget = null
                                                    messageDraft = ""
                                                    lastLocalSendMs = System.currentTimeMillis()
                                                    ChatDraftStore.saveDraft(context, chatItem.thread.id, "")
                                                    val finalCaption = if (isOnce) ElziMessageFormatter.encodeViewOnceCaption(text) else text
                                                    onSendCameraBitmap(bmp, finalCaption, reply)
                                                }
                                                text.isNotBlank() -> {
                                                    val activeBurnSec = burnTimerSec
                                                    replyTarget = null
                                                    messageDraft = ""
                                                    whisperMode = false
                                                    burnTimerSec = 0
                                                    lastLocalSendMs = System.currentTimeMillis()
                                                    ChatDraftStore.saveDraft(context, chatItem.thread.id, "")
                                                    if (activeBurnSec > 0 && allowBurnMessages) {
                                                        onSendBurnMessage(activeBurnSec, text, reply)
                                                    } else {
                                                        val outgoingText = if (isWhisper) ElziMessageFormatter.encodeWhisper(text) else text
                                                        onSendText(outgoingText, reply)
                                                    }
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            if (editingTarget == null && pendingPhotoUri == null && pendingCameraBitmap == null && messageDraft.isNotBlank()) {
                                                showScheduleSheet = true
                                            }
                                        },
                                    )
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
                                        Brush.linearGradient(listOf(elziColors.pinkGradientStart, elziColors.pinkGradientEnd))
                                    )
                                    .clickable(enabled = !isSendingMedia) {
                                        showEmojiStickerTray = false
                                        if (!allowVoiceNotes) {
                                            onShowMessage("Voice notes are temporarily paused by Mani\$oft")
                                            return@clickable
                                        }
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

                    AnimatedVisibility(visible = showEmojiStickerTray) {
                        EmojiAndStickerTray(
                            onInsertEmoji = { emoji ->
                                val next = (messageDraft + emoji).take(3500)
                                messageDraft = next
                                if (editingTarget == null) {
                                    ChatDraftStore.saveDraft(context, chatItem.thread.id, next)
                                }
                            },
                            onSendSticker = { sticker ->
                                onSendSticker(sticker)
                                showEmojiStickerTray = false
                            },
                        )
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
                // Quick Emoji Reactions Row + Expandable Full Reaction Picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickReactions.forEach { emoji ->
                        val active = selectedMsg.reactions[currentUserId] == emoji
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(42.dp)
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
                                Text(text = emoji, fontSize = 19.sp)
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable { showMoreReactions = !showMoreReactions }
                            .testTag("more_reactions_button"),
                        shape = CircleShape,
                        color = if (showMoreReactions) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (showMoreReactions) Icons.Filled.Close else Icons.Filled.Add,
                                contentDescription = if (showMoreReactions) "Hide extra reactions" else "More reactions",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showMoreReactions) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExtraReactions.forEach { emoji ->
                            val active = selectedMsg.reactions[currentUserId] == emoji
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onToggleReaction(selectedMsg, emoji)
                                        actionTarget = null
                                    },
                                shape = CircleShape,
                                color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 19.sp)
                                }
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
                            snippet = ElziMessageFormatter.formatChatListPreview(
                                selectedMsg.plaintext.ifBlank { selectedMsg.mediaFileName.ifBlank { selectedMsg.messageType } }
                            ).take(120),
                        )
                        editingTarget = null
                        actionTarget = null
                    },
                )

                val existingThreadCount = repliesByParentId[selectedMsg.id]?.size ?: 0
                MessageActionRow(
                    icon = Icons.AutoMirrored.Filled.Reply,
                    label = if (existingThreadCount > 0) "Open Thread ($existingThreadCount)" else "Start Thread",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        activeThreadRootId = selectedMsg.id
                        actionTarget = null
                    },
                )

                MessageActionRow(
                    icon = Icons.Filled.Checklist,
                    label = "Select Messages",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        selectedMessageIds = setOf(selectedMsg.id)
                        actionTarget = null
                    },
                )

                if (selectedMsg.plaintext.isNotBlank()) {
                    MessageActionRow(
                        icon = Icons.Filled.ContentCopy,
                        label = "Copy Text",
                        onClick = {
                            val copyable = ElziMessageFormatter.parseBurnMessage(selectedMsg.plaintext)?.let {
                                "🔥 Self-destructing message (${it.durationSec}s)"
                            }
                                ?: ElziMessageFormatter.parseWhisper(selectedMsg.plaintext)
                                ?: ElziMessageFormatter.parsePoll(selectedMsg.plaintext)?.question
                                ?: ElziMessageFormatter.parseEvent(selectedMsg.plaintext)?.let { ev ->
                                    "${ev.title} — ${ev.dateTime}" + if (ev.location.isNotBlank()) " @ ${ev.location}" else ""
                                }
                                ?: ElziMessageFormatter.parseSticker(selectedMsg.plaintext)?.label
                                ?: ElziMessageFormatter.parseBillSplit(selectedMsg.plaintext)?.let { split ->
                                    "${split.title} — ${split.currency}${"%.2f".format(split.perPerson)}/person (${split.splitCount} people)"
                                }
                                ?: ElziMessageFormatter.parseCountdown(selectedMsg.plaintext)?.title
                                ?: ElziMessageFormatter.parseQuiz(selectedMsg.plaintext)?.question
                                ?: ElziMessageFormatter.parseViewOnceCaption(selectedMsg.plaintext)?.ifBlank { "View-Once Photo" }
                                ?: ElziMessageFormatter.parseTicTacToe(selectedMsg.plaintext)?.let { "Tic-Tac-Toe game" }
                                ?: ElziMessageFormatter.parseChecklist(selectedMsg.plaintext)?.let { list ->
                                    "${list.title}\n" + list.items.joinToString("\n") { "- $it" }
                                }
                                ?: selectedMsg.plaintext
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Elzi Message", copyable))
                            onShowMessage("Copied to clipboard")
                            actionTarget = null
                        },
                    )
                }

                MessageActionRow(
                    icon = Icons.Filled.Info,
                    label = "Message Info & Read By",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        infoTarget = selectedMsg
                        actionTarget = null
                    },
                )

                val canPinSharedNow = allowSharedPins && (!chatItem.isGroup || !chatItem.thread.isAdminOnlyPosting || isGroupAdmin)
                MessageActionRow(
                    icon = Icons.Filled.PushPin,
                    label = if (canPinSharedNow) "Pin for Everyone (E2EE)" else "Pin Locally to Header",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        if (canPinSharedNow) {
                            pinDurationTarget = selectedMsg
                        } else {
                            val previewSnippet = ElziMessageFormatter.formatChatListPreview(
                                selectedMsg.plaintext.ifBlank { selectedMsg.mediaFileName.ifBlank { selectedMsg.messageType } }
                            )
                            PinnedMessageStore.pinMessage(
                                context = context,
                                chatId = chatItem.thread.id,
                                messageId = selectedMsg.id,
                                senderName = selectedMsg.senderName,
                                snippet = previewSnippet,
                            )
                            onShowMessage("Pinned locally to chat header")
                        }
                        actionTarget = null
                    },
                )

                MessageActionRow(
                    icon = Icons.Filled.Star,
                    label = "Star Message",
                    tint = elziColors.goldBadge,
                    onClick = {
                        onStarMessage(selectedMsg)
                        actionTarget = null
                    },
                )

                MessageActionRow(
                    icon = Icons.Filled.NotificationsActive,
                    label = "Remind Me…",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        reminderTarget = selectedMsg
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

                if (
                    isOwn &&
                    selectedMsg.messageType == "text" &&
                    ElziMessageFormatter.parsePoll(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseChecklist(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseEvent(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseSticker(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseTicTacToe(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseBillSplit(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseCountdown(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseQuiz(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseBurnMessage(selectedMsg.plaintext) == null &&
                    ElziMessageFormatter.parseContactCard(selectedMsg.plaintext) == null &&
                    !ElziMessageFormatter.isViewOnceCaption(selectedMsg.plaintext)
                ) {
                    MessageActionRow(
                        icon = Icons.Filled.Edit,
                        label = "Edit Message",
                        onClick = {
                            editingTarget = selectedMsg
                            replyTarget = null
                            messageDraft = ElziMessageFormatter.parseWhisper(selectedMsg.plaintext) ?: selectedMsg.plaintext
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
                } else if (selectedMsg.senderName != OFFICIAL_ADMIN_SENDER) {
                    MessageActionRow(
                        icon = Icons.Filled.Flag,
                        label = "Report Message",
                        tint = ErrorRed,
                        onClick = {
                            val snippet = ElziMessageFormatter.formatChatListPreview(selectedMsg.plaintext).take(200)
                            reportContext = Triple(
                                selectedMsg.senderUid,
                                selectedMsg.senderName,
                                "Reported message: \"$snippet\"",
                            )
                            actionTarget = null
                        },
                    )
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showAttachMenu) {
        ChatAttachmentTraySheet(
            allowMediaUploads = allowMediaUploads,
            allowVideoMessages = allowVideoMessages,
            maxVideoMessageSeconds = maxVideoMessageSeconds,
            allowBurnMessages = allowBurnMessages,
            whisperMode = whisperMode,
            burnTimerSec = burnTimerSec,
            onPickPhoto = {
                if (!allowMediaUploads) {
                    onShowMessage("Photo & file uploads are temporarily paused by Mani\$oft")
                } else {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            },
            onPickVideo = {
                if (!allowMediaUploads) {
                    onShowMessage("Photo & file uploads are temporarily paused by Mani\$oft")
                } else if (!allowVideoMessages) {
                    onShowMessage("Video messages are temporarily paused by Mani\$oft")
                } else {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                }
            },
            onTakeCameraSnap = {
                if (!allowMediaUploads) {
                    onShowMessage("Photo & file uploads are temporarily paused by Mani\$oft")
                } else {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        cameraSnapLauncher.launch(null)
                    } else {
                        cameraSnapPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }
            },
            onPickDocument = {
                if (!allowMediaUploads) {
                    onShowMessage("Photo & file uploads are temporarily paused by Mani\$oft")
                } else {
                    documentPickerLauncher.launch(arrayOf("*/*"))
                }
            },
            onPickContactCard = { showContactPickerSheet = true },
            onCreatePoll = { showCreatePollSheet = true },
            onCreateChecklist = { showCreateChecklistSheet = true },
            onCreateEvent = { showCreateEventSheet = true },
            onCreateBillSplit = { showCreateBillSplitSheet = true },
            onSendTicTacToe = onSendTicTacToe,
            onCreateCountdown = { showCreateCountdownSheet = true },
            onCreateQuiz = { showCreateQuizSheet = true },
            onScheduleMessage = { showScheduleSheet = true },
            onToggleWhisper = {
                whisperMode = !whisperMode
                if (whisperMode) burnTimerSec = 0
            },
            onManageSnippets = { showManageSnippetsSheet = true },
            onCycleBurnTimer = {
                burnTimerSec = when (burnTimerSec) {
                    0 -> 15
                    15 -> 30
                    30 -> 60
                    else -> 0
                }
                if (burnTimerSec > 0) whisperMode = false
            },
            onDismiss = { showAttachMenu = false },
        )
    }

    if (showContactPickerSheet) {
        PickContactToShareSheet(
            contacts = directoryProfiles,
            currentUserId = currentUserId,
            onSelectContact = { profile ->
                onSendContactCard(profile, replyTarget)
                replyTarget = null
            },
            onDismiss = { showContactPickerSheet = false },
        )
    }

    val remMsg = reminderTarget
    if (remMsg != null) {
        val maskedSnippet = ElziMessageFormatter.formatChatListPreview(
            remMsg.plaintext.ifBlank { remMsg.mediaFileName.ifBlank { remMsg.messageType } }
        )
        ScheduleReminderSheet(
            senderName = remMsg.senderName,
            previewSnippet = maskedSnippet,
            onSchedule = { note, triggerAtMs ->
                MessageReminderStore.schedule(
                    context = context,
                    chatId = chatItem.thread.id,
                    chatTitle = resolvedChatTitle,
                    messageId = remMsg.id,
                    senderName = remMsg.senderName,
                    snippet = maskedSnippet,
                    note = note,
                    triggerAtMs = triggerAtMs,
                )
                onShowMessage("Reminder set — find it at the top of Chats")
            },
            onDismiss = { reminderTarget = null },
        )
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

    if (showBulkForwardDialog && selectedMessageIds.isNotEmpty()) {
        val batchToForward = messagesList.filter { it.id in selectedMessageIds && !it.deleted }
        AlertDialog(
            onDismissRequest = { showBulkForwardDialog = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Forward, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Forward ${batchToForward.size} Messages") },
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
                                    batchToForward.forEach { msg ->
                                        onForwardMessage(targetChat, msg)
                                    }
                                    showBulkForwardDialog = false
                                    selectedMessageIds = emptySet()
                                    onShowMessage("Forwarded ${batchToForward.size} messages to ${targetChat.title}")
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
                TextButton(onClick = { showBulkForwardDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showManageSnippetsSheet) {
        ManageQuickSnippetsSheet(
            snippets = quickSnippets,
            onUpsert = { trigger, text ->
                QuickReplySnippetStore.upsert(context, trigger, text)
                onShowMessage("Saved shortcut /${QuickReplySnippetStore.normalizeTrigger(trigger)}")
            },
            onDelete = { trigger ->
                QuickReplySnippetStore.delete(context, trigger)
                onShowMessage("Removed /$trigger")
            },
            onDismiss = { showManageSnippetsSheet = false },
        )
    }

    if (showInsightsSheet) {
        val insights = remember(messagesList, currentUserId) {
            ElziMessageFormatter.computeChatInsights(messagesList, currentUserId)
        }
        ChatInsightsSheet(
            chatTitle = resolvedChatTitle,
            insights = insights,
            onDismiss = { showInsightsSheet = false },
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

    if (showCreatePollSheet) {
        CreatePollSheet(
            onCreatePoll = { question, options ->
                onSendPoll(question, options)
            },
            onDismiss = { showCreatePollSheet = false },
        )
    }

    if (showCreateChecklistSheet) {
        CreateChecklistSheet(
            onCreateChecklist = { title, items ->
                onSendChecklist(title, items)
            },
            onDismiss = { showCreateChecklistSheet = false },
        )
    }

    if (showCreateEventSheet) {
        CreateEventSheet(
            onCreateEvent = { title, dateTime, location, note ->
                onSendEvent(title, dateTime, location, note)
            },
            onDismiss = { showCreateEventSheet = false },
        )
    }

    if (showCreateBillSplitSheet) {
        CreateBillSplitSheet(
            onCreateBillSplit = { title, currency, amount, count ->
                onSendBillSplit(title, currency, amount, count)
            },
            onDismiss = { showCreateBillSplitSheet = false },
        )
    }

    if (showCreateCountdownSheet) {
        CreateCountdownSheet(
            onCreateCountdown = { title, targetMs ->
                onSendCountdown(title, targetMs)
            },
            onDismiss = { showCreateCountdownSheet = false },
        )
    }

    if (showCreateQuizSheet) {
        CreateQuizSheet(
            onCreateQuiz = { question, options, correctIdx ->
                onSendQuiz(question, options, correctIdx)
            },
            onDismiss = { showCreateQuizSheet = false },
        )
    }

    if (showNicknameDialog) {
        ChatNicknameNoteDialog(
            originalTitle = chatItem.title,
            existing = chatNickNote,
            onSave = { nick, note ->
                ChatNicknameStore.save(context, chatItem.thread.id, nick, note)
                onShowMessage("Saved nickname & note")
            },
            onDismiss = { showNicknameDialog = false },
        )
    }

    if (showScheduleSheet) {
        ScheduleMessageSheet(
            initialText = messageDraft,
            onSchedule = { scheduledText, targetMs ->
                ScheduledMessageStore.schedule(context, chatItem.thread.id, scheduledText, targetMs)
                if (scheduledText == messageDraft.trim()) {
                    messageDraft = ""
                    ChatDraftStore.saveDraft(context, chatItem.thread.id, "")
                }
                onShowMessage("Message scheduled")
            },
            onDismiss = { showScheduleSheet = false },
        )
    }

    if (showMediaHubSheet) {
        ChatMediaInfoSheet(
            chatItem = chatItem,
            messages = messagesList.filter { !ElziMessageFormatter.isViewOnceCaption(it.plaintext) },
            onStartVoiceCall = onStartVoiceCall,
            onStartVideoCall = onStartVideoCall,
            onOpenSearch = { isSearchOpen = true },
            onOpenTheme = { showThemePickerSheet = true },
            onOpenSafety = { showSafetySheet = true },
            onOpenPhoto = { photoMsg -> lightboxMessage = photoMsg },
            onOpenVideo = { videoMsg -> activeVideoMessage = videoMsg },
            onSaveFile = { fileMsg ->
                val bytes = fileMsg.decryptedMediaBytes
                if (bytes != null) {
                    val name = fileMsg.mediaFileName.ifBlank { "elzi_file" }
                    pendingExportFile = name to bytes
                    saveDocumentLauncher.launch(name)
                }
            },
            onDismiss = { showMediaHubSheet = false },
        )
    }

    if (showGroupGovernanceSheet && chatItem.isGroup) {
        GroupGovernanceSheet(
            chatItem = chatItem,
            currentUserId = currentUserId,
            isManisoftAdmin = isSlowModeExempt,
            directoryProfiles = directoryProfiles,
            onUpdateSettings = { name, color, desc, adminOnly, slowSec ->
                onUpdateGroupSettings(name, color, desc, adminOnly, slowSec)
                showGroupGovernanceSheet = false
            },
            onToggleMemberAdmin = onToggleGroupMemberAdmin,
            onAddMembers = onAddGroupMembers,
            onRemoveMember = onRemoveGroupMember,
            onLeaveGroup = onLeaveGroup,
            allowGroupInvites = allowGroupInvites,
            onLookupGroupInvite = onLookupGroupInvite,
            onCreateOrRotateGroupInvite = onCreateOrRotateGroupInvite,
            onRevokeGroupInvite = onRevokeGroupInvite,
            onCopyFeedback = onShowMessage,
            onDismiss = { showGroupGovernanceSheet = false },
        )
    }

    val activeThreadRoot = activeThreadRootId?.let { rootId ->
        messagesList.firstOrNull { it.id == rootId && !it.deleted }
    }
    if (activeThreadRoot != null) {
        val threadReplies = repliesByParentId[activeThreadRoot.id].orEmpty()
        MessageThreadSheet(
            rootMessage = activeThreadRoot,
            replies = threadReplies,
            currentUserId = currentUserId,
            remainingSlowModeSec = remainingSlowModeSec,
            onSendThreadReply = { text ->
                lastLocalSendMs = System.currentTimeMillis()
                onSendText(
                    text,
                    ReplyContext(
                        messageId = activeThreadRoot.id,
                        senderName = activeThreadRoot.senderName,
                        snippet = ElziMessageFormatter.formatChatListPreview(
                            activeThreadRoot.plaintext.ifBlank {
                                activeThreadRoot.mediaFileName.ifBlank { activeThreadRoot.messageType }
                            }
                        ).take(120),
                    ),
                )
            },
            onDismiss = { activeThreadRootId = null },
        )
    }

    val pendingPinMsg = pinDurationTarget
    if (pendingPinMsg != null) {
        PinDurationPickerDialog(
            maxPins = maxPinnedMessages,
            onSelectDurationHours = { hours ->
                onPinMessageShared(pendingPinMsg, hours)
                pinDurationTarget = null
            },
            onDismiss = { pinDurationTarget = null },
        )
    }

    if (showPinnedVaultSheet) {
        PinnedMessagesVaultSheet(
            pins = combinedPins,
            maxPins = maxPinnedMessages,
            canUnpin = !chatItem.isGroup || !chatItem.thread.isAdminOnlyPosting || isGroupAdmin,
            onJumpToMessage = { targetId ->
                val idx = messagesList.indexOfFirst { it.id == targetId }
                if (idx >= 0) {
                    uiScope.launch {
                        highlightedMessageId = targetId
                        listState.animateScrollToItem(idx + 1)
                        kotlinx.coroutines.delay(2_200L)
                        if (highlightedMessageId == targetId) highlightedMessageId = null
                    }
                } else {
                    onShowMessage("Pinned message is outside the current window")
                }
            },
            onUnpin = { pin ->
                if (pin.isShared) {
                    onUnpinMessageShared(pin.messageId)
                } else {
                    PinnedMessageStore.unpinMessage(context, chatItem.thread.id)
                    onShowMessage("Local pin removed")
                }
            },
            onDismiss = { showPinnedVaultSheet = false },
        )
    }

    val activeInfoMsg = infoTarget
    if (activeInfoMsg != null) {
        val infoReplyCount = repliesByParentId[activeInfoMsg.id]?.size ?: 0
        val canPinFromInfo = allowSharedPins && (!chatItem.isGroup || !chatItem.thread.isAdminOnlyPosting || isGroupAdmin)
        MessageInfoAuditSheet(
            message = activeInfoMsg,
            chatItem = chatItem,
            currentUserId = currentUserId,
            directoryProfiles = directoryProfiles,
            replyCount = infoReplyCount,
            canPinShared = canPinFromInfo,
            onPinClick = { pinDurationTarget = activeInfoMsg },
            onStarClick = { onStarMessage(activeInfoMsg) },
            onOpenThreadClick = { activeThreadRootId = activeInfoMsg.id },
            onDismiss = { infoTarget = null },
        )
    }

    if (showThemePickerSheet) {
        ChatThemePickerSheet(
            currentTheme = chatTheme,
            onSelectTheme = { chosen ->
                chatTheme = chosen
                themeStore.setTheme(chatItem.thread.id, chosen)
                onShowMessage("Chat theme set to ${chosen.title}")
            },
            onDismiss = { showThemePickerSheet = false },
        )
    }

    if (showSafetySheet) {
        SafetyNumberSheet(
            chatTitle = resolvedChatTitle,
            safetyNumberGroups = safetyNumberGroups,
            onDismiss = { showSafetySheet = false },
        )
    }

    val mediaMsg = lightboxMessage
    if (mediaMsg != null && mediaMsg.decryptedMediaBytes != null) {
        FullScreenMediaDialog(
            imageBytes = mediaMsg.decryptedMediaBytes,
            caption = ElziMessageFormatter.parseViewOnceCaption(mediaMsg.plaintext) ?: mediaMsg.plaintext,
            senderName = mediaMsg.senderName,
            onDismiss = { lightboxMessage = null },
        )
    }

    val chosenVideoUri = pendingVideoUri
    if (chosenVideoUri != null) {
        ChatVideoTrimComposerDialog(
            uri = chosenVideoUri,
            maxVideoMessageSeconds = maxVideoMessageSeconds,
            onInspectVideo = onInspectVideo,
            onDismiss = { pendingVideoUri = null },
            onSendVideo = { caption, startMs, endMs ->
                val reply = replyTarget
                pendingVideoUri = null
                replyTarget = null
                lastLocalSendMs = System.currentTimeMillis()
                onSendVideoUri(chosenVideoUri, caption, startMs, endMs, reply)
            },
        )
    }

    val playingVideo = activeVideoMessage
    if (playingVideo != null) {
        EncryptedVideoPlayerDialog(
            message = playingVideo,
            onResolveVideoFile = onResolveEncryptedVideoFile,
            onSaveVideoFile = { decryptedFile, suggestedName ->
                runCatching {
                    val bytes = decryptedFile.readBytes()
                    if (bytes.isNotEmpty()) {
                        pendingExportFile = suggestedName to bytes
                        saveDocumentLauncher.launch(suggestedName)
                    }
                }.onFailure {
                    onShowMessage("Unable to export decrypted video")
                }
            },
            onDismiss = { activeVideoMessage = null },
        )
    }

    if (showBlockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Block,
                    contentDescription = null,
                    tint = ErrorRed,
                )
            },
            title = { Text("Block $resolvedChatTitle?") },
            text = {
                Text(
                    "Blocked contacts won't be able to ring you with calls, their stories will be hidden, and chat notifications will be silenced. You can unblock them anytime in Settings."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBlockConfirmDialog = false
                        onToggleBlockUser()
                    },
                    modifier = Modifier.testTag("confirm_block_user_button"),
                ) {
                    Text("Block", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    reportContext?.let { (reportedUid, reportedName, prefill) ->
        val canAlsoBlock = !chatItem.isVault && !chatItem.isOfficialAdmin &&
            reportedUid.isNotBlank() && reportedUid != currentUserId &&
            !(chatItem.peerUid == reportedUid && isPeerBlocked)
        ReportUserDialog(
            reportedName = reportedName,
            initialDetails = prefill,
            showBlockOption = canAlsoBlock,
            onSubmit = { reason, details ->
                onReportUser(reportedUid, reportedName, reason, details)
                reportContext = null
            },
            onSubmitWithBlock = { reason, details, alsoBlock ->
                if (onReportUserWithBlock != null) {
                    onReportUserWithBlock(reportedUid, reportedName, reason, details, alsoBlock)
                } else {
                    onReportUser(reportedUid, reportedName, reason, details)
                }
                reportContext = null
            },
            onDismiss = { reportContext = null },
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
    currentUserId: String,
    isOutgoing: Boolean,
    isVault: Boolean,
    isGroup: Boolean,
    isPlayingVoice: Boolean,
    voicePlaybackSpeed: Float,
    isVoicePaused: Boolean = false,
    voicePlaybackProgress: Float = 0f,
    voicePlaybackPositionSec: Int = 0,
    chatTheme: ChatMoodTheme,
    fontScale: Float,
    searchQuery: String,
    isHighlighted: Boolean = false,
    groupedWithPrev: Boolean = false,
    groupedWithNext: Boolean = false,
    threadReplyCount: Int = 0,
    latestThreadReplier: String = "",
    onOpenThread: () -> Unit = {},
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    isViewOnceOpened: Boolean,
    burnExpireAtMs: Long?,
    onRevealBurn: (Int) -> Unit,
    onBurnNow: () -> Unit,
    onImageClick: () -> Unit,
    onVideoClick: () -> Unit = {},
    onVoicePlayToggle: () -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onSeekVoicePlayback: (Float) -> Unit = {},
    onFileSaveClick: () -> Unit,
    onReactionClick: (String) -> Unit,
    onToggleChecklistItem: (Int) -> Unit,
    onPlayTicTacToeMove: (Int, String) -> Unit,
    onRetrySend: () -> Unit = {},
    onDiscardFailed: () -> Unit = {},
    onOpenContactCardChat: (ElziContactCard) -> Unit = {},
    onCallContactCard: (ElziContactCard) -> Unit = {},
    onSwipeReply: () -> Unit,
    onQuotedReplyClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val elziColors = LocalElziColors.current
    val haptic = LocalHapticFeedback.current
    val dragScope = rememberCoroutineScope()
    val swipeOffsetX = remember(message.id) { Animatable(0f) }
    var hapticFired by remember(message.id) { mutableStateOf(false) }

    val viewOnceCaption = remember(message.id, message.plaintext, message.deleted) {
        if (!message.deleted && message.messageType == "image") ElziMessageFormatter.parseViewOnceCaption(message.plaintext) else null
    }
    val parsedPoll = remember(message.id, message.plaintext, message.deleted) {
        if (!message.deleted && message.messageType == "text") ElziMessageFormatter.parsePoll(message.plaintext) else null
    }
    val parsedChecklist = remember(message.id, message.plaintext, message.deleted) {
        if (!message.deleted && message.messageType == "text" && parsedPoll == null) {
            ElziMessageFormatter.parseChecklist(message.plaintext)
        } else null
    }
    val parsedEvent = remember(message.id, message.plaintext, message.deleted) {
        if (!message.deleted && message.messageType == "text" && parsedPoll == null && parsedChecklist == null) {
            ElziMessageFormatter.parseEvent(message.plaintext)
        } else null
    }
    val parsedSticker = remember(message.id, message.plaintext, message.deleted) {
        if (
            !message.deleted &&
            message.messageType == "text" &&
            parsedPoll == null &&
            parsedChecklist == null &&
            parsedEvent == null
        ) {
            ElziMessageFormatter.parseSticker(message.plaintext)
        } else null
    }
    val parsedTicTacToe = remember(message.id, message.plaintext, message.deleted) {
        if (
            !message.deleted &&
            message.messageType == "text" &&
            parsedPoll == null &&
            parsedChecklist == null &&
            parsedEvent == null &&
            parsedSticker == null
        ) {
            ElziMessageFormatter.parseTicTacToe(message.plaintext)
        } else null
    }
    val parsedBillSplit = remember(message.id, message.plaintext, message.deleted) {
        if (
            !message.deleted &&
            message.messageType == "text" &&
            parsedPoll == null &&
            parsedChecklist == null &&
            parsedEvent == null &&
            parsedSticker == null &&
            parsedTicTacToe == null
        ) {
            ElziMessageFormatter.parseBillSplit(message.plaintext)
        } else null
    }
    val parsedCountdown = remember(message.id, message.plaintext, message.deleted) {
        if (
            !message.deleted &&
            message.messageType == "text" &&
            parsedPoll == null &&
            parsedChecklist == null &&
            parsedEvent == null &&
            parsedSticker == null &&
            parsedTicTacToe == null &&
            parsedBillSplit == null
        ) {
            ElziMessageFormatter.parseCountdown(message.plaintext)
        } else null
    }
    val parsedQuiz = remember(message.id, message.plaintext, message.deleted) {
        if (
            !message.deleted &&
            message.messageType == "text" &&
            parsedPoll == null &&
            parsedChecklist == null &&
            parsedEvent == null &&
            parsedSticker == null &&
            parsedTicTacToe == null &&
            parsedBillSplit == null &&
            parsedCountdown == null
        ) {
            ElziMessageFormatter.parseQuiz(message.plaintext)
        } else null
    }
    val parsedBurn = remember(message.id, message.plaintext, message.deleted) {
        if (
            !message.deleted &&
            message.messageType == "text" &&
            parsedPoll == null &&
            parsedChecklist == null &&
            parsedEvent == null &&
            parsedSticker == null &&
            parsedTicTacToe == null &&
            parsedBillSplit == null &&
            parsedCountdown == null &&
            parsedQuiz == null
        ) {
            ElziMessageFormatter.parseBurnMessage(message.plaintext)
        } else null
    }
    val parsedWhisper = remember(message.id, message.plaintext, message.deleted) {
        if (
            !message.deleted &&
            message.messageType == "text" &&
            parsedPoll == null &&
            parsedChecklist == null &&
            parsedEvent == null &&
            parsedSticker == null &&
            parsedTicTacToe == null &&
            parsedBillSplit == null &&
            parsedCountdown == null &&
            parsedQuiz == null &&
            parsedBurn == null
        ) {
            ElziMessageFormatter.parseWhisper(message.plaintext)
        } else null
    }
    val parsedContactCard = remember(message.id, message.plaintext, message.deleted) {
        if (
            !message.deleted &&
            message.messageType == "text" &&
            parsedPoll == null &&
            parsedChecklist == null &&
            parsedEvent == null &&
            parsedSticker == null &&
            parsedTicTacToe == null &&
            parsedBillSplit == null &&
            parsedCountdown == null &&
            parsedQuiz == null &&
            parsedBurn == null &&
            parsedWhisper == null
        ) {
            ElziMessageFormatter.parseContactCard(message.plaintext)
        } else null
    }

    val uiPersonalization by AppPersonalizationStore.prefs.collectAsStateWithLifecycle()
    val cornerRadius = uiPersonalization.bubbleStyle.cornerDp.dp
    val bubbleShape = RoundedCornerShape(
        topStart = if (!isOutgoing && groupedWithPrev) 6.dp else cornerRadius,
        topEnd = if (isOutgoing && groupedWithPrev) 6.dp else cornerRadius,
        bottomStart = when {
            isOutgoing -> cornerRadius
            groupedWithNext -> 6.dp
            else -> 5.dp
        },
        bottomEnd = when {
            !isOutgoing -> cornerRadius
            groupedWithNext -> 6.dp
            else -> 5.dp
        },
    )
    val effectiveOutgoingStart = if (chatTheme == ChatMoodTheme.ROSE_SILK) elziColors.outgoingBubble else chatTheme.outgoingStart
    val effectiveOutgoingEnd = if (chatTheme == ChatMoodTheme.ROSE_SILK) elziColors.outgoingBubbleEnd else chatTheme.outgoingEnd
    val primaryBubbleTextColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryBubbleTextColor = if (isOutgoing) Color.White.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) {
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                } else Modifier
            )
            .then(
                if (selectionMode && !message.deleted) {
                    Modifier.clickable { onToggleSelect() }
                } else Modifier
            )
            .pointerInput(message.id, message.deleted, selectionMode) {
                if (message.deleted || selectionMode) return@pointerInput
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (swipeOffsetX.value + dragAmount).coerceIn(0f, 160f)
                        if (next >= 110f && !hapticFired) {
                            hapticFired = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        dragScope.launch { swipeOffsetX.snapTo(next) }
                    },
                    onDragEnd = {
                        if (swipeOffsetX.value >= 110f) {
                            onSwipeReply()
                        }
                        hapticFired = false
                        dragScope.launch {
                            swipeOffsetX.animateTo(
                                0f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            )
                        }
                    },
                    onDragCancel = {
                        hapticFired = false
                        dragScope.launch { swipeOffsetX.animateTo(0f) }
                    },
                )
            },
    ) {
        if (selectionMode && !message.deleted) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier
                    .align(if (isOutgoing) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 4.dp)
                    .size(22.dp),
            )
        }

        // Subtle swipe-to-reply indicator behind bubble
        if (swipeOffsetX.value > 18f) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
                    .size(34.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(swipeOffsetX.value.roundToInt(), 0) },
            horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 314.dp)
                    .shadow(
                        elevation = if (isOutgoing) 4.dp else 2.dp,
                        shape = bubbleShape,
                        spotColor = if (isOutgoing) effectiveOutgoingEnd.copy(alpha = 0.35f)
                        else Color.Black.copy(alpha = 0.08f),
                    )
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = {
                            if (selectionMode && !message.deleted) {
                                onToggleSelect()
                            } else if (!message.deleted) {
                                when (message.messageType) {
                                    "image" -> if (message.decryptedMediaBytes != null) onImageClick()
                                    "audio" -> onVoicePlayToggle()
                                    "file" -> onFileSaveClick()
                                }
                            }
                        },
                        onDoubleClick = {
                            if (!message.deleted && !selectionMode) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onReactionClick("❤️")
                            }
                        },
                        onLongClick = onLongPress,
                    ),
                shape = bubbleShape,
                color = if (isOutgoing) Color.Transparent else elziColors.incomingBubble,
                border = when {
                    isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    isHighlighted -> BorderStroke(2.2.dp, elziColors.goldBadge)
                    !isOutgoing && message.senderName == OFFICIAL_ADMIN_SENDER && !message.deleted ->
                        BorderStroke(1.5.dp, ManisoftBluePalette.RoyalBlue)
                    !isOutgoing -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    else -> null
                },
            ) {
                Column(
                    modifier = Modifier
                        .then(
                            if (isOutgoing) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        listOf(effectiveOutgoingStart, effectiveOutgoingEnd)
                                    )
                                )
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    // Official Verified ELZI| • |MANI$OFT Sender Badge
                    if (message.senderName == OFFICIAL_ADMIN_SENDER && !message.deleted) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isOutgoing) Color.White.copy(alpha = 0.22f)
                            else ManisoftBluePalette.RoyalBlue.copy(alpha = 0.14f),
                            modifier = Modifier.padding(bottom = 5.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Verified Official",
                                    tint = if (isOutgoing) Color.White else ManisoftBluePalette.RoyalBlue,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = OFFICIAL_ADMIN_SENDER,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOutgoing) Color.White else ManisoftBluePalette.RoyalBlue,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    } else if (isGroup && !isOutgoing && !message.deleted && !groupedWithPrev) {
                        // Sender label inside group chats (hidden on consecutive grouped follow-ups)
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

                    // Quoted Reply block (tappable to jump to original message)
                    if (!message.deleted && !message.replyToSender.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOutgoing) Color.White.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onQuotedReplyClick),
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
                                if (viewOnceCaption != null) {
                                    ViewOncePhotoCard(
                                        caption = viewOnceCaption,
                                        alreadyOpened = isViewOnceOpened,
                                        isOutgoing = isOutgoing,
                                        primaryTextColor = primaryBubbleTextColor,
                                        secondaryTextColor = secondaryBubbleTextColor,
                                        onOpenOnce = onImageClick,
                                    )
                                } else {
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
                            }

                            "video" -> {
                                EncryptedVideoMessageCard(
                                    message = message,
                                    isOutgoing = isOutgoing,
                                    onPlayClick = onVideoClick,
                                )
                                if (message.plaintext.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                }
                            }

                            "audio" -> {
                                val waveformBars = remember(message.id) {
                                    VoiceWaveformGenerator.barsForMessage(message.id, 20)
                                }
                                val speedLabel = when (voicePlaybackSpeed) {
                                    1.5f -> "1.5x"
                                    2.0f -> "2x"
                                    else -> "1x"
                                }
                                val isActivelyPlaying = isPlayingVoice && !isVoicePaused
                                val totalDuration = message.mediaDurationSec.coerceAtLeast(1)
                                val elapsedSec = voicePlaybackPositionSec.coerceIn(0, totalDuration)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onVoicePlayToggle)
                                            .testTag("voice_play_toggle_${message.id}"),
                                        shape = CircleShape,
                                        color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isActivelyPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (isActivelyPlaying) "Pause voice note" else "Play voice note",
                                                tint = if (isOutgoing) chatTheme.outgoingEnd else Color.White,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(30.dp)
                                                .pointerInput(message.id, isPlayingVoice) {
                                                    detectTapGestures { offset ->
                                                        val fraction = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 0.99f)
                                                        if (isPlayingVoice) {
                                                            onSeekVoicePlayback(fraction)
                                                        } else {
                                                            onVoicePlayToggle()
                                                        }
                                                    }
                                                }
                                                .testTag("voice_waveform_${message.id}"),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                waveformBars.forEachIndexed { idx, norm ->
                                                    val barFraction = idx.toFloat() / waveformBars.size.toFloat()
                                                    val isPassed = isPlayingVoice && barFraction <= voicePlaybackProgress
                                                    val barHeightDp = (6f + norm * 20f).dp
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(barHeightDp)
                                                            .clip(RoundedCornerShape(2.dp))
                                                            .background(
                                                                when {
                                                                    isOutgoing && isPassed -> Color.White
                                                                    isOutgoing -> Color.White.copy(alpha = 0.48f)
                                                                    isPassed -> MaterialTheme.colorScheme.primary
                                                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                                                }
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = when {
                                                isActivelyPlaying -> "${formatDuration(elapsedSec)} / ${formatDuration(totalDuration)} • Tap bars to seek"
                                                isPlayingVoice && isVoicePaused -> "Paused • ${formatDuration(elapsedSec)} / ${formatDuration(totalDuration)}"
                                                else -> "Voice message • ${formatDuration(totalDuration)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secondaryBubbleTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(50))
                                            .clickable(onClick = onCycleVoiceSpeed)
                                            .testTag("voice_speed_chip_${message.id}"),
                                        shape = RoundedCornerShape(50),
                                        color = if (isOutgoing) Color.White.copy(alpha = 0.24f)
                                        else MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = speedLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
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
                                            color = if (isOutgoing) Color.White.copy(alpha = 0.24f) else elziColors.goldContainer,
                                            modifier = Modifier.size(38.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.InsertDriveFile,
                                                    contentDescription = null,
                                                    tint = if (isOutgoing) Color.White else elziColors.goldBadge,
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

                    // Body Content: Encrypted Poll, Secret Whisper, or Rich Markdown + Clickable Links
                    when {
                        parsedPoll != null -> {
                            EncryptedPollCard(
                                poll = parsedPoll,
                                reactions = message.reactions,
                                currentUserId = currentUserId,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onVoteOption = { optIndex ->
                                    onReactionClick(ElziMessageFormatter.pollVoteToken(optIndex))
                                },
                            )
                        }

                        parsedChecklist != null -> {
                            EncryptedChecklistCard(
                                checklist = parsedChecklist,
                                reactions = message.reactions,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onToggleItem = onToggleChecklistItem,
                            )
                        }

                        parsedEvent != null -> {
                            EncryptedEventCard(
                                event = parsedEvent,
                                reactions = message.reactions,
                                currentUserId = currentUserId,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onSelectRsvp = { token -> onReactionClick(token) },
                            )
                        }

                        parsedSticker != null -> {
                            ElziStickerCard(
                                sticker = parsedSticker,
                                isOutgoing = isOutgoing,
                            )
                        }

                        parsedTicTacToe != null -> {
                            EncryptedTicTacToeCard(
                                game = parsedTicTacToe,
                                reactions = message.reactions,
                                currentUserId = currentUserId,
                                isVault = isVault,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onPlayMove = onPlayTicTacToeMove,
                            )
                        }

                        parsedBillSplit != null -> {
                            EncryptedBillSplitCard(
                                split = parsedBillSplit,
                                reactions = message.reactions,
                                currentUserId = currentUserId,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onTogglePaid = { onReactionClick(ElziMessageFormatter.billPaidToken()) },
                            )
                        }

                        parsedCountdown != null -> {
                            EncryptedCountdownCard(
                                countdown = parsedCountdown,
                                reactions = message.reactions,
                                currentUserId = currentUserId,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onToggleHype = { onReactionClick(ElziMessageFormatter.hypeToken()) },
                            )
                        }

                        parsedQuiz != null -> {
                            EncryptedQuizCard(
                                quiz = parsedQuiz,
                                reactions = message.reactions,
                                currentUserId = currentUserId,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onSelectAnswer = { idx -> onReactionClick(ElziMessageFormatter.quizAnswerToken(idx)) },
                            )
                        }

                        parsedBurn != null -> {
                            BurnAfterReadingCard(
                                messageId = message.id,
                                burn = parsedBurn,
                                isOutgoing = isOutgoing,
                                expireAtMs = burnExpireAtMs,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onReveal = { onRevealBurn(parsedBurn.durationSec) },
                                onBurnNow = onBurnNow,
                            )
                        }

                        parsedWhisper != null -> {
                            WhisperMessageCard(
                                secretText = parsedWhisper,
                                messageId = message.id,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                searchQuery = searchQuery,
                            )
                        }

                        parsedContactCard != null -> {
                            EncryptedContactCardBubble(
                                card = parsedContactCard,
                                currentUserId = currentUserId,
                                isOutgoing = isOutgoing,
                                primaryTextColor = primaryBubbleTextColor,
                                secondaryTextColor = secondaryBubbleTextColor,
                                onMessageClick = { onOpenContactCardChat(parsedContactCard) },
                                onCallClick = { onCallContactCard(parsedContactCard) },
                            )
                        }

                        message.deleted ||
                            message.messageType == "text" ||
                            ((message.messageType == "image" || message.messageType == "video") && message.plaintext.isNotBlank() && viewOnceCaption == null) -> {
                            val scaledBodyStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = (16f * fontScale).sp,
                                lineHeight = (22f * fontScale).sp,
                            )
                            if (message.deleted) {
                                Text(
                                    text = message.plaintext,
                                    style = scaledBodyStyle.copy(fontStyle = FontStyle.Italic),
                                    color = secondaryBubbleTextColor,
                                )
                            } else {
                                val formatted = ElziMessageFormatter.formatRichMessageText(
                                    rawText = message.plaintext,
                                    linkColor = if (isOutgoing) Color(0xFFFFF59D) else MaterialTheme.colorScheme.primary,
                                    codeBackground = if (isOutgoing) Color.Black.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    searchQuery = searchQuery,
                                )
                                Text(
                                    text = formatted,
                                    style = scaledBodyStyle,
                                    color = primaryBubbleTextColor,
                                )
                            }
                        }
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
                            val isReadByPeer = if (isVault) (!message.pendingSync && !message.sendFailed) else message.readBy.size >= 2
                            val statusIcon = when {
                                message.sendFailed -> Icons.Filled.ErrorOutline
                                message.pendingSync -> Icons.Filled.Schedule
                                isReadByPeer -> Icons.Filled.DoneAll
                                else -> Icons.Filled.Check
                            }
                            val statusTint = when {
                                message.sendFailed -> Color(0xFFFFB4AB)
                                message.pendingSync -> elziColors.offlineAmber
                                isReadByPeer -> Color.White
                                else -> Color.White.copy(alpha = 0.72f)
                            }
                            if (message.pendingSync && !message.sendFailed) {
                                Text(
                                    text = "queued",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = elziColors.offlineAmber,
                                )
                            }
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = when {
                                    message.sendFailed -> "Failed to send"
                                    message.pendingSync -> "Queued for delivery"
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

            // Durable Outbox Failed Delivery Action Bar (Retry / Discard)
            if (isOutgoing && message.sendFailed && !message.deleted) {
                Row(
                    modifier = Modifier.padding(top = 2.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Not delivered",
                        style = MaterialTheme.typography.labelSmall,
                        color = ErrorRed,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(
                        onClick = onRetrySend,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("retry_msg_${message.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    TextButton(
                        onClick = onDiscardFailed,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("discard_msg_${message.id}"),
                    ) {
                        Text(
                            text = "Discard",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Emoji Reaction Pills beneath bubble (excluding internal poll votes & checklist checks)
            if (!message.deleted && message.reactions.isNotEmpty()) {
                val grouped = remember(message.reactions) {
                    message.reactions.entries
                        .filter { (k, v) -> !ElziMessageFormatter.isInternalReactionEntry(k, v) }
                        .map { it.value }
                        .groupingBy { it }
                        .eachCount()
                        .entries
                        .toList()
                }
                if (grouped.isNotEmpty()) {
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
            if (!message.deleted && threadReplyCount > 0) {
                ThreadReplyPill(
                    replyCount = threadReplyCount,
                    latestReplier = latestThreadReplier,
                    isOutgoing = isOutgoing,
                    onClick = onOpenThread,
                    modifier = Modifier.testTag("thread_pill_${message.id}"),
                )
            }
        }
    }
}
