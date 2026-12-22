package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.CallLiveState
import com.example.data.CallSession
import com.example.data.CallVideoCodec
import com.example.ui.theme.CallLiveGreen
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import kotlin.math.abs

private val QuickCallReactions = listOf("❤️", "😂", "👍", "🔥", "👏")

@Composable
fun ActiveCallOverlay(
    call: CallSession,
    currentUserId: String,
    callLiveState: CallLiveState,
    localAudioLevel: Float,
    remoteAudioLevel: Float,
    micHardwareActive: Boolean,
    remoteVideoBitmap: Bitmap?,
    dataSaverEnabled: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onEnd: (durationSec: Int, wasConnected: Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onUpgradeToVideo: () -> Unit,
    onMinimize: () -> Unit,
    onSendReaction: (String) -> Unit,
    onMicPermissionGranted: () -> Unit,
    onLocalVideoFrameCaptured: (ByteArray) -> Unit,
) {
    val context = LocalContext.current
    val onlineGreen = CallLiveGreen
    val isIncoming = call.calleeUid == currentUserId
    val isVideoCall = call.callType == "video"
    val isConnected = call.status == "connected"
    val peerName = if (isIncoming) call.callerName else call.calleeName
    val peerUid = if (isIncoming) call.callerUid else call.calleeUid

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var visibleReaction by remember { mutableStateOf<String?>(null) }

    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micNow = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        val camNow = results[Manifest.permission.CAMERA]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
        hasMicPermission = micNow
        hasCameraPermission = camNow
        if (micNow) {
            onMicPermissionGranted()
        }
    }

    // Request required call permissions on start or mid-call video upgrade
    LaunchedEffect(call.id, call.callType) {
        val needed = buildList {
            if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
            if (isVideoCall && !hasCameraPermission) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) {
            callPermissionsLauncher.launch(needed.toTypedArray())
        } else if (hasMicPermission) {
            onMicPermissionGranted()
        }
    }

    // Briefly display incoming or sent floating emoji reaction
    LaunchedEffect(callLiveState.latestReactionId) {
        val emoji = callLiveState.latestReaction
        if (!emoji.isNullOrBlank() && callLiveState.latestReactionId > 0L) {
            visibleReaction = emoji
            delay(2200L)
            visibleReaction = null
        }
    }

    val combinedVoiceLevel = maxOf(localAudioLevel, remoteAudioLevel).coerceIn(0f, 1f)
    val animatedAuraScale by animateFloatAsState(
        targetValue = 1f + (combinedVoiceLevel * 0.28f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "call_aura_scale",
    )

    val currentView = LocalView.current
    DisposableEffect(currentView) {
        val prevKeepScreenOn = currentView.keepScreenOn
        currentView.keepScreenOn = true
        onDispose {
            currentView.keepScreenOn = prevKeepScreenOn
        }
    }

    Dialog(
        onDismissRequest = {
            if (isConnected || !isIncoming) {
                onMinimize()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF3A0B24), Color(0xFF1A0614), Color(0xFF2B0A22))
                    )
                )
        ) {
            // Layer 1: Full-screen Remote E2EE Video Canvas when in Video Call
            val safeRemoteBitmap = remoteVideoBitmap?.takeIf { !it.isRecycled }
            if (isVideoCall && isConnected && safeRemoteBitmap != null && callLiveState.peerCameraOn) {
                Image(
                    bitmap = safeRemoteBitmap.asImageBitmap(),
                    contentDescription = "Live encrypted video from $peerName",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("remote_call_video_surface"),
                )
                // Top and bottom subtle scrims so controls and badges stay crystal legible
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.52f),
                                0.25f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.74f),
                            )
                        )
                )
            }

            // Layer 2: Foreground Call Layout
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top Bar: Minimize + E2EE Safety Code + Live Stream Badge
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier.testTag("call_minimize_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Minimize call",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        Surface(
                            onClick = { showSafetyDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.34f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.testTag("call_safety_code_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = Color(0xFFFF8BC2),
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "E2EE • ${callLiveState.safetyCode.ifBlank { "AES-256" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        // Compact stream indicator or mic retry
                        if (!hasMicPermission) {
                            Surface(
                                onClick = {
                                    callPermissionsLauncher.launch(
                                        if (isVideoCall) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                                        else arrayOf(Manifest.permission.RECORD_AUDIO)
                                    )
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = ErrorRed.copy(alpha = 0.88f),
                                modifier = Modifier.testTag("call_grant_mic_pill"),
                            ) {
                                Text(
                                    text = "Grant Mic",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        } else {
                            val qualityColor = when {
                                !isConnected -> Color(0xFFFF8BC2)
                                callLiveState.networkQuality == "WEAK" -> Color(0xFFFF6B6B)
                                callLiveState.networkQuality == "GOOD" -> Color(0xFFF59E0B)
                                else -> onlineGreen
                            }
                            val qualityLabel = when {
                                !isConnected -> if (isVideoCall) "VIDEO" else "VOICE"
                                callLiveState.rxPackets == 0 -> "SYNC"
                                callLiveState.networkQuality == "WEAK" -> "ADAPTING"
                                callLiveState.networkQuality == "GOOD" -> "GOOD"
                                else -> "HD"
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.36f),
                                border = BorderStroke(1.dp, qualityColor.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("call_quality_pill"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (isConnected) {
                                        Icon(
                                            imageVector = Icons.Filled.SignalCellularAlt,
                                            contentDescription = "Call signal quality $qualityLabel",
                                            tint = qualityColor,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (micHardwareActive) onlineGreen else Color(0xFFFF8BC2))
                                        )
                                    }
                                    Text(
                                        text = qualityLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    // Caller Identity Header (Compact when remote video is visible, Hero when voice or waiting for video)
                    val showingRemoteVideo = isVideoCall && isConnected && remoteVideoBitmap != null && callLiveState.peerCameraOn
                    if (showingRemoteVideo) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.38f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = peerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Connected • ${formatDuration(callLiveState.elapsedSec)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFF9ECE),
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.height(26.dp))
                        // Voice-Reactive Luminous Concentric Aura Halo
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(182.dp)
                                    .scale(animatedAuraScale)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF5BA3).copy(alpha = 0.14f + (combinedVoiceLevel * 0.14f)))
                            )
                            Box(
                                modifier = Modifier
                                    .size(146.dp)
                                    .scale(1f + (combinedVoiceLevel * 0.16f))
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF5BA3).copy(alpha = 0.24f))
                            )
                            MonogramAvatar(
                                name = peerName,
                                colorIndex = abs(peerUid.hashCode()) % 8,
                                size = 112.dp,
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = peerName,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when {
                                isConnected -> buildString {
                                    append("Connected • ${formatDuration(callLiveState.elapsedSec)}")
                                    if (isVideoCall && !callLiveState.peerCameraOn) append(" • Peer camera off")
                                    else if (isVideoCall && remoteVideoBitmap == null) append(" • Linking video…")
                                }
                                isIncoming -> "Incoming Elzi ${if (isVideoCall) "video" else "voice"} call…"
                                else -> "Ringing…"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFFFF9ECE),
                            textAlign = TextAlign.Center,
                        )
                    }

                    // Live Peer Status Pills
                    if (isConnected) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (callLiveState.peerMuted) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ErrorRed.copy(alpha = 0.28f),
                                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.55f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Filled.MicOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        Text("Peer muted", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                            }
                            if (callLiveState.isMuted) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Black.copy(alpha = 0.42f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                ) {
                                    Text(
                                        text = "You are muted",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            if (callLiveState.txPackets > 0 || callLiveState.rxPackets > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Black.copy(alpha = 0.32f),
                                ) {
                                    Text(
                                        text = "TX ${callLiveState.txPackets} • RX ${callLiveState.rxPackets}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Section: Quick Live Reactions + Call Action Dock
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Quick E2EE In-Call Reactions Strip (when connected)
                    if (isConnected) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.36f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                QuickCallReactions.forEach { emoji ->
                                    IconButton(
                                        onClick = { onSendReaction(emoji) },
                                        modifier = Modifier.testTag("call_react_$emoji"),
                                    ) {
                                        Text(text = emoji, fontSize = 20.sp)
                                    }
                                }
                            }
                        }
                    }

                    if (isIncoming && call.status == "ringing") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    onClick = onDecline,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .testTag("call_decline_button"),
                                    shape = CircleShape,
                                    color = ErrorRed,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.CallEnd,
                                            contentDescription = "Decline call",
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Decline", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    onClick = onAccept,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .testTag("call_accept_button"),
                                    shape = CircleShape,
                                    color = onlineGreen,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            if (isVideoCall) Icons.Filled.Videocam else Icons.Filled.Call,
                                            contentDescription = "Accept call",
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Accept", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(30.dp),
                            color = Color.Black.copy(alpha = 0.48f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Mute
                                CallDockAction(
                                    icon = if (callLiveState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    label = if (callLiveState.isMuted) "Unmute" else "Mute",
                                    active = callLiveState.isMuted,
                                    activeColor = ErrorRed,
                                    testTag = "call_mute_button",
                                    onClick = onToggleMute,
                                )

                                // Speaker / Earpiece
                                CallDockAction(
                                    icon = if (callLiveState.isSpeakerOn) Icons.Filled.VolumeUp else Icons.Filled.Hearing,
                                    label = if (callLiveState.isSpeakerOn) "Speaker" else "Earpiece",
                                    active = callLiveState.isSpeakerOn,
                                    activeColor = Color(0xFFFF4D97),
                                    testTag = "call_speaker_button",
                                    onClick = onToggleSpeaker,
                                )

                                // Video toggle OR 1-tap Upgrade Voice -> Video
                                if (isVideoCall) {
                                    CallDockAction(
                                        icon = if (callLiveState.isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                        label = if (callLiveState.isCameraOn) "Cam On" else "Cam Off",
                                        active = !callLiveState.isCameraOn,
                                        activeColor = ErrorRed,
                                        testTag = "call_camera_button",
                                        onClick = {
                                            if (!hasCameraPermission) {
                                                callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                            } else {
                                                onToggleCamera()
                                            }
                                        },
                                    )
                                    CallDockAction(
                                        icon = Icons.Filled.Cameraswitch,
                                        label = "Flip",
                                        active = false,
                                        activeColor = Color(0xFFFF4D97),
                                        testTag = "call_flip_camera_button",
                                        onClick = onFlipCamera,
                                    )
                                } else if (isConnected) {
                                    CallDockAction(
                                        icon = Icons.Filled.Videocam,
                                        label = "Video",
                                        active = false,
                                        activeColor = Color(0xFFFF4D97),
                                        testTag = "call_upgrade_video_button",
                                        onClick = {
                                            if (!hasCameraPermission) {
                                                callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                            }
                                            onUpgradeToVideo()
                                        },
                                    )
                                }

                                // End Call
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Surface(
                                        onClick = { onEnd(callLiveState.elapsedSec, isConnected) },
                                        modifier = Modifier
                                            .size(58.dp)
                                            .testTag("call_end_button"),
                                        shape = CircleShape,
                                        color = ErrorRed,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Filled.CallEnd,
                                                contentDescription = "End call",
                                                tint = Color.White,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("End", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }
                }
            }

            // Layer 3: Local CameraX Picture-in-Picture Card (for Video Calls)
            if (isVideoCall) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF210A1A),
                    border = BorderStroke(1.5.dp, Color(0xFFFF7EB6).copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 68.dp, end = 16.dp)
                        .size(width = 112.dp, height = 156.dp)
                        .shadow(12.dp, RoundedCornerShape(20.dp))
                        .testTag("local_call_pip_preview"),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (hasCameraPermission && callLiveState.isCameraOn) {
                            CallCameraPreview(
                                isFrontCamera = callLiveState.isFrontCamera,
                                isStreamingEnabled = isConnected,
                                dataSaverEnabled = dataSaverEnabled || callLiveState.adaptiveDataSaver,
                                onFrameEncoded = onLocalVideoFrameCaptured,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable {
                                        if (!hasCameraPermission) {
                                            callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                        } else {
                                            onToggleCamera()
                                        }
                                    }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VideocamOff,
                                    contentDescription = "Camera disabled",
                                    tint = Color(0xFFFF8BC2),
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (!hasCameraPermission) "Tap for Camera" else "Camera Off",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        // Subtle "You" label at bottom of PiP
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp),
                        ) {
                            Text(
                                text = "You",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            // Layer 4: Live Floating Reaction Burst
            AnimatedVisibility(
                visible = visibleReaction != null,
                enter = fadeIn() + scaleIn(initialScale = 0.4f),
                exit = fadeOut() + scaleOut(targetScale = 1.4f),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Color(0xFFFF8BC2).copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = visibleReaction.orEmpty(),
                        fontSize = 56.sp,
                        modifier = Modifier.padding(22.dp),
                    )
                }
            }
        }
    }

    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text("End-to-End Encrypted Call") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Every voice packet and video frame in this call is encrypted with AES-256-GCM using a session key derived exclusively for you and $peerName.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("Call Safety Code", style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = callLiveState.safetyCode,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showSafetyDialog = false }) {
                    Text("Verified")
                }
            },
        )
    }
}

