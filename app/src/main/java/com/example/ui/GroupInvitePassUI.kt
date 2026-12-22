package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatThread
import com.example.data.GroupInvite
import com.example.data.formatGroupInviteCode
import com.example.data.normalizeGroupInviteCode
import kotlin.math.max

private val InviteExpiryOptions = listOf(24L to "24h", 168L to "7 days", 0L to "Never")
private val InviteSeatCapOptions = listOf(5L to "5 seats", 15L to "15 seats", 0L to "Unlimited")

fun formatInviteExpiryShort(expiresAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (expiresAtMs <= 0L) return "No expiry"
    val remMs = expiresAtMs - nowMs
    if (remMs <= 0L) return "Expired"
    val remHours = max(1L, remMs / 3_600_000L)
    return if (remHours >= 48L) "${remHours / 24L}d left" else "${remHours}h left"
}

fun formatInviteSeatUsage(usesCount: Long, maxUses: Long): String {
    return if (maxUses <= 0L) "$usesCount joined • Unlimited" else "$usesCount / $maxUses seats used"
}

@Composable
fun GroupInvitePassCard(
    thread: ChatThread,
    allowGroupInvites: Boolean,
    onLookupInvite: (rawCode: String, onResult: (Result<GroupInvite?>) -> Unit) -> Unit,
    onCreateOrRotateInvite: (maxUses: Long, durationHours: Long, onResult: (Result<GroupInvite>) -> Unit) -> Unit,
    onRevokeInvite: (onDone: () -> Unit) -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedDurationHours by remember(thread.id) { mutableLongStateOf(24L) }
    var selectedMaxUses by remember(thread.id) { mutableLongStateOf(15L) }
    var activeInvite by remember(thread.id, thread.inviteCode) { mutableStateOf<GroupInvite?>(null) }
    var isWorking by remember(thread.id) { mutableStateOf(false) }

    LaunchedEffect(thread.id, thread.inviteCode) {
        val code = thread.inviteCode?.trim().orEmpty()
        if (code.isNotBlank()) {
            onLookupInvite(code) { res ->
                res.onSuccess { inv -> activeInvite = inv }
            }
        } else {
            activeInvite = null
        }
    }

    val currentCode = activeInvite?.code?.ifBlank { thread.inviteCode } ?: thread.inviteCode.orEmpty()
    val hasActivePass = currentCode.isNotBlank() && (activeInvite?.isUsableAt() ?: true)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("group_invite_pass_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Smart Group Invite Pass",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Expiring & seat-capped pass — instant join without exposing your group publicly",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!allowGroupInvites) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Group invite passes are currently paused by Mani\$oft.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                return@Column
            }

            if (currentCode.isNotBlank()) {
                val formatted = formatGroupInviteCode(currentCode)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasActivePass) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (hasActivePass) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = formatted,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("group_invite_active_code"),
                                )
                                val metaLine = activeInvite?.let { inv ->
                                    val status = when {
                                        !inv.active -> "Revoked"
                                        inv.isExpiredAt() -> "Expired"
                                        inv.isSeatCapReached -> "Seat limit reached"
                                        else -> "${formatInviteSeatUsage(inv.usesCount, inv.maxUses)} • ${formatInviteExpiryShort(inv.expiresAtMs)}"
                                    }
                                    status
                                } ?: "Active invite pass"
                                Text(
                                    text = metaLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Elzi Group Invite", formatted))
                                    onCopyFeedback("Copied $formatted")
                                },
                                modifier = Modifier.testTag("group_invite_copy_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy invite code",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = {
                                    val groupTitle = thread.groupName?.ifBlank { thread.peerName } ?: "our Elzi group"
                                    val shareBody = buildString {
                                        append("Join \"$groupTitle\" on Elzi (End-to-End Encrypted)!\n\n")
                                        append("Invite Pass: $formatted\n")
                                        activeInvite?.let { inv ->
                                            if (inv.expiresAtMs > 0L) append("Expires: ${formatInviteExpiryShort(inv.expiresAtMs)}\n")
                                            if (inv.maxUses > 0L) append("Seats: ${inv.usesCount}/${inv.maxUses}\n")
                                        }
                                        append("\nOpen Elzi → Chats → Tap Join Group → Enter $formatted")
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Elzi Group Invite — $groupTitle")
                                        putExtra(Intent.EXTRA_TEXT, shareBody)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(intent, "Share Group Invite Pass"))
                                    }.onFailure {
                                        onCopyFeedback("Unable to open share sheet")
                                    }
                                },
                                modifier = Modifier.testTag("group_invite_share_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Share invite pass",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                enabled = !isWorking,
                                onClick = {
                                    isWorking = true
                                    onRevokeInvite {
                                        activeInvite = null
                                        isWorking = false
                                    }
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("group_invite_revoke_button"),
                            ) {
                                Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Revoke", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Expiry selector
            Text(
                text = "Auto-Expiry",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InviteExpiryOptions.forEach { (hours, label) ->
                    FilterChip(
                        selected = selectedDurationHours == hours,
                        onClick = { selectedDurationHours = hours },
                        label = { Text(label) },
                        modifier = Modifier.testTag("invite_expiry_$hours"),
                    )
                }
            }

            // Seat Cap selector
            Text(
                text = "Seat Cap",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InviteSeatCapOptions.forEach { (cap, label) ->
                    FilterChip(
                        selected = selectedMaxUses == cap,
                        onClick = { selectedMaxUses = cap },
                        label = { Text(label) },
                        modifier = Modifier.testTag("invite_seat_cap_$cap"),
                    )
                }
            }

            Button(
                enabled = !isWorking,
                onClick = {
                    isWorking = true
                    onCreateOrRotateInvite(selectedMaxUses, selectedDurationHours) { res ->
                        res.onSuccess { inv -> activeInvite = inv }
                        isWorking = false
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("group_invite_mint_button"),
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (currentCode.isBlank()) Icons.Filled.Link else Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (currentCode.isBlank()) "Create Invite Pass" else "Rotate New Pass",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinGroupByInviteSheet(
    allowGroupInvites: Boolean,
    existingGroupChatIds: Set<String>,
    onLookupInvite: (rawCode: String, onResult: (Result<GroupInvite?>) -> Unit) -> Unit,
    onJoinGroup: (invite: GroupInvite, onResult: (Result<String>) -> Unit) -> Unit,
    onOpenExistingGroup: (chatId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var isLookingUp by remember { mutableStateOf(false) }
    var isJoining by remember { mutableStateOf(false) }
    var lookupError by remember { mutableStateOf<String?>(null) }
    var previewInvite by remember { mutableStateOf<GroupInvite?>(null) }

    fun triggerLookup(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        isLookingUp = true
        lookupError = null
        previewInvite = null
        onLookupInvite(clean) { res ->
            isLookingUp = false
            res.onSuccess { inv ->
                if (inv == null) {
                    lookupError = "No group invite pass found for \"${formatGroupInviteCode(clean)}\"."
                } else {
                    previewInvite = inv
                }
            }.onFailure { err ->
                lookupError = err.localizedMessage ?: "Unable to verify invite code."
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("join_group_invite_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(
                        modifier = Modifier.padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GroupAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Join Encrypted Group",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Enter an 8-character Elzi Invite Pass shared by a group admin",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!allowGroupInvites) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = "Group invite passes are temporarily paused by Mani\$oft.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = codeInput,
                onValueChange = { next ->
                    if (next.length <= 20) {
                        codeInput = next.uppercase()
                        lookupError = null
                    }
                },
                label = { Text("Invite Pass Code") },
                placeholder = { Text("ELZI-ABCD-EFGH") },
                singleLine = true,
                enabled = allowGroupInvites && !isJoining,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clipText.isNotBlank()) {
                                val normalized = normalizeGroupInviteCode(clipText)
                                codeInput = if (normalized.length == 8) formatGroupInviteCode(normalized) else clipText.trim().take(20).uppercase()
                                if (normalized.length == 8) {
                                    triggerLookup(codeInput)
                                }
                            }
                        },
                        modifier = Modifier.testTag("join_group_paste_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentPaste,
                            contentDescription = "Paste invite code",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("join_group_code_input"),
            )

            Button(
                enabled = allowGroupInvites && codeInput.isNotBlank() && !isLookingUp && !isJoining,
                onClick = { triggerLookup(codeInput) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("join_group_lookup_button"),
            ) {
                if (isLookingUp) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Preview Group Pass", fontWeight = FontWeight.Bold)
                }
            }

            if (!lookupError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = lookupError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            previewInvite?.let { inv ->
                val alreadyMember = inv.chatId in existingGroupChatIds
                val usable = inv.isUsableAt()
                val statusReason = when {
                    alreadyMember -> "You are already a member of this group."
                    !inv.active -> "This invite pass was revoked by an admin."
                    inv.isExpiredAt() -> "This invite pass has expired."
                    inv.isSeatCapReached -> "All ${inv.maxUses} seats on this pass have been claimed."
                    else -> null
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_group_preview_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MonogramAvatar(
                                name = inv.groupName.ifBlank { "Group" },
                                colorIndex = inv.groupColor.toInt().coerceIn(0, 7),
                                size = 50.dp,
                                isGroup = true,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = inv.groupName.ifBlank { "Encrypted Group" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${inv.memberCount} members • Invited by ${inv.createdByName.ifBlank { "Admin" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (inv.groupDescription.isNotBlank()) {
                            Text(
                                text = inv.groupDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(
                                        text = formatInviteSeatUsage(inv.usesCount, inv.maxUses),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Text(
                                        text = formatInviteExpiryShort(inv.expiresAtMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        if (statusReason != null) {
                            Text(
                                text = statusReason,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (alreadyMember) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        if (alreadyMember) {
                            Button(
                                onClick = {
                                    onOpenExistingGroup(inv.chatId)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("join_group_open_existing_button"),
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Open Group Chat", fontWeight = FontWeight.Bold)
                            }
                        } else if (usable) {
                            Button(
                                enabled = !isJoining && allowGroupInvites,
                                onClick = {
                                    isJoining = true
                                    lookupError = null
                                    onJoinGroup(inv) { res ->
                                        isJoining = false
                                        res.onSuccess {
                                            onDismiss()
                                        }.onFailure { err ->
                                            lookupError = err.localizedMessage ?: "Unable to join group."
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("join_group_confirm_button"),
                            ) {
                                if (isJoining) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Join Encrypted Group", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun UnreadMessagesDividerBanner(
    unreadCount: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("unread_messages_divider"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        ) {
            Text(
                text = if (unreadCount == 1) "1 Unread Message" else "$unreadCount Unread Messages",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        )
    }
}
