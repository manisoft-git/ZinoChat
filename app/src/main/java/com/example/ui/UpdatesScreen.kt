package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AuthorStoryReel
import com.example.data.BroadcastChannel
import com.example.data.CHANNEL_CATEGORIES
import com.example.data.DirectoryProfile
import com.example.data.MutedStoriesStore
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.StatusUpdate
import com.example.data.UiState
import com.example.data.VideoStoryMetadata
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.LocalElziColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToLong

private data class PendingStoryMedia(
    val uri: Uri,
    val isVideo: Boolean,
)

private fun formatClipTimestamp(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}

@Composable
fun UpdatesScreen(
    statusesState: UiState<List<StatusUpdate>>,
    ownProfile: DirectoryProfile?,
    currentUserId: String,
    isUploading: Boolean,
    knownProfiles: List<DirectoryProfile> = emptyList(),
    allowVideoStories: Boolean = true,
    maxVideoStorySeconds: Long = 30L,
    onPostTextStatus: (text: String, bgColorIndex: Int, durationHours: Long, fontStyle: String, audience: String) -> Unit,
    onPostImageStatus: (uri: Uri, caption: String, durationHours: Long, audience: String) -> Unit,
    onInspectVideo: suspend (Uri) -> Result<VideoStoryMetadata> = { Result.failure(UnsupportedOperationException()) },
    onPostVideoStatus: (uri: Uri, caption: String, startMs: Long, endMs: Long, durationHours: Long, audience: String) -> Unit = { _, _, _, _, _, _ -> },
    onResolveStatusVideoFile: suspend (StatusUpdate) -> File? = { null },
    onMarkStatusViewed: (StatusUpdate) -> Unit,
    onToggleStatusReaction: (StatusUpdate, String) -> Unit = { _, _ -> },
    onReplyToStatus: (StatusUpdate, String) -> Unit = { _, _ -> },
    onDeleteStatus: (String) -> Unit,
    channelsState: UiState<List<BroadcastChannel>> = UiState.Success(emptyList()),
    isOwnerAdmin: Boolean = false,
    allowChannels: Boolean = true,
    onOpenChannel: (BroadcastChannel) -> Unit = {},
    onToggleFollowChannel: (BroadcastChannel) -> Unit = {},
    onCreateChannel: (name: String, handle: String, description: String, category: String, accentColor: Int, asOfficial: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val elziColors = LocalElziColors.current
    val mutedAuthorIds by MutedStoriesStore.mutedAuthorIds.collectAsStateWithLifecycle()

    var showTextComposer by remember { mutableStateOf(false) }
    var pendingMedia by remember { mutableStateOf<PendingStoryMedia?>(null) }
    var viewingReelAuthorId by remember { mutableStateOf<String?>(null) }
    var viewingInitialIndex by remember { mutableIntStateOf(0) }
    var showMutedSection by remember { mutableStateOf(false) }
    var showCreateChannelSheet by remember { mutableStateOf(false) }
    var channelSearchQuery by remember { mutableStateOf("") }
    var selectedChannelCategory by remember { mutableStateOf("All") }

    val statusMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVideo = mime.startsWith("video/", ignoreCase = true) ||
                uri.toString().contains("/video/", ignoreCase = true)
            pendingMedia = PendingStoryMedia(uri = uri, isVideo = isVideo)
        }
    }

    val launchMediaPicker: () -> Unit = {
        val visualType = if (allowVideoStories) {
            ActivityResultContracts.PickVisualMedia.ImageAndVideo
        } else {
            ActivityResultContracts.PickVisualMedia.ImageOnly
        }
        statusMediaPicker.launch(PickVisualMediaRequest(visualType))
    }

    val knownUidSet = remember(knownProfiles) { knownProfiles.map { it.userId }.toSet() }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Updates",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Text(
                        text = "Stories • Channels",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            when (statusesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(statusesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }

                is UiState.Success -> {
                    val allActive = statusesState.data
                    val myStories = remember(allActive, currentUserId) {
                        allActive.filter { it.userId == currentUserId }.sortedBy { it.createdAtMs }
                    }

                    val myReel = remember(myStories, ownProfile, currentUserId) {
                        if (myStories.isEmpty()) null
                        else AuthorStoryReel(
                            userId = currentUserId,
                            authorName = ownProfile?.displayName ?: myStories.last().authorName,
                            authorColor = ownProfile?.avatarColor?.toInt() ?: myStories.last().authorColor.toInt(),
                            stories = myStories,
                            hasUnviewed = false,
                            latestCreatedAtMs = myStories.maxOf { it.createdAtMs },
                            isOfficial = false,
                            isMuted = false,
                        )
                    }

                    val groupedContactReels = remember(allActive, currentUserId, mutedAuthorIds, knownUidSet) {
                        allActive
                            .filter { it.userId != currentUserId }
                            .filter { st ->
                                st.effectiveAudience != "contacts" ||
                                    st.authorName == OFFICIAL_ADMIN_SENDER ||
                                    st.userId in knownUidSet
                            }
                            .groupBy { it.userId }
                            .map { (authorUid, list) ->
                                val chronological = list.sortedBy { it.createdAtMs }
                                val latest = chronological.last()
                                val hasUnviewed = chronological.any { currentUserId !in it.viewerUids }
                                val isOfficial = chronological.any { it.authorName == OFFICIAL_ADMIN_SENDER }
                                AuthorStoryReel(
                                    userId = authorUid,
                                    authorName = latest.authorName,
                                    authorColor = latest.authorColor.toInt(),
                                    stories = chronological,
                                    hasUnviewed = hasUnviewed,
                                    latestCreatedAtMs = latest.createdAtMs,
                                    isOfficial = isOfficial,
                                    isMuted = authorUid in mutedAuthorIds && !isOfficial,
                                )
                            }
                            .sortedWith(
                                compareByDescending<AuthorStoryReel> { it.isOfficial }
                                    .thenByDescending { it.hasUnviewed }
                                    .thenByDescending { it.latestCreatedAtMs }
                            )
                    }

                    val unmutedReels = remember(groupedContactReels) { groupedContactReels.filterNot { it.isMuted } }
                    val recentReels = remember(unmutedReels) { unmutedReels.filter { it.hasUnviewed || it.isOfficial } }
                    val viewedReels = remember(unmutedReels) { unmutedReels.filter { !it.hasUnviewed && !it.isOfficial } }
                    val mutedReels = remember(groupedContactReels) { groupedContactReels.filter { it.isMuted } }

                    // Resolve currently open reel live so reactions/views update in real time inside viewer!
                    val openReel = remember(viewingReelAuthorId, myReel, groupedContactReels) {
                        when (val id = viewingReelAuthorId) {
                            null -> null
                            currentUserId -> myReel
                            else -> groupedContactReels.firstOrNull { it.userId == id }
                        }
                    }

                    if (openReel != null) {
                        StoryReelViewerDialog(
                            reel = openReel,
                            initialStoryIndex = viewingInitialIndex,
                            currentUserId = currentUserId,
                            knownProfiles = knownProfiles,
                            onResolveVideoFile = onResolveStatusVideoFile,
                            onMarkViewed = onMarkStatusViewed,
                            onToggleReaction = onToggleStatusReaction,
                            onReplyToStory = onReplyToStatus,
                            onDelete = onDeleteStatus,
                            onDismiss = { viewingReelAuthorId = null },
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Horizontal Quick Story Ring Strip (when reels exist)
                        if (unmutedReels.isNotEmpty() || myReel != null) {
                            item(key = "quick_story_strip") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                ) {
                                    item(key = "strip_me") {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(68.dp)
                                                .clickable {
                                                    if (myReel != null) {
                                                        viewingInitialIndex = 0
                                                        viewingReelAuthorId = currentUserId
                                                    } else {
                                                        showTextComposer = true
                                                    }
                                                }
                                                .testTag("story_strip_my_status"),
                                        ) {
                                            Box {
                                                SegmentedStoryRing(
                                                    name = ownProfile?.displayName ?: "Me",
                                                    colorIndex = ownProfile?.avatarColor?.toInt() ?: 0,
                                                    stories = myStories,
                                                    currentUserId = currentUserId,
                                                    ringSize = 60.dp,
                                                    avatarSize = 48.dp,
                                                )
                                                if (myStories.isEmpty()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .align(Alignment.BottomEnd)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Add,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "My Story",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    items(unmutedReels, key = { "strip_${it.userId}" }) { reel ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(68.dp)
                                                .clickable {
                                                    val firstUnviewedIdx = reel.stories.indexOfFirst {
                                                        currentUserId !in it.viewerUids
                                                    }.takeIf { it >= 0 } ?: 0
                                                    viewingInitialIndex = firstUnviewedIdx
                                                    viewingReelAuthorId = reel.userId
                                                }
                                                .testTag("story_strip_${reel.userId}"),
                                        ) {
                                            SegmentedStoryRing(
                                                name = reel.authorName,
                                                colorIndex = reel.authorColor,
                                                stories = reel.stories,
                                                currentUserId = currentUserId,
                                                isOfficial = reel.isOfficial,
                                                ringSize = 60.dp,
                                                avatarSize = 48.dp,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = if (reel.isOfficial) "Elzi Official" else reel.authorName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (reel.hasUnviewed || reel.isOfficial) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // My Status Card
                        item(key = "my_status_header") {
                            val totalMyViews = myStories.sumOf { it.viewerUids.size }
                            val totalMyReacts = myStories.sumOf { it.totalReactions }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (myStories.isNotEmpty()) {
                                            viewingInitialIndex = 0
                                            viewingReelAuthorId = currentUserId
                                        } else {
                                            showTextComposer = true
                                        }
                                    }
                                    .testTag("my_status_card"),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box {
                                        SegmentedStoryRing(
                                            name = ownProfile?.displayName ?: "Elzi",
                                            colorIndex = ownProfile?.avatarColor?.toInt() ?: 0,
                                            stories = myStories,
                                            currentUserId = currentUserId,
                                        )
                                        if (myStories.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .align(Alignment.BottomEnd)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "My Status",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = if (myStories.isEmpty()) {
                                                if (allowVideoStories) {
                                                    "Tap to share a photo, video, or text story"
                                                } else {
                                                    "Tap to share a 6h, 24h, or 48h text or photo story"
                                                }
                                            } else {
                                                buildString {
                                                    append("${myStories.size} active")
                                                    append(" • $totalMyViews view(s)")
                                                    if (totalMyReacts > 0) append(" • $totalMyReacts reaction(s)")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = launchMediaPicker,
                                        modifier = Modifier.testTag("my_status_add_media_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (allowVideoStories) Icons.Filled.Videocam else Icons.Filled.PhotoCamera,
                                            contentDescription = if (allowVideoStories) "Post photo or video status" else "Post photo status",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }

                        // Recent Unviewed Reels
                        item(key = "recent_header") {
                            Text(
                                text = "Recent Updates",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                            )
                        }

                        if (recentReels.isEmpty() && viewedReels.isEmpty()) {
                            item(key = "no_updates") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                ) {
                                    Text(
                                        text = "No recent updates from contacts yet. Share a story with the buttons below!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp),
                                    )
                                }
                            }
                        } else {
                            if (recentReels.isEmpty()) {
                                item(key = "all_caught_up") {
                                    Text(
                                        text = "You're all caught up on recent stories.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                            } else {
                                items(recentReels, key = { "recent_${it.userId}" }) { reel ->
                                    AuthorReelRow(
                                        reel = reel,
                                        currentUserId = currentUserId,
                                        onClick = {
                                            val firstUnviewedIdx = reel.stories.indexOfFirst {
                                                currentUserId !in it.viewerUids
                                            }.takeIf { it >= 0 } ?: 0
                                            viewingInitialIndex = firstUnviewedIdx
                                            viewingReelAuthorId = reel.userId
                                        },
                                        onToggleMute = {
                                            MutedStoriesStore.toggleMute(context, reel.userId)
                                        },
                                    )
                                }
                            }
                        }

                        // Viewed Updates
                        if (viewedReels.isNotEmpty()) {
                            item(key = "viewed_header") {
                                Text(
                                    text = "Viewed Updates (${viewedReels.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                                )
                            }
                            items(viewedReels, key = { "viewed_${it.userId}" }) { reel ->
                                AuthorReelRow(
                                    reel = reel,
                                    currentUserId = currentUserId,
                                    onClick = {
                                        viewingInitialIndex = 0
                                        viewingReelAuthorId = reel.userId
                                    },
                                    onToggleMute = {
                                        MutedStoriesStore.toggleMute(context, reel.userId)
                                    },
                                )
                            }
                        }

                        // Collapsible Muted Updates
                        if (mutedReels.isNotEmpty()) {
                            item(key = "muted_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { showMutedSection = !showMutedSection }
                                        .padding(horizontal = 6.dp, vertical = 8.dp)
                                        .testTag("muted_stories_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Muted Updates (${mutedReels.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        imageVector = if (showMutedSection) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = "Toggle muted updates",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (showMutedSection) {
                                items(mutedReels, key = { "muted_${it.userId}" }) { reel ->
                                    AuthorReelRow(
                                        reel = reel,
                                        currentUserId = currentUserId,
                                        onClick = {
                                            viewingInitialIndex = 0
                                            viewingReelAuthorId = reel.userId
                                        },
                                        onToggleMute = {
                                            MutedStoriesStore.toggleMute(context, reel.userId)
                                        },
                                    )
                                }
                            }
                        }

                        // === PRIVACY-FIRST BROADCAST CHANNELS SECTION ===
                        item(key = "channels_section_divider") {
                            HorizontalDivider(
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }

                        item(key = "channels_section_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Channels",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "Follow updates privately — zero phone or email exposure",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (allowChannels || isOwnerAdmin) {
                                    FilledTonalButton(
                                        onClick = { showCreateChannelSheet = true },
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("create_channel_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("New", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (!allowChannels && !isOwnerAdmin) {
                            item(key = "channels_paused_notice") {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Broadcast Channels are currently paused by $OFFICIAL_ADMIN_SENDER.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        } else {
                            when (channelsState) {
                                is UiState.Loading -> {
                                    item(key = "channels_loading") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 18.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(24.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        }
                                    }
                                }

                                is UiState.Error -> {
                                    item(key = "channels_error") {
                                        Text(
                                            text = channelsState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(vertical = 8.dp),
                                        )
                                    }
                                }

                                is UiState.Success -> {
                                    val allChannels = channelsState.data.filter { !it.suspended || isOwnerAdmin }
                                    val followingChannels = allChannels.filter {
                                        currentUserId in it.followerUids || it.ownerUid == currentUserId
                                    }
                                    val query = channelSearchQuery.trim().lowercase()
                                    val exploreChannels = allChannels.filter { ch ->
                                        val matchCat = selectedChannelCategory == "All" || ch.category == selectedChannelCategory
                                        val matchQuery = query.isEmpty() ||
                                            ch.name.lowercase().contains(query) ||
                                            ch.handle.lowercase().contains(query) ||
                                            ch.description.lowercase().contains(query)
                                        val notAlreadyFollowing = query.isNotEmpty() || selectedChannelCategory != "All" ||
                                            (currentUserId !in ch.followerUids && ch.ownerUid != currentUserId)
                                        matchCat && matchQuery && notAlreadyFollowing
                                    }

                                    if (followingChannels.isNotEmpty()) {
                                        item(key = "channels_following_label") {
                                            Text(
                                                text = "Following (${followingChannels.size})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                                            )
                                        }
                                        items(followingChannels, key = { "following_ch_${it.id}" }) { ch ->
                                            BroadcastChannelRowCard(
                                                channel = ch,
                                                currentUserId = currentUserId,
                                                onOpen = { onOpenChannel(ch) },
                                                onToggleFollow = { onToggleFollowChannel(ch) },
                                            )
                                        }
                                    }

                                    item(key = "channels_explore_controls") {
                                        Column(
                                            modifier = Modifier.padding(top = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "Find Channels",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(start = 4.dp),
                                            )
                                            OutlinedTextField(
                                                value = channelSearchQuery,
                                                onValueChange = { channelSearchQuery = it },
                                                placeholder = { Text("Search channels or @handles…") },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Filled.Search,
                                                        contentDescription = null,
                                                    )
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("channels_search_input"),
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                (listOf("All") + CHANNEL_CATEGORIES).forEach { cat ->
                                                    FilterChip(
                                                        selected = selectedChannelCategory == cat,
                                                        onClick = { selectedChannelCategory = cat },
                                                        label = { Text(cat) },
                                                        modifier = Modifier.testTag("channel_filter_$cat"),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (exploreChannels.isEmpty()) {
                                        item(key = "channels_explore_empty") {
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(18.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(16.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Campaign,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                    Text(
                                                        text = if (allChannels.isEmpty()) {
                                                            "No broadcast channels yet. Tap + New to launch the first Elzi channel!"
                                                        } else {
                                                            "You're already following every matching channel."
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        items(exploreChannels, key = { "explore_ch_${it.id}" }) { ch ->
                                            BroadcastChannelRowCard(
                                                channel = ch,
                                                currentUserId = currentUserId,
                                                onOpen = { onOpenChannel(ch) },
                                                onToggleFollow = { onToggleFollowChannel(ch) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stacked Status Composer FABs (Text + Photo)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallFloatingActionButton(
                onClick = { showTextComposer = true },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("new_text_status_fab"),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "Post text status")
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(10.dp, RoundedCornerShape(20.dp), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(elziColors.pinkGradientStart, elziColors.pinkGradientEnd)
                        )
                    )
                    .clickable(onClick = launchMediaPicker)
                    .testTag("new_photo_status_fab"),
                contentAlignment = Alignment.Center,
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.PhotoCamera,
                        contentDescription = if (allowVideoStories) "Post photo or video status" else "Post photo status",
                        tint = Color.White,
                    )
                }
            }
        }
    }

    // Upgraded Text Status Composer Dialog (Font Style + Custom 6h/24h/48h TTL + Audience)
    if (showTextComposer) {
        TextStatusComposerDialog(
            onDismiss = { showTextComposer = false },
            onPost = { text, colorIdx, durationHours, fontStyle, audience ->
                onPostTextStatus(text, colorIdx, durationHours, fontStyle, audience)
                showTextComposer = false
            },
        )
    }

    // Unified WhatsApp-Grade Photo & Video Status Composer (Live Preview + Video Clip Trimmer + TTL + Audience)
    val selectedMedia = pendingMedia
    if (selectedMedia != null) {
        MediaStatusComposerDialog(
            media = selectedMedia,
            maxVideoStorySeconds = maxVideoStorySeconds,
            onInspectVideo = onInspectVideo,
            onDismiss = { pendingMedia = null },
            onPostPhoto = { caption, durationHours, audience ->
                onPostImageStatus(selectedMedia.uri, caption, durationHours, audience)
                pendingMedia = null
            },
            onPostVideo = { caption, startMs, endMs, durationHours, audience ->
                onPostVideoStatus(selectedMedia.uri, caption, startMs, endMs, durationHours, audience)
                pendingMedia = null
            },
        )
    }

    if (showCreateChannelSheet) {
        CreateChannelSheet(
            isOwnerAdmin = isOwnerAdmin,
            defaultOfficial = false,
            onCreate = { name, handle, description, category, accentColor, asOfficial ->
                onCreateChannel(name, handle, description, category, accentColor, asOfficial)
                showCreateChannelSheet = false
            },
            onDismiss = { showCreateChannelSheet = false },
        )
    }
}

@Composable
private fun AuthorReelRow(
    reel: AuthorStoryReel,
    currentUserId: String,
    onClick: () -> Unit,
    onToggleMute: () -> Unit,
) {
    val latest = reel.stories.last()
    val totalReacts = reel.stories.sumOf { it.totalReactions }
    val topEmoji = reel.stories
        .flatMap { it.reactions.orEmpty().values }
        .groupingBy { it }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("story_reel_${reel.userId}"),
        shape = RoundedCornerShape(18.dp),
        color = if (reel.isOfficial) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (reel.isOfficial) Color(0xFF0EA5E9).copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedStoryRing(
                name = reel.authorName,
                colorIndex = reel.authorColor,
                stories = reel.stories,
                currentUserId = currentUserId,
                isOfficial = reel.isOfficial,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = reel.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (reel.hasUnviewed || reel.isOfficial) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (reel.isOfficial) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Official",
                            tint = Color(0xFF0EA5E9),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (reel.stories.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "${reel.stories.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    text = buildString {
                        when (latest.statusType) {
                            "video" -> {
                                val sec = latest.effectiveVideoDurationSec
                                append(if (sec > 0L) "Video story (${sec}s)" else "Video story")
                            }
                            "image" -> append("Photo story")
                            else -> append(latest.text.take(36))
                        }
                        append(" • ${formatMessageTime(latest.createdAtMs)}")
                        if (totalReacts > 0 && topEmoji != null) {
                            append(" • $topEmoji $totalReacts")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!reel.isOfficial) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("mute_story_${reel.userId}"),
                ) {
                    Icon(
                        imageVector = if (reel.isMuted) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        contentDescription = if (reel.isMuted) "Unmute stories from ${reel.authorName}" else "Mute stories from ${reel.authorName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TextStatusComposerDialog(
    onDismiss: () -> Unit,
    onPost: (text: String, bgColorIndex: Int, durationHours: Long, fontStyle: String, audience: String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
    var durationHours by remember { mutableLongStateOf(24L) }
    var fontStyle by remember { mutableStateOf("classic") }
    var audience by remember { mutableStateOf("public") }

    val bgColor = AvatarPalette[colorIndex.coerceIn(0, AvatarPalette.lastIndex)]
    val fontOptions = listOf("classic" to "Classic", "bold" to "Bold", "mono" to "Mono", "serif" to "Serif")
    val ttlOptions = listOf(6L to "6h", 24L to "24h", 48L to "48h")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Status Story") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(bgColor, bgColor.copy(alpha = 0.65f))
                            )
                        )
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text.ifBlank { "Type your ${durationHours}h story…" },
                        style = storyTextStyleFor(fontStyle, MaterialTheme.typography.titleMedium),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Color Swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarPalette.forEachIndexed { idx, col ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(col)
                                .then(
                                    if (idx == colorIndex) Modifier.border(2.5.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorIndex = idx }
                        )
                    }
                }

                // Font Style Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    fontOptions.forEach { (id, label) ->
                        FilterChip(
                            selected = fontStyle == id,
                            onClick = { fontStyle = id },
                            label = { Text(label) },
                            modifier = Modifier.testTag("story_font_$id"),
                        )
                    }
                }

                // Duration (6h / 24h / 48h) & Audience Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ttlOptions.forEach { (hrs, label) ->
                        FilterChip(
                            selected = durationHours == hrs,
                            onClick = { durationHours = hrs },
                            label = { Text(label) },
                            modifier = Modifier.testTag("story_ttl_$hrs"),
                        )
                    }
                    FilterChip(
                        selected = audience == "public",
                        onClick = { audience = if (audience == "public") "contacts" else "public" },
                        leadingIcon = {
                            Icon(
                                imageVector = if (audience == "public") Icons.Filled.Public else Icons.Filled.Group,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(if (audience == "public") "Public" else "Contacts") },
                        modifier = Modifier.testTag("story_audience_toggle"),
                    )
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 400) text = it },
                    placeholder = { Text("What's on your mind?") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_text_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onPost(text, colorIndex, durationHours, fontStyle, audience) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("post_status_button"),
            ) {
                Text("Post (${durationHours}h)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun MediaStatusComposerDialog(
    media: PendingStoryMedia,
    maxVideoStorySeconds: Long,
    onInspectVideo: suspend (Uri) -> Result<VideoStoryMetadata>,
    onDismiss: () -> Unit,
    onPostPhoto: (caption: String, durationHours: Long, audience: String) -> Unit,
    onPostVideo: (caption: String, startMs: Long, endMs: Long, durationHours: Long, audience: String) -> Unit,
) {
    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var durationHours by remember { mutableLongStateOf(24L) }
    var audience by remember { mutableStateOf("public") }
    val ttlOptions = listOf(6L to "6h", 24L to "24h", 48L to "48h")

    var previewBitmap by remember(media.uri) { mutableStateOf<Bitmap?>(null) }
    var videoMeta by remember(media.uri) { mutableStateOf<VideoStoryMetadata?>(null) }
    var inspectionError by remember(media.uri) { mutableStateOf<String?>(null) }
    var isInspecting by remember(media.uri) { mutableStateOf(true) }

    val maxClipMs = maxVideoStorySeconds.coerceIn(15L, 60L) * 1_000L
    var clipStartMs by remember(media.uri) { mutableLongStateOf(0L) }
    var clipLengthMs by remember(media.uri) { mutableLongStateOf(maxClipMs) }

    LaunchedEffect(media.uri, media.isVideo) {
        isInspecting = true
        inspectionError = null
        if (media.isVideo) {
            onInspectVideo(media.uri)
                .onSuccess { meta ->
                    videoMeta = meta
                    clipStartMs = 0L
                    clipLengthMs = min(meta.durationMs, maxClipMs)
                    if (meta.thumbnailBytes.isNotEmpty()) {
                        previewBitmap = withContext(Dispatchers.IO) {
                            runCatching {
                                BitmapFactory.decodeByteArray(meta.thumbnailBytes, 0, meta.thumbnailBytes.size)
                            }.getOrNull()
                        }
                    }
                }
                .onFailure {
                    inspectionError = it.localizedMessage ?: "Unable to read selected video"
                }
        } else {
            previewBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    context.contentResolver.openInputStream(media.uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                }.getOrNull()
            }
        }
        isInspecting = false
    }

    val totalDurationMs = videoMeta?.durationMs ?: 0L
    val clampedClipEndMs = if (totalDurationMs > 0L) {
        min(totalDurationMs, clipStartMs + clipLengthMs)
    } else {
        maxClipMs
    }
    val effectiveClipSec = ((clampedClipEndMs - clipStartMs) / 1_000L).coerceAtLeast(1L)
    val maxStartMs = (totalDurationMs - min(totalDurationMs, clipLengthMs)).coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (media.isVideo) Icons.Filled.Videocam else Icons.Filled.PhotoCamera,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(if (media.isVideo) "Share Video Story" else "Share Photo Story")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Live Photo or Video Poster Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0E0E14)),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = previewBitmap
                    if (isInspecting) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    } else if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = if (media.isVideo) "Video story preview" else "Photo story preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Text(
                            text = inspectionError ?: if (media.isVideo) "Video ready" else "Photo ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp),
                        )
                    }

                    if (media.isVideo && !isInspecting && inspectionError == null) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "VIDEO • ${formatClipTimestamp(clampedClipEndMs - clipStartMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                        val meta = videoMeta
                        if (meta != null && meta.fileSizeBytes > 0L) {
                            val mbText = String.format("%.1f MB", meta.fileSizeBytes / (1024.0 * 1024.0))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = mbText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                // Interactive Video Clip Trimmer (whenever video exceeds 5s or maxVideoStorySeconds)
                if (media.isVideo && videoMeta != null && totalDurationMs > 5_000L) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Clip Window",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${formatClipTimestamp(clipStartMs)} – ${formatClipTimestamp(clampedClipEndMs)} (${effectiveClipSec}s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (maxStartMs > 0L) {
                                var sliderPos by remember(clipStartMs, maxStartMs) {
                                    mutableFloatStateOf(
                                        (clipStartMs.toFloat() / maxStartMs.toFloat()).coerceIn(0f, 1f)
                                    )
                                }
                                Slider(
                                    value = sliderPos,
                                    onValueChange = { fraction ->
                                        sliderPos = fraction
                                        clipStartMs = (fraction * maxStartMs).roundToLong()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("video_story_trim_slider"),
                                )
                                Text(
                                    text = "Video is ${formatClipTimestamp(totalDurationMs)} long — drag to pick your ${effectiveClipSec}s clip (max ${maxVideoStorySeconds}s).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                Text(
                                    text = "Full ${effectiveClipSec}s clip fits within the ${maxVideoStorySeconds}s story limit.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (inspectionError != null) {
                    Text(
                        text = inspectionError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 400) caption = it },
                    label = { Text("Add a caption (optional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_status_caption_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ttlOptions.forEach { (hrs, label) ->
                        FilterChip(
                            selected = durationHours == hrs,
                            onClick = { durationHours = hrs },
                            label = { Text(label) },
                        )
                    }
                    FilterChip(
                        selected = audience == "public",
                        onClick = { audience = if (audience == "public") "contacts" else "public" },
                        leadingIcon = {
                            Icon(
                                imageVector = if (audience == "public") Icons.Filled.Public else Icons.Filled.Group,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(if (audience == "public") "Public" else "Contacts") },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (media.isVideo) {
                        onPostVideo(caption, clipStartMs, clampedClipEndMs, durationHours, audience)
                    } else {
                        onPostPhoto(caption, durationHours, audience)
                    }
                },
                enabled = !isInspecting && inspectionError == null,
                modifier = Modifier.testTag("post_photo_status_button"),
            ) {
                Text(
                    if (media.isVideo) "Post Video (${effectiveClipSec}s)"
                    else "Post (${durationHours}h)"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
