package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CallInvite
import com.example.data.CallSession

/**
 * Mani$oft Executive Command Center — Live Call Ops Tab.
 * Oversees real-time call session metadata, expiring call links, and emergency call termination
 * while preserving strict zero-knowledge E2EE on call audio and video streams.
 */
@Composable
fun ManisoftCallsTab(
    calls: List<CallSession>,
    isOwnerAdmin: Boolean,
    onForceEndCall: (CallSession) -> Unit,
    onForceEndAllLiveCalls: () -> Unit = {},
    callInvites: List<CallInvite> = emptyList(),
    onRevokeCallInvite: (CallInvite) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf("all") } // all, active, video, voice, links
    var confirmEndAllDialog by remember { mutableStateOf(false) }

    val activeCalls = remember(calls) { calls.filter { it.status == "ringing" || it.status == "connected" } }
    val activeCallLinks = remember(callInvites) { callInvites.filter { it.isUsableAt() } }
    val videoCount = remember(calls) { calls.count { it.callType == "video" } }
    val voiceCount = remember(calls) { calls.count { it.callType != "video" } }
    val totalMinutes = remember(calls) {
        val totalSec = calls.sumOf { it.durationSec.coerceAtLeast(0L) }
        if (totalSec == 0L) 0L else ((totalSec + 59L) / 60L)
    }
    val connectRatePct = remember(calls) {
        if (calls.isEmpty()) 100
        else {
            val connectedOrEnded = calls.count { it.status == "connected" || (it.status == "ended" && it.durationSec > 0L) }
            ((connectedOrEnded * 100) / calls.size).coerceIn(0, 100)
        }
    }
    val missedRatePct = remember(calls) {
        if (calls.isEmpty()) 0
        else {
            val missedOrDeclined = calls.count { it.status == "missed" || it.status == "declined" }
            ((missedOrDeclined * 100) / calls.size).coerceIn(0, 100)
        }
    }

    val filteredCalls = remember(calls, filter) {
        when (filter) {
            "active" -> calls.filter { it.status == "ringing" || it.status == "connected" }
            "video" -> calls.filter { it.callType == "video" }
            "voice" -> calls.filter { it.callType != "video" }
            else -> calls
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Zero-Knowledge E2EE Privacy Shield Notice
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ManisoftBluePalette.BadgeBg,
                border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = ManisoftBluePalette.SkyCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Zero-Knowledge Call Ops",
                            style = MaterialTheme.typography.labelLarge,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Session telemetry & emergency termination only. Audio & video frames remain AES-256-GCM E2EE between participants.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
            }
        }

        // Live Call KPI Tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CallOpsMetricCard(
                    label = "Active Now",
                    value = activeCalls.size.toString(),
                    accent = if (activeCalls.isNotEmpty()) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.SkyCyan,
                    modifier = Modifier.weight(1f),
                )
                CallOpsMetricCard(
                    label = "Total",
                    value = calls.size.toString(),
                    accent = ManisoftBluePalette.ElectricBlue,
                    modifier = Modifier.weight(1f),
                )
                CallOpsMetricCard(
                    label = "Video",
                    value = videoCount.toString(),
                    accent = ManisoftBluePalette.SkyCyan,
                    modifier = Modifier.weight(1f),
                )
                CallOpsMetricCard(
                    label = "Voice",
                    value = voiceCount.toString(),
                    accent = ManisoftBluePalette.WarningAmber,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Call Network Analytics Strip (Minutes, Connect Rate, Drop/Missed Rate)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_call_analytics_strip"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${totalMinutes}m",
                            style = MaterialTheme.typography.titleMedium,
                            color = ManisoftBluePalette.SkyCyan,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Logged Talk Time",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "$connectRatePct%",
                            style = MaterialTheme.typography.titleMedium,
                            color = ManisoftBluePalette.OnlineGreen,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Connect Rate",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = "$missedRatePct%",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (missedRatePct >= 40) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.WarningAmber,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Missed / Drop",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
            }
        }

        // Emergency Bulk Call Termination when live calls are active
        if (isOwnerAdmin && activeCalls.isNotEmpty()) {
            item {
                Button(
                    onClick = { confirmEndAllDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ManisoftBluePalette.AlertCrimson,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_force_end_all_calls_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Emergency Stop • End All Live Calls (${activeCalls.size})",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "all" to "All (${calls.size})",
                    "active" to "Live (${activeCalls.size})",
                    "links" to "Links (${activeCallLinks.size})",
                    "video" to "Video ($videoCount)",
                    "voice" to "Voice ($voiceCount)",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ManisoftBluePalette.RoyalBlue,
                            selectedLabelColor = Color.White,
                            containerColor = ManisoftBluePalette.CardNavy,
                            labelColor = ManisoftBluePalette.TextSecondary,
                        ),
                        modifier = Modifier.testTag("admin_calls_filter_$key"),
                    )
                }
            }
        }

        // Active Shareable Call Links Governance Section
        if (filter == "links" || (filter == "all" && activeCallLinks.isNotEmpty())) {
            val linksToDisplay = if (filter == "links") callInvites else activeCallLinks
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (filter == "links") "ALL CALL INVITE LINKS (${callInvites.size})" else "ACTIVE CALL LINKS (${activeCallLinks.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = ManisoftBluePalette.SkyCyan,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Zero-Enumeration Registry",
                        style = MaterialTheme.typography.labelSmall,
                        color = ManisoftBluePalette.TextSecondary,
                    )
                }
            }
            if (linksToDisplay.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ManisoftBluePalette.CardNavy,
                        border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = ManisoftBluePalette.SkyCyan.copy(alpha = 0.65f),
                                modifier = Modifier.size(34.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "No minted call links yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = ManisoftBluePalette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Expiring E2EE call codes created by users will appear here for live audit & revocation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ManisoftBluePalette.TextSecondary,
                            )
                        }
                    }
                }
            } else {
                items(linksToDisplay, key = { "invite_${it.code}" }) { invite ->
                    val usable = invite.isUsableAt()
                    val statusLabel = when {
                        !invite.active -> "REVOKED"
                        invite.isExpiredAt() -> "EXPIRED"
                        else -> "ACTIVE"
                    }
                    val statusColor = when {
                        usable -> ManisoftBluePalette.OnlineGreen
                        !invite.active -> ManisoftBluePalette.AlertCrimson
                        else -> ManisoftBluePalette.WarningAmber
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ManisoftBluePalette.CardNavy,
                        border = BorderStroke(
                            1.dp,
                            if (usable) ManisoftBluePalette.SkyCyan.copy(alpha = 0.55f) else ManisoftBluePalette.BorderBlue,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_call_invite_card_${invite.code}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(ManisoftBluePalette.ElevatedNavy),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (invite.callType == "video") Icons.Filled.Videocam else Icons.Filled.Link,
                                        contentDescription = invite.callType,
                                        tint = ManisoftBluePalette.SkyCyan,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = invite.formattedCode,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = ManisoftBluePalette.TextPrimary,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "Host: ${invite.hostName} • ${invite.callType.uppercase()} • ${invite.usesCount} joins",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ManisoftBluePalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val topicDetail = if (invite.topic.isNotBlank()) "${invite.topic} • " else ""
                                    Text(
                                        text = "$topicDetail${formatCallInviteExpiry(invite.expiresAtMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ManisoftBluePalette.SkyCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusColor.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (usable) {
                                Button(
                                    onClick = { onRevokeCallInvite(invite) },
                                    enabled = isOwnerAdmin,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ManisoftBluePalette.AlertCrimson,
                                        contentColor = Color.White,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_revoke_call_link_${invite.code}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LinkOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Revoke Call Link", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filter != "links" && filteredCalls.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            tint = ManisoftBluePalette.SkyCyan.copy(alpha = 0.65f),
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No matching call sessions",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Real-time voice and video calls will appear here as users connect.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
            }
        } else if (filter != "links") {
            items(filteredCalls, key = { it.id }) { call ->
                val isLive = call.status == "ringing" || call.status == "connected"
                val statusColor = when (call.status) {
                    "connected" -> ManisoftBluePalette.OnlineGreen
                    "ringing" -> ManisoftBluePalette.WarningAmber
                    "missed", "declined" -> ManisoftBluePalette.AlertCrimson
                    else -> ManisoftBluePalette.TextSecondary
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isLive) ManisoftBluePalette.OnlineGreen.copy(alpha = 0.65f) else ManisoftBluePalette.BorderBlue,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_call_card_${call.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(ManisoftBluePalette.ElevatedNavy),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                    contentDescription = call.callType,
                                    tint = ManisoftBluePalette.SkyCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${call.callerName} → ${call.calleeName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ManisoftBluePalette.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val durationPart = if (call.durationSec > 0L) " • ${formatDuration(call.durationSec.toInt())}" else ""
                                Text(
                                    text = "${call.callType.uppercase()}$durationPart • ${formatChatListTime(call.createdAtMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ManisoftBluePalette.TextSecondary,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = statusColor.copy(alpha = 0.2f),
                            ) {
                                Text(
                                    text = call.status.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        if (isLive) {
                            Button(
                                onClick = { onForceEndCall(call) },
                                enabled = isOwnerAdmin,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ManisoftBluePalette.AlertCrimson,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_force_end_call_${call.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CallEnd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Force Terminate Live Call", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (confirmEndAllDialog) {
        AlertDialog(
            onDismissRequest = { confirmEndAllDialog = false },
            containerColor = ManisoftBluePalette.CardNavy,
            titleContentColor = ManisoftBluePalette.TextPrimary,
            textContentColor = ManisoftBluePalette.TextSecondary,
            title = { Text("End All Live Calls?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This immediately terminates all ${activeCalls.size} active ringing or connected calls across Elzi and logs a critical audit event."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmEndAllDialog = false
                        onForceEndAllLiveCalls()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ManisoftBluePalette.AlertCrimson,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.testTag("admin_confirm_end_all_calls"),
                ) {
                    Text("Terminate All", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEndAllDialog = false }) {
                    Text("Cancel", color = ManisoftBluePalette.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun CallOpsMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ManisoftBluePalette.ElevatedNavy,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ManisoftBluePalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