@Composable
private fun CallDockAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) activeColor else Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .size(50.dp)
                .testTag(testTag),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.88f),
            maxLines = 1,
        )
    }
}

/**
 * Live CameraX preview + background ImageAnalysis encoder for E2EE real-time video calls.
 */
@Composable
fun CallCameraPreview(
    isFrontCamera: Boolean,
    isStreamingEnabled: Boolean,
    dataSaverEnabled: Boolean,
    onFrameEncoded: (ByteArray) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var cameraError by remember { mutableStateOf(false) }
    val latestStreamingEnabled by rememberUpdatedState(isStreamingEnabled)
    val latestDataSaverEnabled by rememberUpdatedState(dataSaverEnabled)
    val latestOnFrameEncoded by rememberUpdatedState(onFrameEncoded)

    DisposableEffect(lifecycleOwner, isFrontCamera) {
        val executor = Executors.newSingleThreadExecutor()
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null
        var disposed = false

        val listener = Runnable {
            if (disposed || executor.isShutdown) return@Runnable
            try {
                val provider = cameraProviderFuture.get()
                if (disposed || executor.isShutdown) return@Runnable
                boundProvider = provider
                val requestedSelector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val resolvedSelector = when {
                    runCatching { provider.hasCamera(requestedSelector) }.getOrDefault(false) -> requestedSelector
                    runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false) -> CameraSelector.DEFAULT_BACK_CAMERA
                    runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        cameraError = true
                        return@Runnable
                    }
                }
                val isUsingFront = resolvedSelector == CameraSelector.DEFAULT_FRONT_CAMERA

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { imageAnalysis ->
                        var lastAnalyzedMs = 0L
                        imageAnalysis.setAnalyzer(executor) { imageProxy ->
                            try {
                                if (!disposed && latestStreamingEnabled) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastAnalyzedMs >= 260L) {
                                        lastAnalyzedMs = now
                                        val encoded = CallVideoCodec.encodeImageProxyToJpeg(
                                            image = imageProxy,
                                            mirrorHorizontally = isUsingFront,
                                            dataSaver = latestDataSaverEnabled,
                                        )
                                        if (encoded != null && !disposed) {
                                            latestOnFrameEncoded(encoded)
                                        }
                                    }
                                }
                            } catch (_: Throwable) {
                                // Skip single bad camera frame without terminating the call
                            } finally {
                                runCatching { imageProxy.close() }
                            }
                        }
                    }

                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, resolvedSelector, preview, analysis)
                cameraError = false
            } catch (_: Throwable) {
                cameraError = true
            }
        }

        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            runCatching { boundProvider?.unbindAll() }
            runCatching { executor.shutdownNow() }
        }
    }

    if (cameraError) {
        Box(
            modifier = modifier.background(Color(0xFF2B0E22)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Camera\nunavailable",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
        }
    } else {
        AndroidView(
            factory = { previewView },
            modifier = modifier,
        )
    }
}

