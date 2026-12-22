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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DirectoryProfile
import com.example.data.ElziContactCard

private data class AttachmentDockAction(
    val label: String,
    val badge: String? = null,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String,
    val paused: Boolean = false,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatAttachmentTraySheet(
    allowMediaUploads: Boolean,
    allowVideoMessages: Boolean,
    maxVideoMessageSeconds: Long,
    allowBurnMessages: Boolean,
    whisperMode: Boolean,
    burnTimerSec: Int,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onTakeCameraSnap: () -> Unit,
    onPickDocument: () -> Unit,
    onPickContactCard: () -> Unit,
    onCreatePoll: () -> Unit,
    onCreateChecklist: () -> Unit,
    onCreateEvent: () -> Unit,
    onCreateBillSplit: () -> Unit,
    onSendTicTacToe: () -> Unit,
    onCreateCountdown: () -> Unit,
    onCreateQuiz: () -> Unit,
    onScheduleMessage: () -> Unit,
    onToggleWhisper: () -> Unit,
    onManageSnippets: () -> Unit,
    onCycleBurnTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val mediaAndIdentity = listOf(
        AttachmentDockAction(
            label = "Photo",
            badge = if (!allowMediaUploads) "Paused" else null,
            icon = Icons.Filled.PhotoLibrary,
            tint = Color(0xFF7C3AED),
            testTag = "attach_photo_tile",
            paused = !allowMediaUploads,
            onClick = { onDismiss(); onPickPhoto() },
        ),
        AttachmentDockAction(
            label = "Video",
            badge = when {
                !allowMediaUploads || !allowVideoMessages -> "Paused"
                else -> "${maxVideoMessageSeconds}s"
            },
            icon = Icons.Filled.Videocam,
            tint = Color(0xFFDB2777),
            testTag = "attach_video_menu_item",
            paused = !allowMediaUploads || !allowVideoMessages,
            onClick = { onDismiss(); onPickVideo() },
        ),
        AttachmentDockAction(
            label = "Camera",
            badge = if (!allowMediaUploads) "Paused" else null,
            icon = Icons.Filled.CameraAlt,
            tint = Color(0xFF2563EB),
            testTag = "attach_camera_tile",
            paused = !allowMediaUploads,
            onClick = { onDismiss(); onTakeCameraSnap() },
        ),
        AttachmentDockAction(
            label = "Document",
            badge = if (!allowMediaUploads) "Paused" else null,
            icon = Icons.Filled.InsertDriveFile,
            tint = Color(0xFFD97706),
            testTag = "attach_document_tile",
            paused = !allowMediaUploads,
            onClick = { onDismiss(); onPickDocument() },
        ),
        AttachmentDockAction(
            label = "Contact",
            badge = "E2EE",
            icon = Icons.Filled.ContactPage,
            tint = Color(0xFF059669),
            testTag = "attach_contact_card_tile",
            onClick = { onDismiss(); onPickContactCard() },
        ),
    )

    val collaborateAndPlay = listOf(
        AttachmentDockAction(
            label = "Poll",
            icon = Icons.Filled.Poll,
            tint = Color(0xFF0284C7),
            testTag = "attach_poll_tile",
            onClick = { onDismiss(); onCreatePoll() },
        ),
        AttachmentDockAction(
            label = "Checklist",
            icon = Icons.Filled.Checklist,
            tint = Color(0xFF0D9488),
            testTag = "attach_checklist_tile",
            onClick = { onDismiss(); onCreateChecklist() },
        ),
        AttachmentDockAction(
            label = "Event",
            icon = Icons.Filled.Event,
            tint = Color(0xFFE11D48),
            testTag = "attach_event_tile",
            onClick = { onDismiss(); onCreateEvent() },
        ),
        AttachmentDockAction(
            label = "Split Bill",
            icon = Icons.Filled.Payments,
            tint = Color(0xFF16A34A),
            testTag = "attach_bill_tile",
            onClick = { onDismiss(); onCreateBillSplit() },
        ),
        AttachmentDockAction(
            label = "Tic-Tac-Toe",
            icon = Icons.Filled.SportsEsports,
            tint = Color(0xFF9333EA),
            testTag = "attach_ttt_tile",
            onClick = { onDismiss(); onSendTicTacToe() },
        ),
        AttachmentDockAction(
            label = "Countdown",
            icon = Icons.Filled.HourglassTop,
            tint = Color(0xFFEA580C),
            testTag = "attach_countdown_tile",
            onClick = { onDismiss(); onCreateCountdown() },
        ),
        AttachmentDockAction(
            label = "Trivia",
            icon = Icons.Filled.Quiz,
            tint = Color(0xFF4F46E5),
            testTag = "attach_quiz_tile",
            onClick = { onDismiss(); onCreateQuiz() },
        ),
    )

    val privacyAndPower = buildList {
        add(
            AttachmentDockAction(
                label = "Schedule",
                icon = Icons.Filled.ScheduleSend,
                tint = Color(0xFFB45309),
                testTag = "attach_schedule_tile",
                onClick = { onDismiss(); onScheduleMessage() },
            )
        )
        add(
            AttachmentDockAction(
                label = if (whisperMode) "Whisper On" else "Whisper",
                badge = if (whisperMode) "ON" else null,
                icon = Icons.Filled.VisibilityOff,
                tint = Color(0xFF6D28D9),
                testTag = "attach_whisper_tile",
                active = whisperMode,
                onClick = { onDismiss(); onToggleWhisper() },
            )
        )
        add(
            AttachmentDockAction(
                label = "Snippets",
                badge = "/",
                icon = Icons.Filled.Bolt,
                tint = Color(0xFF0369A1),
                testTag = "attach_snippets_tile",
                onClick = { onDismiss(); onManageSnippets() },
            )
        )
        if (allowBurnMessages) {
            add(
                AttachmentDockAction(
                    label = if (burnTimerSec > 0) "Burn ${burnTimerSec}s" else "Burn 15s",
                    badge = if (burnTimerSec > 0) "ON" else null,
                    icon = Icons.Filled.LocalFireDepartment,
                    tint = Color(0xFFD84315),
                    testTag = "attach_burn_tile",
                    active = burnTimerSec > 0,
                    onClick = { onDismiss(); onCycleBurnTimer() },
                )
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
                .testTag("chat_attachment_tray_sheet"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Send Encrypted Attachment",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Every file, card, and mini-app is E2EE before leaving your device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            AttachmentDockSection("MEDIA & VERIFIED IDENTITY", mediaAndIdentity)
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Spacer(Modifier.height(14.dp))
            AttachmentDockSection("COLLABORATE & MINI-APPS", collaborateAndPlay)
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Spacer(Modifier.height(14.dp))
            AttachmentDockSection("PRIVACY & POWER TOOLS", privacyAndPower)
        }
    }
}

@Composable
private fun AttachmentDockSection(
    title: String,
    actions: List<AttachmentDockAction>,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
    )
    Spacer(Modifier.height(10.dp))
    val rows = remember(actions) { actions.chunked(4) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { action ->
                    AttachmentDockTile(
                        action = action,
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(4 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AttachmentDockTile(
    action: AttachmentDockAction,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = action.onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .alpha(if (action.paused) 0.52f else 1f)
            .testTag(action.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color = if (action.active) action.tint else action.tint.copy(alpha = 0.14f),
                border = if (action.active) {
                    BorderStroke(2.dp, action.tint)
                } else {
                    BorderStroke(1.dp, action.tint.copy(alpha = 0.25f))
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.label,
                        tint = if (action.active) Color.White else action.tint,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            if (!action.badge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (action.paused) MaterialTheme.colorScheme.error else action.tint,
                ) {
                    Text(
                        text = action.badge,
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (action.active) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickContactToShareSheet(
    contacts: List<DirectoryProfile>,
    currentUserId: String,
    onSelectContact: (DirectoryProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(contacts, query, currentUserId) {
        val q = query.trim().lowercase()
        contacts
            .filter { it.userId.isNotBlank() }
            .sortedWith(
                compareByDescending<DirectoryProfile> { it.userId != currentUserId }
                    .thenBy { it.displayName.lowercase() }
            )
            .filter { p ->
                q.isEmpty() ||
                    p.displayName.lowercase().contains(q) ||
                    p.handle.lowercase().contains(q)
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .testTag("pick_contact_card_sheet"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Share Verified E2EE Contact",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Shares Elzi @handle & cryptographic fingerprint only — zero phone number or email exposure.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search Elzi people or @handle…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pick_contact_search_input"),
            )
            Spacer(Modifier.height(12.dp))
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (contacts.isEmpty()) "No Elzi directory contacts available yet" else "No matching contacts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.userId }) { profile ->
                        val isSelf = profile.userId == currentUserId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onSelectContact(profile)
                                    onDismiss()
                                }
                                .testTag("share_contact_row_${profile.userId}"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MonogramAvatar(
                                    name = profile.displayName,
                                    colorIndex = profile.avatarColor.toInt(),
                                    size = 44.dp,
                                    showOnlineDot = profile.online,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = profile.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (isSelf) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Text(
                                                    text = "My Card",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "@${profile.handle.removePrefix("@")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = "Share",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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

@Composable
fun EncryptedContactCardBubble(
    card: ElziContactCard,
    currentUserId: String,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onMessageClick: () -> Unit,
    onCallClick: () -> Unit,
) {
    val isSelf = card.userId == currentUserId
    val cardBg = if (isOutgoing) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val cardBorder = if (isOutgoing) Color.White.copy(alpha = 0.28f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("encrypted_contact_card_${card.userId}"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = "Verified E2EE Contact",
                    tint = if (isOutgoing) Color(0xFFB9F6CA) else Color(0xFF059669),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "VERIFIED E2EE CONTACT",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOutgoing) Color(0xFFB9F6CA) else Color(0xFF059669),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonogramAvatar(
                    name = card.displayName,
                    colorIndex = card.avatarColor,
                    size = 44.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "@${card.handle.removePrefix("@")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (card.statusBio.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = card.statusBio,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (card.keyFingerprint.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isOutgoing) Color.Black.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
                ) {
                    Text(
                        text = "KEY • ${card.keyFingerprint}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = primaryTextColor.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (isSelf) {
                Text(
                    text = "Your Verified Elzi Identity Card",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor,
                    fontWeight = FontWeight.Medium,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onMessageClick,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("contact_card_msg_btn_${card.userId}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                            contentColor = if (isOutgoing) MaterialTheme.colorScheme.primary else Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Message", maxLines = 1, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onCallClick,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("contact_card_call_btn_${card.userId}"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isOutgoing) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.primary,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Call", maxLines = 1, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
