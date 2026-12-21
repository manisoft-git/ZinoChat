package com.example.ui

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DecryptedMessage
import com.example.data.VideoStoryMetadata
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private fun formatVideoTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

private fun formatVideoSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        val kb = (bytes / 1024L).coerceAtLeast(1L)
        "$kb KB"
    }
}

@Composable
fun ChatVideoTrimComposerDialog(
    uri: Uri,
    maxVideoMessageSeconds: Long,
    onInspectVideo: suspend (Uri) -> Result<VideoStoryMetadata>,
    onDismiss: () -> Unit,
    onSendVideo: (caption: String, startMs: Long, endMs: Long) -> Unit,
) {
    val maxCapSec = maxVideoMessageSeconds.coerceIn(15L, 60L)
    val maxCapMs = maxCapSec * 1000L

    var isInspecting by remember(uri) { mutableStateOf(true) }
    var inspectError by remember(uri) { mutableStateOf<String?>(null) }
    var metadata by remember(uri) { mutableStateOf<VideoStoryMetadata?>(null) }

    var startMs by remember(uri) { mutableLongStateOf(0L) }
    var clipLenSec by remember(uri) { mutableLongStateOf(maxCapSec) }
    var caption by remember(uri) { mutableStateOf("") }

    LaunchedEffect(uri) {
        isInspecting = true
        inspectError = null
        onInspectVideo(uri)
            .onSuccess { meta ->
                metadata = meta
                startMs = 0L
                val totalSec = (meta.durationMs / 1000L).coerceAtLeast(1L)
                clipLenSec = minOf(totalSec, maxCapSec)
            }
            .onFailure { err ->
                inspectError = err.localizedMessage ?: "Unable to read the selected video."
            }
        isInspecting = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Send Encrypted Video",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "AES-256-GCM zero-knowledge chunks • max ${maxCapSec}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close video composer")
                    }
                }

                when {
                    isInspecting -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Inspecting video clip…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    inspectError != null || metadata == null -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = inspectError ?: "Video could not be loaded.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onDismiss) { Text("Close") }
                        }
                    }

                    else -> {
                        val meta = metadata!!
                        val totalMs = meta.durationMs.coerceAtLeast(1000L)
                        val totalSec = (totalMs / 1000L).coerceAtLeast(1L)
                        val effectiveClipMs = minOf(totalMs, minOf(clipLenSec * 1000L, maxCapMs))
                        val maxStartMs = (totalMs - effectiveClipMs).coerceAtLeast(0L)
                        val clampedStartMs = startMs.coerceIn(0L, maxStartMs)
                        val endMs = (clampedStartMs + effectiveClipMs).coerceAtMost(totalMs)
                        val finalClipSec = ((endMs - clampedStartMs + 500L) / 1000L).coerceAtLeast(1L)

                        val thumbBmp = remember(meta.thumbnailBytes?.size) {
                            meta.thumbnailBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                        }
                        val aspect = if (meta.width > 0 && meta.height > 0) {
                            (meta.width.toFloat() / meta.height.toFloat()).coerceIn(0.85f, 1.75f)
                        } else {
                            1.5f
                        }

                        // Poster Preview Frame
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspect)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF141118)),
                        ) {
                            if (thumbBmp != null) {
                                Image(
                                    bitmap = thumbBmp.asImageBitmap(),
                                    contentDescription = "Selected video preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.35f),
                                                Color.Transparent,
                                                Color.Black.copy(alpha = 0.6f),
                                            )
                                        )
                                    )
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = Color(0xFF7CE8B2),
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "E2EE Chunked MP4",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.68f),
                                ) {
                                    Text(
                                        text = "${formatVideoTime((clampedStartMs / 1000L).toInt())} – ${formatVideoTime((endMs / 1000L).toInt())} (${finalClipSec}s)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                                val sizeStr = formatVideoSize(meta.fileSizeBytes)
                                if (sizeStr.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.62f),
                                    ) {
                                        Text(
                                            text = sizeStr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Clip Length & Trim Window Selector
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCut,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (totalMs > maxCapMs) {
                                            "Trim clip (original ${formatVideoTime(totalSec.toInt())}, max ${maxCapSec}s)"
                                        } else {
                                            "Clip window (${formatVideoTime(totalSec.toInt())} total)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }

                                val lengthChoices = remember(totalSec, maxCapSec) {
                                    buildList {
                                        if (totalSec > 10L) add(10L)
                                        if (totalSec > 15L && 15L <= maxCapSec) add(15L)
                                        if (totalSec > 30L && 30L <= maxCapSec) add(30L)
                                        val top = minOf(totalSec, maxCapSec)
                                        if (top !in this) add(top)
                                    }.sorted()
                                }
                                if (lengthChoices.size > 1) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        lengthChoices.forEach { sec ->
                                            FilterChip(
                                                selected = clipLenSec == sec,
                                                onClick = {
                                                    clipLenSec = sec
                                                    val newMaxStart = (totalMs - sec * 1000L).coerceAtLeast(0L)
                                                    if (startMs > newMaxStart) startMs = newMaxStart
                                                },
                                                label = {
                                                    Text(if (sec == minOf(totalSec, maxCapSec) && totalSec <= maxCapSec) "Full (${sec}s)" else "${sec}s")
                                                },
                                            )
                                        }
                                    }
                                }

                                if (maxStartMs > 0L) {
                                    Column {
                                        Text(
                                            text = "Start offset: ${formatVideoTime((clampedStartMs / 1000L).toInt())}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Slider(
                                            value = clampedStartMs.toFloat(),
                                            onValueChange = { startMs = it.toLong().coerceIn(0L, maxStartMs) },
                                            valueRange = 0f..maxStartMs.toFloat(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("chat_video_trim_slider"),
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = caption,
                            onValueChange = { caption = it.take(400) },
                            label = { Text("Encrypted caption (optional)") },
                            placeholder = { Text("Add a caption…") },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_video_caption_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Cancel")
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSendVideo(caption.trim(), clampedStartMs, endMs)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("send_chat_video_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Send Video (${finalClipSec}s)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EncryptedVideoMessageCard(
    message: DecryptedMessage,
    isOutgoing: Boolean,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbBytes = message.decryptedMediaBytes
    val thumbBitmap = remember(message.id, thumbBytes?.size) {
        thumbBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }
    val aspect = if (message.mediaWidth > 0 && message.mediaHeight > 0) {
        (message.mediaWidth.toFloat() / message.mediaHeight.toFloat()).coerceIn(0.68f, 1.75f)
    } else {
        1.35f
    }
    val durationLabel = formatVideoTime(message.mediaDurationSec.coerceAtLeast(1))
    val sizeLabel = formatVideoSize(message.mediaSizeBytes)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1F1629), Color(0xFF110D17))
                )
            )
            .clickable(onClick = onPlayClick)
            .testTag("chat_video_card_${message.id}"),
    ) {
        if (thumbBitmap != null) {
            Image(
                bitmap = thumbBitmap.asImageBitmap(),
                contentDescription = message.plaintext.ifBlank { "Encrypted video message, $durationLabel" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Legibility scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.14f),
                            Color.Black.copy(alpha = 0.62f),
                        )
                    )
                )
        )

        // Top-left E2EE badge
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.56f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = Color(0xFF7CE8B2),
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = "E2EE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Centered Play Circle (>= 48.dp touch visual)
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.62f),
            modifier = Modifier
                .size(56.dp)
                .align(Alignment.Center),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play encrypted video",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        // Bottom duration & size pills
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.68f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = null,
                        tint = if (isOutgoing) Color(0xFFFFB2D9) else Color(0xFF93C5FD),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (sizeLabel.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.62f),
                ) {
                    Text(
                        text = sizeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun EncryptedVideoPlayerDialog(
    message: DecryptedMessage,
    onResolveVideoFile: suspend (DecryptedMessage) -> File?,
    onSaveVideoFile: (File, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var retryCounter by remember(message.id) { mutableIntStateOf(0) }
    var isDecrypting by remember(message.id) { mutableStateOf(true) }
    var videoFile by remember(message.id) { mutableStateOf<File?>(null) }
    var loadFailed by remember(message.id) { mutableStateOf(false) }

    var isPlaying by remember(message.id) { mutableStateOf(true) }
    var isMuted by remember(message.id) { mutableStateOf(false) }
    var videoReady by remember(message.id) { mutableStateOf(false) }
    var durationMs by remember(message.id) {
        mutableLongStateOf((message.mediaDurationSec.coerceAtLeast(1) * 1000L))
    }
    var positionMs by remember(message.id) { mutableLongStateOf(0L) }
    var isScrubbing by remember(message.id) { mutableStateOf(false) }
    var scrubFraction by remember(message.id) { mutableFloatStateOf(0f) }

    var videoViewRef by remember(message.id) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(message.id) { mutableStateOf<MediaPlayer?>(null) }

    val thumbBytes = message.decryptedMediaBytes
    val posterBitmap = remember(message.id, thumbBytes?.size) {
        thumbBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }

    LaunchedEffect(message.id, retryCounter) {
        isDecrypting = true
        loadFailed = false
        videoReady = false
        val resolved = onResolveVideoFile(message)
        if (resolved != null && resolved.exists() && resolved.length() > 0L) {
            videoFile = resolved
        } else {
            loadFailed = true
        }
        isDecrypting = false
    }

    // Apply mute changes live to MediaPlayer
    LaunchedEffect(isMuted, mediaPlayerRef) {
        runCatching {
            val vol = if (isMuted) 0f else 1f
            mediaPlayerRef?.setVolume(vol, vol)
        }
    }

    // Poll playback progress while playing
    LaunchedEffect(videoReady, isPlaying, isScrubbing) {
        while (videoReady && isPlaying && !isScrubbing) {
            val vv = videoViewRef
            if (vv != null) {
                runCatching {
                    val cur = vv.currentPosition.toLong().coerceAtLeast(0L)
                    val dur = vv.duration.toLong()
                    if (dur > 0L) durationMs = dur
                    positionMs = cur.coerceAtMost(durationMs)
                }
            }
            delay(200L)
        }
    }

    DisposableEffect(message.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            // Video Surface
            val readyFile = videoFile
            if (readyFile != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            val vv = videoViewRef ?: return@clickable
                            if (isPlaying) {
                                runCatching { vv.pause() }
                                isPlaying = false
                            } else {
                                runCatching { vv.start() }
                                isPlaying = true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef = mp
                                    mp.isLooping = true
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    val d = mp.duration.toLong()
                                    if (d > 0L) durationMs = d
                                    videoReady = true
                                    if (isPlaying) start()
                                }
                                setOnErrorListener { _, _, _ ->
                                    loadFailed = true
                                    true
                                }
                                setVideoURI(Uri.fromFile(readyFile))
                                videoViewRef = this
                            }
                        },
                        update = { vv ->
                            videoViewRef = vv
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Poster frame underneath while decrypting/buffering so there is zero black flash
            if (!videoReady && posterBitmap != null) {
                Image(
                    bitmap = posterBitmap.asImageBitmap(),
                    contentDescription = "Video thumbnail",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Decrypting or Error overlay
            when {
                isDecrypting -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = Color(0xFF7CE8B2))
                            Text(
                                text = "Decrypting E2EE video…",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (message.mediaChunkCount > 0) {
                                Text(
                                    text = "${message.mediaChunkCount} AES-256-GCM chunks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.75f),
                                )
                            }
                        }
                    }
                }

                loadFailed -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Black.copy(alpha = 0.80f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Could not decrypt or play this video",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = { retryCounter++ },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }

                videoReady && !isPlaying -> {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(64.dp)
                            .align(Alignment.Center)
                            .clickable {
                                runCatching { videoViewRef?.start() }
                                isPlaying = true
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Resume video",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                }
            }

            // Top Action Bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("chat_video_close_button"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close video player", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.senderName.ifBlank { "Encrypted Video" },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Color(0xFF7CE8B2),
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "End-to-end encrypted video",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                    }
                }
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier.testTag("chat_video_mute_button"),
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute video" else "Mute video",
                        tint = Color.White,
                    )
                }
                if (readyFile != null) {
                    IconButton(
                        onClick = {
                            val suggested = message.mediaFileName.ifBlank { "elzi_video_${message.mediaDurationSec}s.mp4" }
                            onSaveVideoFile(readyFile, suggested)
                        },
                        modifier = Modifier.testTag("chat_video_save_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Save decrypted video to device",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Bottom Caption + Playback Controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (message.plaintext.isNotBlank()) {
                    Text(
                        text = message.plaintext,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (videoReady) {
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    val displayFraction = if (isScrubbing) {
                        scrubFraction
                    } else {
                        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    }
                    val shownPosMs = if (isScrubbing) {
                        (scrubFraction * safeDuration).toLong()
                    } else {
                        positionMs
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                val vv = videoViewRef ?: return@IconButton
                                if (isPlaying) {
                                    runCatching { vv.pause() }
                                    isPlaying = false
                                } else {
                                    runCatching { vv.start() }
                                    isPlaying = true
                                }
                            },
                            modifier = Modifier.testTag("chat_video_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause video" else "Play video",
                                tint = Color.White,
                            )
                        }

                        Text(
                            text = formatVideoTime((shownPosMs / 1000L).toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )

                        Slider(
                            value = displayFraction,
                            onValueChange = { frac ->
                                isScrubbing = true
                                scrubFraction = frac.coerceIn(0f, 1f)
                            },
                            onValueChangeFinished = {
                                val targetMs = (scrubFraction * safeDuration).toInt()
                                runCatching { videoViewRef?.seekTo(targetMs) }
                                positionMs = targetMs.toLong()
                                isScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color(0xFF7CE8B2),
                                inactiveTrackColor = Color.White.copy(alpha = 0.30f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .testTag("chat_video_seek_slider"),
                        )

                        Text(
                            text = formatVideoTime((safeDuration / 1000L).toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }
    }
}
