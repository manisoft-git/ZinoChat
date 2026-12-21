package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatListItem
import com.example.data.ChatLockStore
import com.example.data.DecryptedMessage
import com.example.data.ElziChecklist
import com.example.data.ElziMessageFormatter
import com.example.ui.theme.LocalElziColors

@Composable
fun EncryptedChecklistCard(
    checklist: ElziChecklist,
    reactions: Map<String, String>,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onToggleItem: (Int) -> Unit,
) {
    val checkedIndices = remember(reactions, checklist.items.size) {
        ElziMessageFormatter.extractCheckedIndices(reactions, checklist.items.size)
    }
    val doneCount = checkedIndices.size
    val totalCount = checklist.items.size.coerceAtLeast(1)
    val animatedProgress by animateFloatAsState(
        targetValue = doneCount.toFloat() / totalCount.toFloat(),
        label = "checklist_progress",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Checklist,
                    contentDescription = null,
                    tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Shared Checklist",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "$doneCount/$totalCount done",
                style = MaterialTheme.typography.labelSmall,
                color = if (doneCount == totalCount) {
                    if (isOutgoing) Color(0xFFFFF59D) else MaterialTheme.colorScheme.primary
                } else secondaryTextColor,
                fontWeight = FontWeight.Bold,
            )
        }

        Text(
            text = checklist.title,
            style = MaterialTheme.typography.titleSmall,
            color = primaryTextColor,
            fontWeight = FontWeight.Bold,
        )

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
            trackColor = if (isOutgoing) Color.White.copy(alpha = 0.22f)
            else MaterialTheme.colorScheme.surfaceVariant,
        )

        Spacer(Modifier.height(2.dp))

        checklist.items.forEachIndexed { idx, label ->
            val isChecked = idx in checkedIndices
            val rowBg = if (isOutgoing) {
                Color.White.copy(alpha = if (isChecked) 0.14f else 0.22f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isChecked) 0.45f else 0.85f)
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggleItem(idx) }
                    .testTag("checklist_item_$idx"),
                shape = RoundedCornerShape(12.dp),
                color = rowBg,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isChecked && isOutgoing -> Color.White
                                    isChecked -> MaterialTheme.colorScheme.primary
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                width = 1.6.dp,
                                color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isChecked) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Completed",
                                tint = if (isOutgoing) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = if (isChecked) secondaryTextColor else primaryTextColor,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateChecklistSheet(
    onCreateChecklist: (title: String, items: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    val tasks = remember { mutableStateListOf("", "", "") }

    val validTasks = tasks.map { it.trim() }.filter { it.isNotEmpty() }
    val canCreate = title.trim().isNotEmpty() && validTasks.isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Checklist,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "New Shared Checklist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "End-to-end encrypted. Anyone in this chat can check off tasks live.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 140) title = it },
                label = { Text("Checklist title") },
                placeholder = { Text("e.g. Weekend Trip Packing") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checklist_title_input"),
            )

            tasks.forEachIndexed { idx, value ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { next -> if (next.length <= 120) tasks[idx] = next },
                        label = { Text("Task ${idx + 1}") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("checklist_task_input_$idx"),
                    )
                    if (tasks.size > 2) {
                        IconButton(onClick = { tasks.removeAt(idx) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove task")
                        }
                    }
                }
            }

            if (tasks.size < 10) {
                OutlinedButton(
                    onClick = { tasks.add("") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add another task")
                }
            }

            Button(
                onClick = {
                    onCreateChecklist(title.trim(), validTasks)
                    onDismiss()
                },
                enabled = canCreate,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_checklist_button"),
            ) {
                Text("Send Shared Checklist")
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMediaInfoSheet(
    chatItem: ChatListItem,
    messages: List<DecryptedMessage>,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenPhoto: (DecryptedMessage) -> Unit,
    onOpenVideo: (DecryptedMessage) -> Unit = {},
    onSaveFile: (DecryptedMessage) -> Unit,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val elziColors = LocalElziColors.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val mediaItems = remember(messages) {
        messages.filter {
            !it.deleted && (
                (it.messageType == "image" && it.decryptedMediaBytes != null) ||
                    it.messageType == "video"
                )
        }.reversed()
    }
    val docs = remember(messages) {
        messages.filter { !it.deleted && it.messageType == "file" && it.decryptedMediaBytes != null }.reversed()
    }
    val links = remember(messages) {
        messages
            .filter { !it.deleted && it.plaintext.isNotBlank() }
            .flatMap { msg ->
                ElziMessageFormatter.extractUrls(msg.plaintext).map { url -> Triple(url, msg.senderName, msg.createdAtMs) }
            }
            .distinctBy { it.first }
            .reversed()
    }
    val pollsAndLists = remember(messages) {
        messages.filter {
            !it.deleted && it.messageType == "text" &&
                (
                    ElziMessageFormatter.parseEvent(it.plaintext) != null ||
                        ElziMessageFormatter.parsePoll(it.plaintext) != null ||
                        ElziMessageFormatter.parseChecklist(it.plaintext) != null
                    )
        }.reversed()
    }
    val voiceCount = remember(messages) { messages.count { !it.deleted && it.messageType == "audio" } }
    val activeMessagesCount = remember(messages) { messages.count { !it.deleted } }
    val topEmoji = remember(messages) {
        messages
            .filter { !it.deleted }
            .flatMap { msg ->
                msg.reactions.entries
                    .filter { (k, v) -> !ElziMessageFormatter.isInternalReactionEntry(k, v) }
                    .map { it.value }
            }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: "❤️"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            // Contact / Group Hero Header
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MonogramAvatar(
                    name = chatItem.title,
                    colorIndex = chatItem.avatarColorIndex,
                    size = 68.dp,
                    isVault = chatItem.isVault,
                    isGroup = chatItem.isGroup,
                    showOnlineDot = chatItem.peerOnline,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = chatItem.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        chatItem.isVault -> "Personal Encrypted Vault"
                        chatItem.isGroup -> "${chatItem.thread.participantUids.size} members • End-to-end encrypted"
                        chatItem.peerOnline -> "Online now • End-to-end encrypted"
                        else -> "End-to-end encrypted chat"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(14.dp))

            // Quick Action Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                if (!chatItem.isVault && !chatItem.isGroup) {
                    HubQuickActionPill(
                        icon = Icons.Filled.Call,
                        label = "Voice",
                        onClick = {
                            onDismiss()
                            onStartVoiceCall()
                        },
                    )
                    HubQuickActionPill(
                        icon = Icons.Filled.Videocam,
                        label = "Video",
                        onClick = {
                            onDismiss()
                            onStartVideoCall()
                        },
                    )
                }
                HubQuickActionPill(
                    icon = Icons.Filled.Search,
                    label = "Search",
                    onClick = {
                        onDismiss()
                        onOpenSearch()
                    },
                )
                HubQuickActionPill(
                    icon = Icons.Filled.Palette,
                    label = "Theme",
                    onClick = {
                        onDismiss()
                        onOpenTheme()
                    },
                )
                HubQuickActionPill(
                    icon = Icons.Filled.VerifiedUser,
                    label = "Verify",
                    onClick = {
                        onDismiss()
                        onOpenSafety()
                    },
                )
            }

            Spacer(Modifier.height(12.dp))

            // Chat Insights Mini-Stats Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ChatStatCell(value = "$activeMessagesCount", label = "Messages")
                    ChatStatCell(value = "${mediaItems.size}", label = "Media")
                    ChatStatCell(value = "$voiceCount", label = "Voice")
                    ChatStatCell(value = topEmoji, label = "Top React")
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            // 4-Tab Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tabs = listOf(
                    "Media (${mediaItems.size})",
                    "Docs (${docs.size})",
                    "Links (${links.size})",
                    "Events & Polls (${pollsAndLists.size})",
                )
                tabs.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("chat_hub_tab_$idx"),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp, max = 340.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        if (mediaItems.isEmpty()) {
                            HubEmptyState(
                                icon = Icons.Filled.PhotoLibrary,
                                text = "No photos or videos shared in this chat yet",
                            )
                        } else {
                            val rows = mediaItems.chunked(3)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(rows) { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        rowItems.forEach { mediaMsg ->
                                            val isVideo = mediaMsg.messageType == "video"
                                            val bytes = mediaMsg.decryptedMediaBytes
                                            val bmp = remember(mediaMsg.id, bytes?.size) {
                                                bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(
                                                        if (isVideo) Color(0xFF1A1424)
                                                        else MaterialTheme.colorScheme.surfaceVariant
                                                    )
                                                    .clickable {
                                                        onDismiss()
                                                        if (isVideo) onOpenVideo(mediaMsg) else onOpenPhoto(mediaMsg)
                                                    },
                                            ) {
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp.asImageBitmap(),
                                                        contentDescription = mediaMsg.plaintext.ifBlank {
                                                            if (isVideo) "Shared encrypted video" else "Shared photo"
                                                        },
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.matchParentSize(),
                                                    )
                                                }
                                                if (isVideo) {
                                                    Box(
                                                        modifier = Modifier
                                                            .matchParentSize()
                                                            .background(Color.Black.copy(alpha = 0.28f)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = Color.Black.copy(alpha = 0.65f),
                                                            modifier = Modifier.size(34.dp),
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.PlayArrow,
                                                                    contentDescription = "Play encrypted video",
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(20.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = Color.Black.copy(alpha = 0.72f),
                                                        modifier = Modifier
                                                            .align(Alignment.BottomStart)
                                                            .padding(5.dp),
                                                    ) {
                                                        Text(
                                                            text = "${mediaMsg.mediaDurationSec.coerceAtLeast(1)}s",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (docs.isEmpty()) {
                            HubEmptyState(
                                icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                                text = "No documents shared in this chat yet",
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(docs, key = { it.id }) { docMsg ->
                                    val sizeKb = ((docMsg.decryptedMediaBytes?.size ?: 0) / 1024).coerceAtLeast(1)
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                onDismiss()
                                                onSaveFile(docMsg)
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                                                contentDescription = null,
                                                tint = elziColors.goldBadge,
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = docMsg.mediaFileName.ifBlank { "Document" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "$sizeKb KB • ${docMsg.senderName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Filled.Download,
                                                contentDescription = "Save document",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (links.isEmpty()) {
                            HubEmptyState(
                                icon = Icons.Filled.Link,
                                text = "No links shared in this chat yet",
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(links) { (url, sender, _) ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                runCatching { uriHandler.openUri(url) }
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Link,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = url,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "Shared by $sender",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (pollsAndLists.isEmpty()) {
                            HubEmptyState(
                                icon = Icons.Filled.Poll,
                                text = "No events, polls, or shared checklists yet",
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(pollsAndLists, key = { it.id }) { msg ->
                                    val event = ElziMessageFormatter.parseEvent(msg.plaintext)
                                    val poll = ElziMessageFormatter.parsePoll(msg.plaintext)
                                    val list = ElziMessageFormatter.parseChecklist(msg.plaintext)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    event != null -> Icons.Filled.Event
                                                    poll != null -> Icons.Filled.Poll
                                                    else -> Icons.Filled.Checklist
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = event?.title ?: poll?.question ?: list?.title.orEmpty(),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val meta = when {
                                                    event != null -> {
                                                        val rsvp = ElziMessageFormatter.extractEventRsvps(msg.reactions)
                                                        "Event • ${event.dateTime} • ${rsvp.goingUids.size} going"
                                                    }
                                                    poll != null -> {
                                                        val votes = ElziMessageFormatter.extractPollVotes(msg.reactions, poll.options.size).sumOf { it.size }
                                                        "Poll • $votes votes • by ${msg.senderName}"
                                                    }
                                                    list != null -> {
                                                        val checked = ElziMessageFormatter.extractCheckedIndices(msg.reactions, list.items.size).size
                                                        "Checklist • $checked/${list.items.size} done"
                                                    }
                                                    else -> ""
                                                }
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ChatStatCell(
    value: String,
    label: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HubQuickActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun HubEmptyState(
    icon: ImageVector,
    text: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

enum class ChatLockPinMode { SET_PIN, UNLOCK_CHAT, MANAGE_PIN }

@Composable
fun ChatLockPinDialog(
    mode: ChatLockPinMode,
    chatTitle: String = "",
    onPinSuccess: () -> Unit,
    onPinCleared: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val titleText = when (mode) {
        ChatLockPinMode.SET_PIN -> "Set Chat Lock PIN"
        ChatLockPinMode.UNLOCK_CHAT -> "Unlock $chatTitle"
        ChatLockPinMode.MANAGE_PIN -> "Chat Lock PIN"
    }
    val subtitleText = when (mode) {
        ChatLockPinMode.SET_PIN -> "Choose a 4–6 digit PIN to lock private chats on this device."
        ChatLockPinMode.UNLOCK_CHAT -> "Enter your Chat Lock PIN to open this conversation."
        ChatLockPinMode.MANAGE_PIN -> "Enter a new 4–6 digit PIN to update, or remove your lock PIN."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(titleText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { next ->
                        val digits = next.filter { it.isDigit() }.take(6)
                        pin = digits
                        errorText = null
                    },
                    label = {
                        Text(if (mode == ChatLockPinMode.UNLOCK_CHAT) "PIN" else "New 4–6 digit PIN")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_lock_pin_input"),
                )
                if (mode != ChatLockPinMode.UNLOCK_CHAT) {
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { next ->
                            confirmPin = next.filter { it.isDigit() }.take(6)
                            errorText = null
                        },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_lock_pin_confirm_input"),
                    )
                }
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (mode == ChatLockPinMode.MANAGE_PIN) {
                    TextButton(
                        onClick = {
                            ChatLockStore.clearPinAndUnlockAll(context)
                            onPinCleared()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Remove PIN & Unlock All Chats", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (mode) {
                        ChatLockPinMode.UNLOCK_CHAT -> {
                            if (ChatLockStore.verifyPin(context, pin)) {
                                onPinSuccess()
                            } else {
                                errorText = "Incorrect PIN. Try again."
                            }
                        }

                        ChatLockPinMode.SET_PIN, ChatLockPinMode.MANAGE_PIN -> {
                            when {
                                pin.length !in 4..6 -> errorText = "PIN must be 4 to 6 digits."
                                pin != confirmPin -> errorText = "PINs do not match."
                                else -> {
                                    ChatLockStore.setPin(context, pin)
                                    onPinSuccess()
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("chat_lock_pin_confirm_button"),
            ) {
                Text(if (mode == ChatLockPinMode.UNLOCK_CHAT) "Unlock" else "Save PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun QuickReplyChipsRow(
    suggestions: List<String>,
    onSelectReply: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        suggestions.forEachIndexed { idx, suggestion ->
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelectReply(suggestion) }
                    .testTag("quick_reply_chip_$idx"),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                tonalElevation = 1.dp,
            ) {
                Text(
                    text = suggestion,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}
