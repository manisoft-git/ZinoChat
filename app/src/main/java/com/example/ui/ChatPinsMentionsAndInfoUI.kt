package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatListItem
import com.example.data.DecryptedMessage
import com.example.data.DecryptedPinnedMessage
import com.example.data.DirectoryProfile
import com.example.data.ElziMessageFormatter
import com.example.ui.theme.CallLiveGreen
import com.example.ui.theme.LocalElziColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Multi-Pin Zero-Knowledge E2EE Shared Banner:
 * Displays up to 5 synced pinned messages per chat with tap-to-jump, cycle pill (e.g. 1/3),
 * remaining expiry badge, and quick access to the full Pinned Messages Vault sheet.
 */
@Composable
fun SharedPinnedCarouselBanner(
    pins: List<DecryptedPinnedMessage>,
    canUnpin: Boolean,
    onJumpToMessage: (String) -> Unit,
    onOpenVaultSheet: () -> Unit,
    onUnpin: (DecryptedPinnedMessage) -> Unit,
) {
    if (pins.isEmpty()) return
    var activeIndex by remember(pins.size) { mutableIntStateOf(0) }
    val safeIndex = activeIndex.coerceIn(0, pins.lastIndex)
    val current = pins[safeIndex]
    val expiryLabel = remember(current.expiresAtMs) {
        ElziMessageFormatter.formatPinExpiryLabel(current.expiresAtMs)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shared_pinned_carousel_banner"),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onJumpToMessage(current.messageId) }
                    .padding(start = 14.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Multi-pin stacked vertical indicator bars
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val barCount = pins.size.coerceIn(1, 5)
                    val barHeight = if (barCount == 1) 30.dp else (30 / barCount).coerceAtLeast(5).dp
                    for (i in 0 until barCount) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (i == safeIndex) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (current.isShared) {
                                "Pinned • ${current.senderName}"
                            } else {
                                "Local Pin • ${current.senderName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (current.isShared && current.expiresAtMs > 0L) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            ) {
                                Text(
                                    text = expiryLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = current.snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (pins.size > 1) {
                    TextButton(
                        onClick = { activeIndex = (safeIndex + 1) % pins.size },
                        modifier = Modifier.testTag("cycle_pinned_button"),
                    ) {
                        Text(
                            text = "${safeIndex + 1}/${pins.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = onOpenVaultSheet,
                        modifier = Modifier.testTag("open_pinned_vault_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "View all ${pins.size} pinned messages",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else if (canUnpin || !current.isShared) {
                    IconButton(
                        onClick = { onUnpin(current) },
                        modifier = Modifier.testTag("unpin_single_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Unpin message",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * Dialog allowing users to choose how long a shared E2EE pinned message stays active.
 */
@Composable
fun PinDurationPickerDialog(
    maxPins: Int,
    onSelectDurationHours: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        Triple(24L, "24 Hours", "Auto-unpins tomorrow"),
        Triple(168L, "7 Days (Recommended)", "Ideal for plans, links, and active topics"),
        Triple(720L, "30 Days", "Stays pinned for a full month"),
        Triple(0L, "Forever", "Stays pinned until manually unpinned"),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Pin for Everyone",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "End-to-end encrypted for all chat participants (up to $maxPins active pins).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(2.dp))
                options.forEach { (hours, title, subtitle) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDurationHours(hours) }
                            .testTag("pin_duration_${hours}h"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

/**
 * ModalBottomSheet listing all active shared pinned messages in the chat with jump & unpin controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinnedMessagesVaultSheet(
    pins: List<DecryptedPinnedMessage>,
    maxPins: Int,
    canUnpin: Boolean,
    onJumpToMessage: (String) -> Unit,
    onUnpin: (DecryptedPinnedMessage) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = "Pinned Messages (${pins.size}/$maxPins)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Synced E2EE across all participants in this chat",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close pinned messages")
                }
            }

            if (pins.isEmpty()) {
                Text(
                    text = "No active pinned messages in this chat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(pins, key = { it.messageId }) { pin ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onJumpToMessage(pin.messageId)
                                    onDismiss()
                                }
                                .testTag("pinned_vault_item_${pin.messageId}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = pin.senderName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "• ${ElziMessageFormatter.formatPinExpiryLabel(pin.expiresAtMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = pin.snippet,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (pin.pinnedByName.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "Pinned by ${pin.pinnedByName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (canUnpin || !pin.isShared) {
                                    IconButton(
                                        onClick = { onUnpin(pin) },
                                        modifier = Modifier.testTag("unpin_vault_${pin.messageId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Unpin message from ${pin.senderName}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Floating @Mention autocomplete bar shown directly above the group chat composer when typing '@'.
 */
@Composable
fun GroupMentionSuggestionBar(
    query: String,
    members: List<DirectoryProfile>,
    canMentionEveryone: Boolean,
    onSelectToken: (String) -> Unit,
) {
    val q = query.trim().lowercase()
    val filtered = remember(members, q) {
        members.filter { member ->
            q.isEmpty() ||
                member.displayName.lowercase().contains(q) ||
                member.handle.lowercase().contains(q)
        }.take(8)
    }
    val showEveryone = canMentionEveryone && (q.isEmpty() || "everyone".startsWith(q))
    if (!showEveryone && filtered.isEmpty()) return

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("group_mention_suggestion_bar"),
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showEveryone) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { onSelectToken("everyone") }
                            .testTag("mention_chip_everyone"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "@everyone",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                filtered.forEach { member ->
                    val token = member.handle.ifBlank { member.displayName }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { onSelectToken(token) }
                            .testTag("mention_chip_${member.userId}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MonogramAvatar(
                                name = member.displayName,
                                colorIndex = member.avatarColor.toInt(),
                                size = 24.dp,
                            )
                            Column {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "@${token.replace(" ", "_")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Live Message Info & Read-By Audit Sheet:
 * Shows per-member Read By vs Delivered/Unread breakdown, E2EE authentication receipt,
 * timestamps, media metadata, and quick actions (Pin / Star / Open Thread).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageInfoAuditSheet(
    message: DecryptedMessage,
    chatItem: ChatListItem,
    currentUserId: String,
    directoryProfiles: List<DirectoryProfile>,
    replyCount: Int,
    canPinShared: Boolean,
    onPinClick: () -> Unit,
    onStarClick: () -> Unit,
    onOpenThreadClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val elziColors = LocalElziColors.current
    val profileByUid = remember(directoryProfiles) { directoryProfiles.associateBy { it.userId } }
    val allParticipants = remember(chatItem.thread.participantUids) {
        chatItem.thread.participantUids.distinct()
    }
    val readSet = remember(message.readBy) { message.readBy.toSet() }
    val otherParticipants = remember(allParticipants, message.senderUid) {
        allParticipants.filter { it != message.senderUid }
    }
    val readMembers = remember(otherParticipants, readSet) {
        otherParticipants.filter { it in readSet }
    }
    val deliveredUnreadMembers = remember(otherParticipants, readSet) {
        otherParticipants.filter { it !in readSet }
    }
    val formattedFullDate = remember(message.createdAtMs) {
        if (message.createdAtMs > 0L) {
            SimpleDateFormat("MMM d, yyyy • h:mm:ss a", Locale.getDefault()).format(Date(message.createdAtMs))
        } else "Just now"
    }

    fun resolveMemberName(uid: String): String {
        if (uid == currentUserId) return "You"
        profileByUid[uid]?.displayName?.takeIf { it.isNotBlank() }?.let { return it }
        if (uid == chatItem.thread.creatorUid && chatItem.thread.creatorName.isNotBlank()) {
            return chatItem.thread.creatorName
        }
        if (uid == chatItem.thread.peerUid && chatItem.thread.peerName.isNotBlank()) {
            return chatItem.thread.peerName
        }
        return "Member (${uid.take(6)})"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .testTag("message_info_audit_sheet"),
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
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Message Info",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close message info")
                }
            }

            // Preview + E2EE Security Receipt
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = CallLiveGreen,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (message.encryptedVerified) {
                                "AES-256-GCM Authenticated • Zero-Knowledge"
                            } else {
                                "Encrypted Message"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = CallLiveGreen,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    val previewText = ElziMessageFormatter.formatChatListPreview(
                        message.plaintext.ifBlank {
                            when (message.messageType) {
                                "image" -> "Encrypted Photo"
                                "video" -> "Encrypted Video (${message.mediaDurationSec}s)"
                                "audio" -> "Encrypted Voice Note (${message.mediaDurationSec}s)"
                                "file" -> message.mediaFileName.ifBlank { "Encrypted Document" }
                                else -> "Message"
                            }
                        }
                    )
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Sent by ${message.senderName} • $formattedFullDate",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val metaTags = buildList {
                        add(message.messageType.uppercase())
                        if (message.edited) add("Edited")
                        if (message.forwarded) add("Forwarded")
                        if (message.mediaChunkCount > 0) add("${message.mediaChunkCount} E2EE chunks")
                        if (message.mediaSizeBytes > 0L) add("${(message.mediaSizeBytes / 1024L).coerceAtLeast(1L)} KB")
                        if (replyCount > 0) add("$replyCount ${if (replyCount == 1) "reply" else "replies"}")
                    }
                    Text(
                        text = metaTags.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            // Read By Section
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DoneAll,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (chatItem.isVault) {
                            "Stored in Your Personal Vault"
                        } else {
                            "Read by (${readMembers.size}/${otherParticipants.size})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (!chatItem.isVault) {
                    if (readMembers.isEmpty()) {
                        Text(
                            text = "No recipients have sent a read receipt yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 150.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(readMembers, key = { "read_$it" }) { uid ->
                                val name = resolveMemberName(uid)
                                val colorIdx = profileByUid[uid]?.avatarColor?.toInt() ?: (uid.hashCode() and 7)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MonogramAvatar(name = name, colorIndex = colorIdx, size = 30.dp)
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.DoneAll,
                                        contentDescription = "Read",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (deliveredUnreadMembers.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Delivered / Unread (${deliveredUnreadMembers.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(deliveredUnreadMembers, key = { "unread_$it" }) { uid ->
                                val name = resolveMemberName(uid)
                                val colorIdx = profileByUid[uid]?.avatarColor?.toInt() ?: (uid.hashCode() and 7)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MonogramAvatar(name = name, colorIndex = colorIdx, size = 28.dp)
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (canPinShared) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onPinClick()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pin")
                    }
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onStarClick()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Star")
                }
                if (replyCount > 0) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenThreadClick()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Thread ($replyCount)")
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
