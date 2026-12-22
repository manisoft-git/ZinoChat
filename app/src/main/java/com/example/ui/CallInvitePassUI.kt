package com.example.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CallInvite
import com.example.data.isValidCallInviteCode
import com.example.data.normalizeCallInviteCode
import com.example.ui.theme.ErrorRed

fun formatCallInviteExpiry(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (expiresAtMs <= 0L) return "No expiry"
    val remainingMs = expiresAtMs - nowMs
    if (remainingMs <= 0L) return "Expired"
    val mins = ((remainingMs + 59_999L) / 60_000L).toInt()
    return when {
        mins < 60 -> "Expires in ${mins}m"
        mins < 24 * 60 -> "Expires in ${(mins + 30) / 60}h"
        else -> "Expires in ${(mins + 720) / (24 * 60)}d"
    }
}

fun buildCallInviteShareText(invite: CallInvite): String {
    val typeLabel = if (invite.callType == "video") "E2EE Video Call" else "E2EE Voice Call"
    val topicLine = if (invite.topic.isNotBlank()) "\nTopic: ${invite.topic}" else ""
    val expiryLine = if (invite.expiresAtMs > 0L) "\n${formatCallInviteExpiry(invite.expiresAtMs)}" else ""
    return "Join ${invite.hostName}'s Elzi $typeLabel!$topicLine\nCall Code: ${invite.formattedCode}$expiryLine\nOpen Elzi → Calls → Join by Code."
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateCallInviteSheet(
    allowVideoCalls: Boolean,
    onCreateInvite: (callType: String, topic: String, ttlHours: Long, onResult: (Result<CallInvite>) -> Unit) -> Unit,
    onRevokeInvite: (CallInvite) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var callType by remember { mutableStateOf("voice") }
    var topic by remember { mutableStateOf("") }
    var ttlHours by remember { mutableLongStateOf(24L) }
    var isCreating by remember { mutableStateOf(false) }
    var createdInvite by remember { mutableStateOf<CallInvite?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .testTag("create_call_invite_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (createdInvite == null) "Create Expiring Call Link" else "E2EE Call Link Ready",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            val invite = createdInvite
            if (invite == null) {
                Text(
                    text = "Generate a zero-enumeration call code. Only people you share the exact code with can preview or ring you — revoke it anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = "CALL TYPE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = callType == "voice",
                        onClick = { callType = "voice" },
                        label = { Text("E2EE Voice") },
                        leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("call_link_type_voice"),
                    )
                    FilterChip(
                        selected = callType == "video",
                        onClick = {
                            if (allowVideoCalls) {
                                callType = "video"
                            } else {
                                onShowMessage("Video calling is temporarily paused by Mani\$oft")
                            }
                        },
                        enabled = allowVideoCalls,
                        label = { Text(if (allowVideoCalls) "E2EE Video" else "Video (Paused)") },
                        leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("call_link_type_video"),
                    )
                }

                OutlinedTextField(
                    value = topic,
                    onValueChange = { if (it.length <= 80) topic = it },
                    label = { Text("Call Topic (optional)") },
                    placeholder = { Text("e.g. Design Review, Family Check-in") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("call_link_topic_input"),
                )

                Text(
                    text = "EXPIRY WINDOW",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1L to "1 Hour", 24L to "24 Hours", 0L to "No Expiry").forEach { (hrs, label) ->
                        FilterChip(
                            selected = ttlHours == hrs,
                            onClick = { ttlHours = hrs },
                            label = { Text(label) },
                            leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            modifier = Modifier.testTag("call_link_ttl_$hrs"),
                        )
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }

                Button(
                    onClick = {
                        isCreating = true
                        errorText = null
                        onCreateInvite(callType, topic, ttlHours) { res ->
                            isCreating = false
                            res.onSuccess { createdInvite = it }
                                .onFailure { errorText = it.localizedMessage ?: "Unable to create call link" }
                        }
                    },
                    enabled = !isCreating,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("create_call_link_submit_btn"),
                ) {
                    if (isCreating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = if (isCreating) "Generating Link…" else "Generate E2EE Call Link",
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (invite.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (invite.callType == "video") "E2EE VIDEO CALL LINK" else "E2EE VOICE CALL LINK",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = invite.formattedCode,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.5.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("generated_call_link_code"),
                        )
                        if (invite.topic.isNotBlank()) {
                            Text(
                                text = invite.topic,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            text = formatCallInviteExpiry(invite.expiresAtMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, buildCallInviteShareText(invite))
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Elzi Call Link"))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_call_link_btn"),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(invite.formattedCode))
                            onShowMessage("Copied ${invite.formattedCode}")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("copy_call_link_btn"),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Code", fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            onRevokeInvite(invite)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("revoke_generated_call_link_btn"),
                    ) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Revoke Now", color = ErrorRed, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Done", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinCallByCodeSheet(
    currentUserId: String,
    onLookupInvite: (rawCode: String, onResult: (Result<CallInvite?>) -> Unit) -> Unit,
    onJoinInvite: (CallInvite, (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var codeInput by remember { mutableStateOf("") }
    var isLookingUp by remember { mutableStateOf(false) }
    var isJoining by remember { mutableStateOf(false) }
    var lookedUpInvite by remember { mutableStateOf<CallInvite?>(null) }
    var notFound by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val normalized = remember(codeInput) { normalizeCallInviteCode(codeInput) }
    val validInput = remember(normalized) { isValidCallInviteCode(normalized) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .testTag("join_call_by_code_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Join E2EE Call by Code",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Paste a CALL-XXXX-XXXX code to verify the host before placing an encrypted call.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = codeInput,
                onValueChange = {
                    codeInput = it
                    lookedUpInvite = null
                    notFound = false
                    errorMessage = null
                },
                label = { Text("Call Invite Code") },
                placeholder = { Text("CALL-XXXX-XXXX") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("join_call_code_input"),
            )

            Button(
                onClick = {
                    isLookingUp = true
                    notFound = false
                    errorMessage = null
                    lookedUpInvite = null
                    onLookupInvite(codeInput) { res ->
                        isLookingUp = false
                        res.onSuccess { invite ->
                            if (invite == null) notFound = true else lookedUpInvite = invite
                        }.onFailure { err ->
                            errorMessage = err.localizedMessage ?: "Could not look up call code"
                        }
                    }
                },
                enabled = validInput && !isLookingUp,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("lookup_call_link_btn"),
            ) {
                if (isLookingUp) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(if (isLookingUp) "Verifying Code…" else "Look Up Call Link", fontWeight = FontWeight.Bold)
            }

            if (notFound) {
                Text(
                    text = "No call link found for that code. Double-check the 8 characters and try again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }

            val preview = lookedUpInvite
            if (preview != null) {
                val usable = preview.isUsableAt()
                val isSelf = preview.hostUid == currentUserId
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(
                        1.dp,
                        if (usable && !isSelf) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else ErrorRed.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("call_invite_preview_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MonogramAvatar(
                                name = preview.hostName,
                                colorIndex = preview.hostColor.toInt(),
                                size = 44.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preview.hostName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${if (preview.callType == "video") "E2EE Video Call" else "E2EE Voice Call"} • ${formatCallInviteExpiry(preview.expiresAtMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (preview.topic.isNotBlank()) {
                            Text(
                                text = "Topic: ${preview.topic}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        when {
                            !usable -> {
                                Text(
                                    text = if (!preview.active) "This call link was revoked by the host or Mani\$oft." else "This call link has expired.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            isSelf -> {
                                Text(
                                    text = "This is your own active call link — share ${preview.formattedCode} with someone else to ring you.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            else -> {
                                Button(
                                    onClick = {
                                        isJoining = true
                                        errorMessage = null
                                        onJoinInvite(preview) { res ->
                                            isJoining = false
                                            res.onSuccess { onDismiss() }
                                                .onFailure { errorMessage = it.localizedMessage ?: "Unable to connect call" }
                                        }
                                    },
                                    enabled = !isJoining,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF059669),
                                        contentColor = Color.White,
                                    ),
                                    contentPadding = PaddingValues(vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("connect_call_link_btn"),
                                ) {
                                    Icon(
                                        imageVector = if (preview.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isJoining) "Connecting…" else "Connect E2EE ${if (preview.callType == "video") "Video" else "Voice"} Call",
                                        fontWeight = FontWeight.Bold,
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
