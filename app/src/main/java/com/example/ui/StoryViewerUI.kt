package com.example.ui

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.util.Base64
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AuthorStoryReel
import com.example.data.DirectoryProfile
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.StatusUpdate
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalElziColors
import kotlinx.coroutines.delay
import java.io.File

val StoryQuickReactions = listOf("❤️", "🔥", "😂", "😮", "👏", "🥹")

fun formatStoryTimeRemaining(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diffMs = (expiresAtMs - nowMs).coerceAtLeast(0L)
    val totalMinutes = diffMs / 60_000L
    return when {
        totalMinutes >= 60L -> "${totalMinutes / 60L}h left"
        totalMinutes >= 1L -> "${totalMinutes}m left"
        else -> "Expiring"
    }
}

@Composable
fun storyTextStyleFor(fontStyle: String, base: TextStyle): TextStyle = when (fontStyle) {
    "bold" -> base.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp)
    "mono" -> base.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Medium)
    "serif" -> base.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
    else -> base.copy(fontWeight = FontWeight.SemiBold)
}

/**
 * WhatsApp/Instagram-grade segmented ring around an author's avatar.
 * Renders one arc per active story: vibrant gradient for unviewed segments, sapphire for Official,
 * and subtle muted outline for already-viewed segments.
 */
@Composable
fun SegmentedStoryRing(
    name: String,
    colorIndex: Int,
    stories: List<StatusUpdate>,
    currentUserId: String,
    isOfficial: Boolean = false,
    ringSize: Dp = 58.dp,
    avatarSize: Dp = 46.dp,
    modifier: Modifier = Modifier,
) {
    val elziColors = LocalElziColors.current
    val mutedColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val officialStart = Color(0xFF0EA5E9)
    val officialEnd = Color(0xFF2563EB)

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 2.8.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            if (stories.isEmpty()) {
                drawArc(
                    color = mutedColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2.dp.toPx()),
                )
                return@Canvas
            }

            val count = stories.size.coerceAtMost(12)
            val gapDegrees = if (count == 1) 0f else 8f
            val sweepPerSegment = (360f - gapDegrees * count) / count
            val activeBrush = if (isOfficial) {
                Brush.sweepGradient(listOf(officialStart, officialEnd, officialStart))
            } else {
                Brush.sweepGradient(
                    listOf(
                        elziColors.storyRingStart,
                        elziColors.storyRingMid,
                        elziColors.storyRingEnd,
                        elziColors.storyRingStart,
                    )
                )
            }

            for (i in 0 until count) {
                val st = stories[i]
                val isOwn = st.userId == currentUserId
                val isUnviewed = isOwn || (currentUserId !in st.viewerUids)
                val startAngle = -90f + i * (sweepPerSegment + gapDegrees)
                if (isUnviewed) {
                    drawArc(
                        brush = activeBrush,
                        startAngle = startAngle,
                        sweepAngle = sweepPerSegment,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                } else {
                    drawArc(
                        color = mutedColor,
                        startAngle = startAngle,
                        sweepAngle = sweepPerSegment,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }

        MonogramAvatar(
            name = name,
            colorIndex = colorIndex,
            size = avatarSize,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryReelViewerDialog(
    reel: AuthorStoryReel,
    initialStoryIndex: Int = 0,
    currentUserId: String,
    knownProfiles: List<DirectoryProfile>,
    onResolveVideoFile: suspend (StatusUpdate) -> File? = { null },
    onMarkViewed: (StatusUpdate) -> Unit,
    onToggleReaction: (StatusUpdate, String) -> Unit,
    onReplyToStory: (StatusUpdate, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val stories = reel.stories
    if (stories.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var currentIndex by remember(reel.userId) {
        mutableIntStateOf(initialStoryIndex.coerceIn(0, stories.lastIndex))
    }
    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val activeStory = stories[safeIndex]
    val isOwnStory = activeStory.userId == currentUserId
    val isOfficial = activeStory.authorName == OFFICIAL_ADMIN_SENDER
    val isVideoStory = activeStory.statusType == "video"

    var progress by remember(activeStory.id) { mutableFloatStateOf(0f) }
    var isHoldPaused by remember { mutableStateOf(false) }
    var isVideoMuted by remember { mutableStateOf(false) }
    var replyText by remember(activeStory.id) { mutableStateOf("") }
    var isReplyFocused by remember { mutableStateOf(false) }
    var showViewersSheet by remember(activeStory.id) { mutableStateOf(false) }
    var recentReactionFlash by remember(activeStory.id) { mutableStateOf<String?>(null) }

    var resolvedVideoFile by remember(activeStory.id) { mutableStateOf<File?>(null) }
    var isLoadingVideo by remember(activeStory.id) { mutableStateOf(isVideoStory) }
    var videoLoadFailed by remember(activeStory.id) { mutableStateOf(false) }
    var videoViewRef by remember(activeStory.id) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(activeStory.id) { mutableStateOf<MediaPlayer?>(null) }

    val isPaused = isHoldPaused || isReplyFocused || replyText.isNotEmpty() || showViewersSheet

    fun advanceOrDismiss() {
        if (safeIndex < stories.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            onDismiss()
        }
    }

    // Mark active story as viewed whenever user lands on it
    LaunchedEffect(activeStory.id) {
        if (!isOwnStory && currentUserId !in activeStory.viewerUids) {
            onMarkViewed(activeStory)
        }
    }

    // Load & cache chunked MP4 video story locally for smooth native playback
    LaunchedEffect(activeStory.id, isVideoStory) {
        if (isVideoStory) {
            isLoadingVideo = true
            videoLoadFailed = false
            val file = onResolveVideoFile(activeStory)
            resolvedVideoFile = file
            isLoadingVideo = false
            videoLoadFailed = (file == null)
        } else {
            resolvedVideoFile = null
            isLoadingVideo = false
            videoLoadFailed = false
        }
    }

    // Apply mute / unmute live to MediaPlayer
    LaunchedEffect(isVideoMuted, mediaPlayerRef) {
        val vol = if (isVideoMuted) 0f else 1f
        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
    }

    // Pause / resume VideoView cleanly on hold, reply, or viewers sheet
    LaunchedEffect(isPaused, videoViewRef, resolvedVideoFile) {
        val vv = videoViewRef ?: return@LaunchedEffect
        if (resolvedVideoFile == null) return@LaunchedEffect
        runCatching {
            if (isPaused) {
                if (vv.isPlaying) vv.pause()
            } else {
                if (!vv.isPlaying) vv.start()
            }
        }
    }

    DisposableEffect(activeStory.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
            mediaPlayerRef = null
        }
    }

    // Clear reaction burst animation
    LaunchedEffect(recentReactionFlash) {
        if (recentReactionFlash != null) {
            delay(850L)
            recentReactionFlash = null
        }
    }

    // Smooth auto-advance timer: synced to real video position for video stories, 6s timer for text/photo
    LaunchedEffect(activeStory.id, isPaused, isVideoStory, resolvedVideoFile, videoLoadFailed) {
        if (isVideoStory && !videoLoadFailed) {
            while (true) {
                val vv = videoViewRef
                if (vv != null && resolvedVideoFile != null && !isPaused) {
                    val dur = runCatching { vv.duration }.getOrDefault(0)
                    val pos = runCatching { vv.currentPosition }.getOrDefault(0)
                    if (dur > 0) {
                        progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    }
                }
                delay(70L)
            }
        } else {
            val totalTicks = 60
            while (progress < 1f) {
                if (isPaused) {
                    delay(120L)
                } else {
                    delay(100L)
                    progress = (progress + 1f / totalTicks).coerceAtMost(1f)
                }
            }
            advanceOrDismiss()
        }
    }

    val bgColor = AvatarPalette[activeStory.bgColorIndex.toInt().coerceIn(0, AvatarPalette.lastIndex)]
    val decodedBitmap = remember(activeStory.imageBase64) {
        val raw = activeStory.imageBase64
        if (!raw.isNullOrBlank()) {
            runCatching {
                val bytes = Base64.decode(raw, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        } else null
    }

    val myReaction = activeStory.reactions?.get(currentUserId)
    val reactionCounts = activeStory.reactionCounts

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (decodedBitmap != null) {
                        Brush.verticalGradient(listOf(Color.Black, Color(0xFF0A0A0F)))
                    } else if (isOfficial) {
                        Brush.linearGradient(listOf(Color(0xFF071B3B), Color(0xFF1D4ED8), Color(0xFF0284C7)))
                    } else {
                        Brush.linearGradient(
                            listOf(
                                bgColor,
                                bgColor.copy(alpha = 0.78f),
                                Color(0xFF140A16),
                            )
                        )
                    }
                )
                .pointerInput(activeStory.id, stories.size) {
                    detectTapGestures(
                        onPress = {
                            isHoldPaused = true
                            tryAwaitRelease()
                            isHoldPaused = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.32f) {
                                if (safeIndex > 0) {
                                    currentIndex = safeIndex - 1
                                } else {
                                    progress = 0f
                                }
                            } else {
                                if (safeIndex < stories.lastIndex) {
                                    currentIndex = safeIndex + 1
                                } else {
                                    onDismiss()
                                }
                            }
                        },
                    )
                }
                .testTag("story_viewer_surface"),
        ) {
            // Story Body (Video, Photo, or Styled Text)
            if (isVideoStory) {
                // Instant poster thumbnail beneath VideoView prevents black flash while chunks stream
                if (decodedBitmap != null) {
                    Image(
                        bitmap = decodedBitmap.asImageBitmap(),
                        contentDescription = activeStory.text.ifBlank { "Video story thumbnail" },
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
                val videoFile = resolvedVideoFile
                if (videoFile != null) {
                    AndroidView(
                        factory = { ctx ->
                            val container = FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                            val vv = VideoView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    Gravity.CENTER,
                                )
                                setVideoPath(videoFile.absolutePath)
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef = mp
                                    mp.isLooping = false
                                    val vol = if (isVideoMuted) 0f else 1f
                                    runCatching { mp.setVolume(vol, vol) }
                                    if (!isPaused) {
                                        start()
                                    }
                                }
                                setOnCompletionListener {
                                    progress = 1f
                                    advanceOrDismiss()
                                }
                                setOnErrorListener { _, _, _ ->
                                    videoLoadFailed = true
                                    true
                                }
                            }
                            videoViewRef = vv
                            container.addView(vv)
                            container
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("story_video_player"),
                    )
                }
                if (isLoadingVideo) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Loading video…",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                } else if (videoLoadFailed) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        Text(
                            text = "Video preview unavailable",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            } else if (decodedBitmap != null) {
                Image(
                    bitmap = decodedBitmap.asImageBitmap(),
                    contentDescription = activeStory.text.ifBlank { "Status photo" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    text = activeStory.text,
                    style = storyTextStyleFor(
                        fontStyle = activeStory.effectiveFontStyle,
                        base = MaterialTheme.typography.headlineMedium,
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp, vertical = 48.dp),
                )
            }

            // Floating reaction burst feedback
            val flash = recentReactionFlash
            if (flash != null) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Text(
                        text = flash,
                        fontSize = 54.sp,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }

            // Top Multi-Segment Progress Bars & Author Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    stories.forEachIndexed { idx, _ ->
                        val segProgress = when {
                            idx < safeIndex -> 1f
                            idx == safeIndex -> progress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { segProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(3.2.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.30f),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonogramAvatar(
                        name = activeStory.authorName,
                        colorIndex = activeStory.authorColor.toInt(),
                        size = 40.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = activeStory.authorName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (isOfficial) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Official Mani\$oft Story",
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = formatMessageTime(activeStory.createdAtMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f),
                            )
                            Text(
                                text = "• ${formatStoryTimeRemaining(activeStory.expiresAtMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                            if (isVideoStory && activeStory.effectiveVideoDurationSec > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.22f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Videocam,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp),
                                        )
                                        Text(
                                            text = "${activeStory.effectiveVideoDurationSec}s",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            if (activeStory.effectiveAudience == "contacts") {
                                Icon(
                                    imageVector = Icons.Filled.Group,
                                    contentDescription = "Contacts only",
                                    tint = Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                            if (isPaused) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.22f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Pause,
                                            contentDescription = "Paused",
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp),
                                        )
                                        Text(
                                            text = "Paused",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isVideoStory) {
                        IconButton(
                            onClick = { isVideoMuted = !isVideoMuted },
                            modifier = Modifier.testTag("story_video_mute_button"),
                        ) {
                            Icon(
                                imageVector = if (isVideoMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isVideoMuted) "Unmute video story" else "Mute video story",
                                tint = Color.White,
                            )
                        }
                    }
                    if (isOwnStory) {
                        IconButton(
                            onClick = {
                                onDelete(activeStory.id)
                                if (stories.size <= 1) {
                                    onDismiss()
                                } else if (safeIndex >= stories.lastIndex) {
                                    currentIndex = (safeIndex - 1).coerceAtLeast(0)
                                }
                            },
                            modifier = Modifier.testTag("story_delete_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete status",
                                tint = Color.White,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("story_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close status",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Bottom Caption, Reactions & Encrypted Reply / Viewers Roster Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if ((decodedBitmap != null || isVideoStory) && activeStory.text.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = activeStory.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }

                if (isOwnStory) {
                    // Own Story: Interactive Viewers & Reactions Roster Pill
                    Surface(
                        onClick = { showViewersSheet = true },
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("story_viewers_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RemoveRedEye,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = buildString {
                                    append("Seen by ${activeStory.viewerUids.size}")
                                    if (activeStory.totalReactions > 0) {
                                        append(" • ${activeStory.totalReactions} reaction(s)")
                                    }
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                } else {
                    // Others' Story: 6-Emoji Quick Reactions Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StoryQuickReactions.forEach { emoji ->
                            val count = reactionCounts[emoji] ?: 0
                            val selected = myReaction == emoji
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                else Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        recentReactionFlash = emoji
                                        onToggleReaction(activeStory, emoji)
                                    }
                                    .testTag("story_react_$emoji"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(text = emoji, fontSize = 18.sp)
                                    if (count > 0) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Direct Encrypted Story Reply Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { if (it.length <= 500) replyText = it },
                            placeholder = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Reply privately to ${activeStory.authorName}…",
                                        color = Color.White.copy(alpha = 0.76f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(999.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.45f),
                                focusedContainerColor = Color.Black.copy(alpha = 0.38f),
                                unfocusedContainerColor = Color.Black.copy(alpha = 0.30f),
                                cursorColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("story_reply_input"),
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (replyText.isNotBlank()) MaterialTheme.colorScheme.primary
                            else Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.testTag("story_reply_send_button"),
                        ) {
                            IconButton(
                                onClick = {
                                    val clean = replyText.trim()
                                    if (clean.isNotEmpty()) {
                                        onReplyToStory(activeStory, clean)
                                        replyText = ""
                                        isReplyFocused = false
                                    }
                                },
                                enabled = replyText.isNotBlank(),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send encrypted reply",
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Own Story Viewers & Reactions Roster Bottom Sheet
    if (showViewersSheet && isOwnStory) {
        val profilesByUid = remember(knownProfiles) { knownProfiles.associateBy { it.userId } }
        val viewerEntries = remember(activeStory.viewerUids, activeStory.reactions, profilesByUid) {
            val allUids = (activeStory.viewerUids + activeStory.reactions.orEmpty().keys)
                .distinct()
                .filter { it != currentUserId }
            allUids.map { uid ->
                val profile = profilesByUid[uid]
                Triple(
                    uid,
                    profile?.displayName?.ifBlank { "Elzi Contact" } ?: "Elzi Member (${uid.take(6)})",
                    activeStory.reactions?.get(uid),
                )
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showViewersSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Story Insights",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${activeStory.effectiveDurationHours}h story • ${formatStoryTimeRemaining(activeStory.expiresAtMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "${activeStory.viewerUids.size} views • ${activeStory.totalReactions} reacts",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                if (reactionCounts.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        reactionCounts.entries.sortedByDescending { it.value }.forEach { (emoji, count) ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = "$emoji  $count",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (viewerEntries.isEmpty()) {
                    Text(
                        text = "No viewers yet. Anyone who opens your story will appear here live along with their emoji reactions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(240.dp),
                    ) {
                        items(viewerEntries, key = { it.first }) { (uid, name, emoji) ->
                            val profile = profilesByUid[uid]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MonogramAvatar(
                                    name = name,
                                    colorIndex = profile?.avatarColor?.toInt() ?: (uid.hashCode() and 7),
                                    size = 40.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = if (emoji != null) "Viewed & reacted $emoji" else "Viewed story",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (emoji != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    ) {
                                        Text(
                                            text = emoji,
                                            fontSize = 18.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
