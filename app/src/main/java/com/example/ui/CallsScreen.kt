package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CallSession
import com.example.data.DirectoryProfile
import com.example.data.UiState
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LocalElzinoColors
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    callsState: UiState<List<CallSession>>,
    directoryState: UiState<List<DirectoryProfile>>,
    currentUserId: String,
    onStartCall: (peerUid: String, peerName: String, callType: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val elzinoColors = LocalElzinoColors.current
    var showNewCallSheet by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Calls",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            when (callsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(callsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }

                is UiState.Success -> {
                    if (callsState.data.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text("No recent calls", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Tap the call button below to place a voice or video call to any Elzino contact.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(callsState.data, key = { it.id }) { call ->
                                val isOutgoing = call.callerUid == currentUserId
                                val peerUid = if (isOutgoing) call.calleeUid else call.callerUid
                                val peerName = if (isOutgoing) call.calleeName else call.callerName
                                val isMissed = call.status == "missed" || call.status == "declined"

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MonogramAvatar(
                                            name = peerName,
                                            colorIndex = abs(peerUid.hashCode()) % 8,
                                            size = 46.dp,
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = peerName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (isMissed) ErrorRed else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = when {
                                                        isMissed -> Icons.AutoMirrored.Filled.CallMissed
                                                        isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                                        else -> Icons.AutoMirrored.Filled.CallReceived
                                                    },
                                                    contentDescription = null,
                                                    tint = if (isMissed) ErrorRed else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                val durationLabel = if (call.durationSec > 0) " • ${formatDuration(call.durationSec.toInt())}" else ""
                                                Text(
                                                    text = "${call.status.replaceFirstChar { it.uppercase() }}$durationLabel • ${formatChatListTime(call.createdAtMs)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onStartCall(peerUid, peerName, call.callType) }) {
                                            Icon(
                                                imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                                contentDescription = "Call back",
                                                tint = MaterialTheme.colorScheme.primary,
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

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .size(58.dp)
                .shadow(10.dp, RoundedCornerShape(20.dp), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(elzinoColors.pinkGradientStart, elzinoColors.pinkGradientEnd)
                    )
                )
                .clickable { showNewCallSheet = true }
                .testTag("new_call_fab"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Call, contentDescription = "Start new call", tint = Color.White)
        }
    }

    if (showNewCallSheet) {
        val contacts = (directoryState as? UiState.Success)?.data
            ?.filter { it.userId != currentUserId }
            .orEmpty()
        ModalBottomSheet(
            onDismissRequest = { showNewCallSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Start Voice or Video Call", style = MaterialTheme.typography.titleLarge)
                if (contacts.isEmpty()) {
                    Text(
                        text = "No contacts yet. Add a contact from Chats to place a call.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    contacts.forEach { peer ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MonogramAvatar(
                                    name = peer.displayName,
                                    colorIndex = peer.avatarColor.toInt(),
                                    size = 42.dp,
                                    showOnlineDot = peer.online,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(peer.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text("@${peer.handle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = {
                                    showNewCallSheet = false
                                    onStartCall(peer.userId, peer.displayName, "voice")
                                }) {
                                    Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = {
                                    showNewCallSheet = false
                                    onStartCall(peer.userId, peer.displayName, "video")
                                }) {
                                    Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    call: CallSession,
    currentUserId: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onEnd: (durationSec: Int, wasConnected: Boolean) -> Unit,
) {
    val elzinoColors = LocalElzinoColors.current
    val isIncoming = call.calleeUid == currentUserId
    val peerName = if (isIncoming) call.callerName else call.calleeName
    val peerUid = if (isIncoming) call.callerUid else call.calleeUid

    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(call.callType == "video") }
    var isVideoEnabled by remember { mutableStateOf(call.callType == "video") }
    var elapsedSec by remember(call.id) { mutableIntStateOf(0) }

    LaunchedEffect(call.id, call.status) {
        if (call.status == "connected") {
            while (true) {
                delay(1000L)
                elapsedSec += 1
            }
        }
    }

    Dialog(
        onDismissRequest = { /* Call must be declined or ended explicitly */ },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF3A0B24), Color(0xFF1D0716), Color(0xFF2B0A22))
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "End-to-end encrypted",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                    // Luminous concentric rose-pink aura halo
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(172.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF5BA3).copy(alpha = 0.12f))
                        )
                        Box(
                            modifier = Modifier
                                .size(142.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF5BA3).copy(alpha = 0.22f))
                        )
                        MonogramAvatar(
                            name = peerName,
                            colorIndex = abs(peerUid.hashCode()) % 8,
                            size = 112.dp,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            call.status == "connected" -> "Connected • ${formatDuration(elapsedSec)}"
                            isIncoming -> "Incoming Elzino ${call.callType} call…"
                            else -> "Ringing…"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                // Bottom Call Controls
                if (isIncoming && call.status == "ringing") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onDecline),
                                shape = CircleShape,
                                color = ErrorRed,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = "Decline call", tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Decline", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onAccept),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                        contentDescription = "Accept call",
                                        tint = MaterialTheme.colorScheme.onPrimary,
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
                        shape = RoundedCornerShape(28.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { isMuted = !isMuted }) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = "Toggle mute",
                                    tint = if (isMuted) ErrorRed else Color.White,
                                )
                            }
                            IconButton(onClick = { isSpeaker = !isSpeaker }) {
                                Icon(
                                    imageVector = Icons.Filled.VolumeUp,
                                    contentDescription = "Toggle speaker",
                                    tint = if (isSpeaker) MaterialTheme.colorScheme.primary else Color.White,
                                )
                            }
                            if (call.callType == "video") {
                                IconButton(onClick = { isVideoEnabled = !isVideoEnabled }) {
                                    Icon(
                                        imageVector = if (isVideoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                        contentDescription = "Toggle camera",
                                        tint = if (!isVideoEnabled) ErrorRed else Color.White,
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .clickable { onEnd(elapsedSec, call.status == "connected") },
                                shape = CircleShape,
                                color = ErrorRed,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatDuration(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(mins, secs)
}
