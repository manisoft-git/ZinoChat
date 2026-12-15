package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DirectoryProfile
import com.example.data.StarredMessage
import com.example.data.UiState
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.LocalElzinoColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatAndGroupSheet(
    directoryState: UiState<List<DirectoryProfile>>,
    currentUserId: String,
    onStartDirectChat: (DirectoryProfile) -> Unit,
    onCreateGroup: (groupName: String, groupColor: Int, members: List<DirectoryProfile>) -> Unit,
    onAddLocalContact: (name: String, handle: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Direct Chat, 1 = New E2EE Group
    var search by remember { mutableStateOf("") }
    var groupName by remember { mutableStateOf("") }
    var groupColor by remember { mutableIntStateOf(0) }
    var showAddContactRow by remember { mutableStateOf(false) }
    var newContactName by remember { mutableStateOf("") }
    var newContactHandle by remember { mutableStateOf("") }
    val selectedMemberUids = remember { mutableStateListOf<String>() }

    val profiles = (directoryState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(profiles, search, mode) {
        val q = search.trim().lowercase()
        profiles.filter { p ->
            val matchesMode = if (mode == 1) p.userId != currentUserId else true
            val matchesQuery = q.isEmpty() ||
                p.displayName.lowercase().contains(q) ||
                p.handle.lowercase().contains(q)
            matchesMode && matchesQuery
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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (mode == 0) "New Encrypted Chat" else "New Encrypted Group",
                style = MaterialTheme.typography.titleLarge,
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text("Direct Chat")
                }
                SegmentedButton(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text("New Group")
                }
            }

            if (mode == 1) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 60) groupName = it },
                    label = { Text("Group Name (e.g., Elo Zino Circle)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_name_input"),
                    shape = RoundedCornerShape(14.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AvatarPalette.forEachIndexed { idx, col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(col)
                                .then(
                                    if (idx == groupColor) Modifier.border(2.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable { groupColor = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (idx == groupColor) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search name or @handle…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
                IconButton(
                    onClick = { showAddContactRow = !showAddContactRow },
                    modifier = Modifier.testTag("toggle_add_contact_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = "Add new E2EE contact",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (showAddContactRow) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Add New Contact (Generates ECDH P-256 Key)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        OutlinedTextField(
                            value = newContactName,
                            onValueChange = { if (it.length <= 60) newContactName = it },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = newContactHandle,
                            onValueChange = { if (it.length <= 32) newContactHandle = it },
                            label = { Text("Handle (optional)") },
                            prefix = { Text("@") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                onAddLocalContact(newContactName, newContactHandle)
                                newContactName = ""
                                newContactHandle = ""
                                showAddContactRow = false
                            },
                            enabled = newContactName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Save Contact")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.userId }) { profile ->
                    val isSelf = profile.userId == currentUserId
                    val isChecked = profile.userId in selectedMemberUids
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (mode == 0) {
                                    onStartDirectChat(profile)
                                    onDismiss()
                                } else {
                                    if (isChecked) selectedMemberUids.remove(profile.userId)
                                    else if (selectedMemberUids.size < 19) selectedMemberUids.add(profile.userId)
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonogramAvatar(
                                name = profile.displayName,
                                colorIndex = profile.avatarColor.toInt(),
                                size = 40.dp,
                                isVault = isSelf,
                                showOnlineDot = profile.online,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSelf) "${profile.displayName} (Elo Zino Vault)" else profile.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "@${profile.handle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (mode == 1) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked && selectedMemberUids.size < 19) selectedMemberUids.add(profile.userId)
                                        else selectedMemberUids.remove(profile.userId)
                                    }
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (mode == 1) {
                Button(
                    onClick = {
                        val chosen = profiles.filter { it.userId in selectedMemberUids }
                        onCreateGroup(groupName, groupColor, chosen)
                        onDismiss()
                    },
                    enabled = groupName.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("create_group_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Create E2EE Group (${selectedMemberUids.size + 1} member(s))")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun StarredMessagesDialog(
    starredMessages: List<StarredMessage>,
    onOpenChat: (String) -> Unit,
    onUnstar: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val elzinoColors = LocalElzinoColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Filled.Star, contentDescription = null, tint = elzinoColors.goldBadge)
        },
        title = { Text("Starred Messages") },
        text = {
            if (starredMessages.isEmpty()) {
                Text(
                    text = "Long-press any message in a chat and tap Star to bookmark important messages privately here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(starredMessages, key = { it.id }) { star ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenChat(star.chatId)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${star.senderName} • ${star.chatTitle}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = star.preview,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onUnstar(star.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Unstar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
