package com.example.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CallInvite
import com.example.data.CallSession
import com.example.data.DirectoryProfile
import com.example.data.UiState
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LocalElziColors
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    callsState: UiState<List<CallSession>>,
    directoryState: UiState<List<DirectoryProfile>>,
    currentUserId: String,
    onStartCall: (peerUid: String, peerName: String, callType: String) -> Unit,
    myCallInvites: List<CallInvite> = emptyList(),
    allowCallLinks: Boolean = true,
    allowVideoCalls: Boolean = true,
    onCreateCallInvite: (callType: String, topic: String, ttlHours: Long, onResult: (Result<CallInvite>) -> Unit) -> Unit = { _, _, _, _ -> },
    onLookupCallInvite: (rawCode: String, onResult: (Result<CallInvite?>) -> Unit) -> Unit = { _, cb -> cb(Result.success(null)) },
    onJoinCallByInvite: (CallInvite, (Result<Unit>) -> Unit) -> Unit = { _, cb -> cb(Result.success(Unit)) },
    onRevokeCallInvite: (CallInvite) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val elziColors = LocalElziColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var showNewCallSheet by remember { mutableStateOf(false) }
    var showCreateLinkSheet by remember { mutableStateOf(false) }
    var showJoinByCodeSheet by remember { mutableStateOf(false) }
    var callSearchQuery by remember { mutableStateOf("") }
    var callFilter by remember { mutableStateOf("all") } // all, missed, video, voice

    val activeInvites = remember(myCallInvites) {
        myCallInvites.filter { it.isUsableAt() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Calls",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "E2EE HD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Shareable Expiring E2EE Call Links Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("calls_links_header_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Expiring E2EE Call Links",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (allowCallLinks) {
                                    "Mint a revocable voice or video code — zero directory exposure"
                                } else {
                                    "Shareable call links are currently paused by Mani\$oft"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                if (allowCallLinks) {
                                    showCreateLinkSheet = true
                                } else {
                                    onShowMessage("Shareable call links are temporarily paused by Mani\$oft")
                                }
                            },
                            enabled = allowCallLinks,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("calls_create_link_btn"),
                        ) {
                            Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create Link", maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                if (allowCallLinks) {
                                    showJoinByCodeSheet = true
                                } else {
                                    onShowMessage("Shareable call links are temporarily paused by Mani\$oft")
                                }
                            },
                            enabled = allowCallLinks,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("calls_join_code_btn"),
                        ) {
                            Icon(Icons.Filled.Dialpad, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Join by Code", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Active Minted Call Links Horizontal Strip
            if (activeInvites.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "YOUR ACTIVE CALL LINKS (${activeInvites.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(activeInvites, key = { it.code }) { invite ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(256.dp)
                                .testTag("my_call_invite_card_${invite.code}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (invite.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = invite.formattedCode,
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Text(
                                        text = "${invite.usesCount} ${if (invite.usesCount == 1L) "join" else "joins"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (invite.topic.isNotBlank()) {
                                    Text(
                                        text = invite.topic,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = formatCallInviteExpiry(invite.expiresAtMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, buildCallInviteShareText(invite))
                                                }
                                                context.startActivity(Intent.createChooser(sendIntent, "Share Elzi Call Link"))
                                            },
                                            modifier = Modifier.testTag("share_my_call_link_${invite.code}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Share,
                                                contentDescription = "Share call link",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(invite.formattedCode))
                                                onShowMessage("Copied ${invite.formattedCode}")
                                            },
                                            modifier = Modifier.testTag("copy_my_call_link_${invite.code}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = "Copy call code",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRevokeCallInvite(invite) },
                                            modifier = Modifier.testTag("revoke_my_call_link_${invite.code}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.LinkOff,
                                                contentDescription = "Revoke call link",
                                                tint = ErrorRed,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Search & Filter Bar for Call History
            OutlinedTextField(
                value = callSearchQuery,
                onValueChange = { callSearchQuery = it },
                placeholder = { Text("Search call history…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (callSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { callSearchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("calls_search_input"),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to "All",
                    "missed" to "Missed",
                    "video" to "Video",
                    "voice" to "Voice",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = callFilter == key,
                        onClick = { callFilter = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("calls_filter_$key"),
                    )
                }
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
                    val filteredCalls = remember(callsState.data, callSearchQuery, callFilter, currentUserId) {
                        val q = callSearchQuery.trim().lowercase()
                        callsState.data.filter { call ->
                            val isOutgoing = call.callerUid == currentUserId
                            val peerName = if (isOutgoing) call.calleeName else call.callerName
                            val isMissed = call.status == "missed" || call.status == "declined"
                            val matchesFilter = when (callFilter) {
                                "missed" -> isMissed
                                "video" -> call.callType == "video"
                                "voice" -> call.callType != "video"
                                else -> true
                            }
                            val matchesQuery = q.isEmpty() || peerName.lowercase().contains(q)
                            matchesFilter && matchesQuery
                        }
                    }

                    if (filteredCalls.isEmpty()) {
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
                                Text(
                                    text = if (callsState.data.isEmpty()) "No recent calls" else "No matching calls",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (callsState.data.isEmpty()) {
                                        "Tap the call button below or mint a shareable E2EE call link above."
                                    } else {
                                        "Try a different filter or clear your search query."
                                    },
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
                            items(filteredCalls, key = { it.id }) { call ->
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
                                                val typeTag = if (call.callType == "video") "Video • " else ""
                                                val durationLabel = if (call.durationSec > 0) " • ${formatDuration(call.durationSec.toInt())}" else ""
                                                Text(
                                                    text = "$typeTag${call.status.replaceFirstChar { it.uppercase() }}$durationLabel • ${formatChatListTime(call.createdAtMs)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onStartCall(peerUid, peerName, "voice") },
                                            modifier = Modifier.testTag("redial_voice_${call.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Call,
                                                contentDescription = "Voice call $peerName",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onStartCall(peerUid, peerName, "video") },
                                            modifier = Modifier.testTag("redial_video_${call.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Videocam,
                                                contentDescription = "Video call $peerName",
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
                        listOf(elziColors.pinkGradientStart, elziColors.pinkGradientEnd)
                    )
                )
                .clickable { showNewCallSheet = true }
                .testTag("new_call_fab"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Call, contentDescription = "Start new call", tint = Color.White)
        }
    }

    if (showCreateLinkSheet) {
        CreateCallInviteSheet(
            allowVideoCalls = allowVideoCalls,
            onCreateInvite = onCreateCallInvite,
            onRevokeInvite = onRevokeCallInvite,
            onShowMessage = onShowMessage,
            onDismiss = { showCreateLinkSheet = false },
        )
    }

    if (showJoinByCodeSheet) {
        JoinCallByCodeSheet(
            currentUserId = currentUserId,
            onLookupInvite = onLookupCallInvite,
            onJoinInvite = onJoinCallByInvite,
            onDismiss = { showJoinByCodeSheet = false },
        )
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
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(contacts, key = { it.userId }) { peer ->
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
                                    IconButton(
                                        onClick = {
                                            showNewCallSheet = false
                                            onStartCall(peer.userId, peer.displayName, "voice")
                                        },
                                        modifier = Modifier.testTag("start_voice_call_${peer.userId}"),
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = {
                                            showNewCallSheet = false
                                            onStartCall(peer.userId, peer.displayName, "video")
                                        },
                                        modifier = Modifier.testTag("start_video_call_${peer.userId}"),
                                    ) {
                                        Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.primary)
                                    }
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

fun formatDuration(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(mins, secs)
}
