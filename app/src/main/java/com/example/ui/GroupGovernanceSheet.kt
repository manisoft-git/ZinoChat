package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.example.data.DirectoryProfile
import com.example.data.GroupInvite
import com.example.ui.theme.AvatarPalette

private val GroupSlowModeOptions = listOf(0L to "Off", 5L to "5s", 15L to "15s", 30L to "30s", 60L to "60s")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupGovernanceSheet(
    chatItem: ChatListItem,
    currentUserId: String,
    isManisoftAdmin: Boolean,
    directoryProfiles: List<DirectoryProfile>,
    onUpdateSettings: (name: String, color: Int, description: String, adminOnly: Boolean, slowModeSec: Long) -> Unit,
    onToggleMemberAdmin: (targetUid: String) -> Unit,
    onAddMembers: (List<DirectoryProfile>) -> Unit,
    onRemoveMember: (targetUid: String, targetName: String) -> Unit,
    onLeaveGroup: () -> Unit,
    allowGroupInvites: Boolean = true,
    onLookupGroupInvite: (rawCode: String, onResult: (Result<GroupInvite?>) -> Unit) -> Unit = { _, cb -> cb(Result.success(null)) },
    onCreateOrRotateGroupInvite: (maxUses: Long, durationHours: Long, onResult: (Result<GroupInvite>) -> Unit) -> Unit = { _, _, _ -> },
    onRevokeGroupInvite: (onDone: () -> Unit) -> Unit = { it() },
    onCopyFeedback: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val thread = chatItem.thread
    val isGroupAdmin = thread.isUserGroupAdmin(currentUserId) || isManisoftAdmin
    val effectiveAdmins = thread.effectiveAdminUids
    val directoryByUid = remember(directoryProfiles) { directoryProfiles.associateBy { it.userId } }

    var groupName by remember(thread.id, thread.groupName) { mutableStateOf(thread.groupName?.ifBlank { chatItem.title } ?: chatItem.title) }
    var groupColor by remember(thread.id, thread.groupColor) { mutableIntStateOf((thread.groupColor ?: 0L).toInt().coerceIn(0, AvatarPalette.lastIndex)) }
    var groupDescription by remember(thread.id, thread.groupDescription) { mutableStateOf(thread.groupDescription.orEmpty()) }
    var adminOnly by remember(thread.id, thread.adminOnlyPosting) { mutableStateOf(thread.isAdminOnlyPosting) }
    var slowModeSec by remember(thread.id, thread.groupSlowModeSeconds) { mutableLongStateOf(thread.effectiveGroupSlowModeSeconds) }

    var showAddMembersDialog by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var pendingRemoveTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val availableToAdd = remember(directoryProfiles, thread.participantUids) {
        directoryProfiles.filter { it.userId !in thread.participantUids }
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
                .testTag("group_governance_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MonogramAvatar(
                    name = groupName.ifBlank { chatItem.title },
                    colorIndex = groupColor,
                    size = 56.dp,
                    isGroup = true,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = groupName.ifBlank { chatItem.title },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${thread.participantUids.size} members • ${effectiveAdmins.size} ${if (effectiveAdmins.size == 1) "admin" else "admins"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isGroupAdmin) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Group Name, Color & Description
            if (isGroupAdmin) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 60) groupName = it },
                    label = { Text("Group Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_name_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarPalette.forEachIndexed { idx, color ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (groupColor == idx) Modifier.border(2.5.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable { groupColor = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (groupColor == idx) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected group color",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = groupDescription,
                    onValueChange = { if (it.length <= 280) groupDescription = it },
                    label = { Text("Group Description & Rules") },
                    placeholder = { Text("Add guidelines, meeting links, or topic info…") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_description_input"),
                )
            } else if (!thread.groupDescription.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Group Description",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = thread.groupDescription.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            // Governance Controls Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Announcement Mode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (adminOnly) {
                                    "Locked — only group admins can send messages"
                                } else {
                                    "All members can post messages"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = adminOnly,
                            onCheckedChange = { if (isGroupAdmin) adminOnly = it },
                            enabled = isGroupAdmin,
                            modifier = Modifier.testTag("group_admin_only_switch"),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Group Slow-Mode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GroupSlowModeOptions.forEach { (sec, label) ->
                                FilterChip(
                                    selected = slowModeSec == sec,
                                    onClick = { if (isGroupAdmin) slowModeSec = sec },
                                    enabled = isGroupAdmin,
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("group_slow_mode_$sec"),
                                )
                            }
                        }
                    }

                    if (isGroupAdmin) {
                        Button(
                            onClick = {
                                onUpdateSettings(
                                    groupName.ifBlank { chatItem.title },
                                    groupColor,
                                    groupDescription,
                                    adminOnly,
                                    slowModeSec,
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("group_save_settings_button"),
                        ) {
                            Text("Save Group Settings", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (isGroupAdmin) {
                GroupInvitePassCard(
                    thread = thread,
                    allowGroupInvites = allowGroupInvites,
                    onLookupInvite = onLookupGroupInvite,
                    onCreateOrRotateInvite = onCreateOrRotateGroupInvite,
                    onRevokeInvite = onRevokeGroupInvite,
                    onCopyFeedback = onCopyFeedback,
                )
            }

            // Members Roster Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Members (${thread.participantUids.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (isGroupAdmin && availableToAdd.isNotEmpty()) {
                    TextButton(
                        onClick = { showAddMembersDialog = true },
                        modifier = Modifier.testTag("group_add_member_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Members List
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                thread.participantUids.forEach { uid ->
                    val profile = directoryByUid[uid]
                    val memberName = when {
                        uid == currentUserId -> "You (${profile?.displayName?.ifBlank { "Me" } ?: "Me"})"
                        profile != null && profile.displayName.isNotBlank() -> profile.displayName
                        else -> "Member ${uid.take(6)}"
                    }
                    val isCreator = uid == thread.creatorUid
                    val isAdmin = uid in effectiveAdmins

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonogramAvatar(
                                name = profile?.displayName?.ifBlank { "U" } ?: "U",
                                colorIndex = (profile?.avatarColor ?: 0L).toInt(),
                                size = 38.dp,
                                showOnlineDot = profile?.online == true,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = memberName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isCreator || isAdmin) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isCreator) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text = if (isCreator) "Creator" else "Admin",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isCreator) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSecondaryContainer,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (!profile?.handle.isNullOrBlank()) {
                                    Text(
                                        text = "@${profile?.handle.orEmpty()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (isGroupAdmin && uid != currentUserId && !isCreator) {
                                IconButton(
                                    onClick = { onToggleMemberAdmin(uid) },
                                    modifier = Modifier.testTag("group_toggle_admin_$uid"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AdminPanelSettings,
                                        contentDescription = if (isAdmin) "Demote admin" else "Promote to admin",
                                        tint = if (isAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { pendingRemoveTarget = uid to memberName },
                                    modifier = Modifier.testTag("group_remove_member_$uid"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonRemove,
                                        contentDescription = "Remove member",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Leave Group Action
            if (currentUserId != thread.creatorUid && thread.participantUids.size > 1) {
                OutlinedButton(
                    onClick = { showLeaveConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("group_leave_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Leave Group", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showAddMembersDialog) {
        var selectedUids by remember { mutableStateOf<Set<String>>(emptySet()) }
        AlertDialog(
            onDismissRequest = { showAddMembersDialog = false },
            title = { Text("Add Members") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(availableToAdd, key = { it.userId }) { user ->
                        val checked = user.userId in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedUids = if (checked) selectedUids - user.userId else selectedUids + user.userId
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedUids = if (checked) selectedUids - user.userId else selectedUids + user.userId
                                },
                            )
                            Spacer(Modifier.width(6.dp))
                            MonogramAvatar(
                                name = user.displayName.ifBlank { "Elzi" },
                                colorIndex = user.avatarColor.toInt(),
                                size = 34.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName.ifBlank { "Elzi User" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (user.handle.isNotBlank()) {
                                    Text(
                                        text = "@${user.handle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedUids.isNotEmpty(),
                    onClick = {
                        val chosen = availableToAdd.filter { it.userId in selectedUids }
                        onAddMembers(chosen)
                        showAddMembersDialog = false
                    },
                ) {
                    Text("Add (${selectedUids.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMembersDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    pendingRemoveTarget?.let { (uid, name) ->
        AlertDialog(
            onDismissRequest = { pendingRemoveTarget = null },
            title = { Text("Remove Member?") },
            text = { Text("Remove $name from ${groupName.ifBlank { chatItem.title }}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveMember(uid, name)
                        pendingRemoveTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("Leave Group?") },
            text = { Text("You will stop receiving encrypted messages from ${groupName.ifBlank { chatItem.title }}.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirm = false
                        onDismiss()
                        onLeaveGroup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) {
                    Text("Stay")
                }
            },
        )
    }
}