/**
 * Floating minimized call bar shown across Elzi while a voice/video call continues live in the background.
 */
@Composable
fun MinimizedCallFloatingBar(
    call: CallSession,
    currentUserId: String,
    callLiveState: CallLiveState,
    onExpand: () -> Unit,
    onToggleMute: () -> Unit,
    onEnd: (durationSec: Int, wasConnected: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val onlineGreen = CallLiveGreen
    val isIncoming = call.calleeUid == currentUserId
    val peerName = if (isIncoming) call.callerName else call.calleeName
    val isConnected = call.status == "connected"

    Surface(
        onClick = onExpand,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF3E0D2A),
        border = BorderStroke(1.dp, Color(0xFFFF6EB0).copy(alpha = 0.7f)),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("minimized_call_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF56103A), Color(0xFF2B0A22))
                    )
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(onlineGreen.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                    contentDescription = null,
                    tint = onlineGreen,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isConnected) {
                        "E2EE ${if (call.callType == "video") "Video" else "Voice"} • ${formatDuration(callLiveState.elapsedSec)} • Tap to return"
                    } else {
                        "Ringing… Tap to return"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFA8D2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("minimized_call_mute_button"),
            ) {
                Icon(
                    imageVector = if (callLiveState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    contentDescription = if (callLiveState.isMuted) "Unmute call" else "Mute call",
                    tint = if (callLiveState.isMuted) ErrorRed else Color.White,
                )
            }
            IconButton(
                onClick = { onEnd(callLiveState.elapsedSec, isConnected) },
                modifier = Modifier.testTag("minimized_call_end_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = "End call",
                    tint = ErrorRed,
                )
            }
        }
    }
}
