package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatThread
import com.example.data.DirectoryProfile
import com.example.data.GroupInvite
import com.example.data.formatGroupInviteCode

private val AdminGroupSlowModes = listOf(0L to "Off", 5L to "5s", 15L to "15s", 30L to "30s", 60L to "60s")

/**
 * Sapphire-Blue Mani$oft Owner Command Center tab for real-time oversight and moderation
 * of all encrypted Elzi group chats (private 1:1 DMs remain strictly zero-access).
 */
@Composable
fun ManisoftGroupsTab(
    groups: List<ChatThread>,
    allUsers: List<DirectoryProfile>,
    isOwnerAdmin: Boolean,
    groupInvites: List<GroupInvite> = emptyList(),
    onToggleGroupLock: (ChatThread, Boolean) -> Unit,
    onSetGroupSlowMode: (ChatThread, Long) -> Unit,
    onRemoveMember: (ChatThread, String, String) -> Unit,
    onRevokeGroupInvite: (ChatThread, GroupInvite?) -> Unit = { _, _ -> },
    onDissolveGroup: (ChatThread) -> Unit,
    onMessageUserOfficial: (DirectoryProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("all") } // all, locked, slow, invite
    var inspectGroup by remember { mutableStateOf<ChatThread?>(null) }
    var dissolveConfirmGroup by remember { mutableStateOf<ChatThread?>(null) }

    val usersByUid = remember(allUsers) { allUsers.associateBy { it.userId } }
    val activeInviteByChatId = remember(groupInvites) {
        groupInvites
            .filter { it.isUsableAt() }
            .groupBy { it.chatId }
            .mapValues { (_, list) -> list.maxByOrNull { it.createdAtMs } }
    }
    val filteredGroups = remember(groups, searchQuery, filterMode, activeInviteByChatId) {
        val q = searchQuery.trim()
        groups.filter { g ->
            val hasInvite = !g.inviteCode.isNullOrBlank() || activeInviteByChatId[g.id] != null
            val matchesFilter = when (filterMode) {
                "locked" -> g.isAdminOnlyPosting
                "slow" -> g.effectiveGroupSlowModeSeconds > 0L
                "invite" -> hasInvite
                else -> true
            }
            val title = g.groupName?.ifBlank { g.peerName } ?: g.peerName
            val matchesQuery = q.isEmpty() ||
                title.contains(q, ignoreCase = true) ||
                g.groupDescription.orEmpty().contains(q, ignoreCase = true) ||
                g.inviteCode.orEmpty().contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val lockedCount = remember(groups) { groups.count { it.isAdminOnlyPosting } }
    val slowCount = remember(groups) { groups.count { it.effectiveGroupSlowModeSeconds > 0L } }
    val withInviteCount = remember(groups, activeInviteByChatId) {
        groups.count { !it.inviteCode.isNullOrBlank() || activeInviteByChatId[it.id] != null }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_groups_tab"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = ManisoftBluePalette.SkyCyan,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Group Governance Oversight",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${groups.size} groups • $lockedCount locked • $slowCount slow-mode • 1:1 DMs remain private",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { if (it.length <= 60) searchQuery = it },
                placeholder = { Text("Search groups by name or description…") },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = ManisoftBluePalette.SkyCyan)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = ManisoftBluePalette.TextPrimary,
                    unfocusedTextColor = ManisoftBluePalette.TextPrimary,
                    focusedBorderColor = ManisoftBluePalette.SkyCyan,
                    unfocusedBorderColor = ManisoftBluePalette.BorderBlue,
                    focusedContainerColor = ManisoftBluePalette.CardNavy,
                    unfocusedContainerColor = ManisoftBluePalette.CardNavy,
                    focusedPlaceholderColor = ManisoftBluePalette.TextSecondary,
                    unfocusedPlaceholderColor = ManisoftBluePalette.TextSecondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_groups_search_input"),
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    Triple("all", "All (${groups.size})", ManisoftBluePalette.RoyalBlue),
                    Triple("locked", "Locked ($lockedCount)", ManisoftBluePalette.WarningAmber),
                    Triple("slow", "Slow-Mode ($slowCount)", ManisoftBluePalette.SkyCyan),
                    Triple("invite", "With Invite ($withInviteCount)", ManisoftBluePalette.OnlineGreen),
                ).forEach { (key, label, accent) ->
                    val selected = filterMode == key
                    Surface(
                        onClick = { filterMode = key },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent.copy(alpha = 0.28f) else ManisoftBluePalette.CardNavy,
                        border = BorderStroke(1.dp, if (selected) accent else ManisoftBluePalette.BorderBlue),
                        modifier = Modifier.testTag("admin_groups_filter_$key"),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) ManisoftBluePalette.TextPrimary else ManisoftBluePalette.TextSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        if (filteredGroups.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (!isOwnerAdmin) {
                            "Sign in with the verified Mani\$oft owner email to oversee platform groups."
                        } else if (groups.isEmpty()) {
                            "No group chats exist on Elzi yet."
                        } else {
                            "No groups match your current filter."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ManisoftBluePalette.TextSecondary,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(filteredGroups, key = { it.id }) { group ->
                val title = group.groupName?.ifBlank { group.peerName } ?: group.peerName.ifBlank { "Elzi Group" }
                val locked = group.isAdminOnlyPosting
                val slowSec = group.effectiveGroupSlowModeSeconds
                val adminsCount = group.effectiveAdminUids.size

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(
                        1.dp,
                        if (locked) ManisoftBluePalette.WarningAmber.copy(alpha = 0.7f)
                        else ManisoftBluePalette.BorderBlue,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_group_card_${group.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonogramAvatar(
                                name = title,
                                colorIndex = (group.groupColor ?: 0L).toInt(),
                                size = 44.dp,
                                isGroup = true,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ManisoftBluePalette.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${group.participantUids.size} members • $adminsCount ${if (adminsCount == 1) "admin" else "admins"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ManisoftBluePalette.TextSecondary,
                                )
                            }
                            if (locked) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ManisoftBluePalette.WarningAmber.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        text = "LOCKED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ManisoftBluePalette.WarningAmber,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        if (!group.groupDescription.isNullOrBlank()) {
                            Text(
                                text = group.groupDescription.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = ManisoftBluePalette.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        val activePass = activeInviteByChatId[group.id]
                        val inviteCodeStr = activePass?.code?.ifBlank { group.inviteCode } ?: group.inviteCode.orEmpty()
                        if (inviteCodeStr.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ManisoftBluePalette.ElevatedNavy,
                                border = BorderStroke(1.dp, ManisoftBluePalette.OnlineGreen.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_group_invite_badge_${group.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Key,
                                        contentDescription = null,
                                        tint = ManisoftBluePalette.OnlineGreen,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Invite Pass: ${formatGroupInviteCode(inviteCodeStr)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ManisoftBluePalette.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = activePass?.let { inv ->
                                                "${formatInviteSeatUsage(inv.usesCount, inv.maxUses)} • ${formatInviteExpiryShort(inv.expiresAtMs)}"
                                            } ?: "Active group invite pass",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ManisoftBluePalette.TextSecondary,
                                        )
                                    }
                                    if (isOwnerAdmin) {
                                        TextButton(
                                            onClick = { onRevokeGroupInvite(group, activePass) },
                                            modifier = Modifier.testTag("admin_group_revoke_invite_${group.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.LinkOff,
                                                contentDescription = null,
                                                tint = ManisoftBluePalette.AlertCrimson,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "Revoke",
                                                color = ManisoftBluePalette.AlertCrimson,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Quick Slow-Mode Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = ManisoftBluePalette.SkyCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Slow:",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.TextSecondary,
                            )
                            AdminGroupSlowModes.forEach { (sec, label) ->
                                val active = slowSec == sec
                                Surface(
                                    onClick = { if (isOwnerAdmin) onSetGroupSlowMode(group, sec) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) ManisoftBluePalette.RoyalBlue else ManisoftBluePalette.ElevatedNavy,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) ManisoftBluePalette.SkyCyan else ManisoftBluePalette.BorderBlue,
                                    ),
                                    modifier = Modifier.testTag("admin_group_slow_${group.id}_$sec"),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color.White else ManisoftBluePalette.TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }

                        // Primary Governance Action Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { if (isOwnerAdmin) onToggleGroupLock(group, !locked) },
                                enabled = isOwnerAdmin,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (locked) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.WarningAmber,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_group_lock_btn_${group.id}"),
                            ) {
                                Icon(
                                    imageVector = if (locked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (locked) "Unlock" else "Lock",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            OutlinedButton(
                                onClick = { inspectGroup = group },
                                border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_group_members_btn_${group.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.People,
                                    contentDescription = null,
                                    tint = ManisoftBluePalette.SkyCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Members",
                                    color = ManisoftBluePalette.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            IconButton(
                                onClick = { if (isOwnerAdmin) dissolveConfirmGroup = group },
                                enabled = isOwnerAdmin,
                                modifier = Modifier.testTag("admin_group_dissolve_btn_${group.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteForever,
                                    contentDescription = "Dissolve Group",
                                    tint = ManisoftBluePalette.AlertCrimson,
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    inspectGroup?.let { group ->
        val latestGroup = groups.firstOrNull { it.id == group.id } ?: group
        val groupTitle = latestGroup.groupName?.ifBlank { latestGroup.peerName } ?: latestGroup.peerName
        val admins = latestGroup.effectiveAdminUids
        AlertDialog(
            onDismissRequest = { inspectGroup = null },
            containerColor = ManisoftBluePalette.CardNavy,
            titleContentColor = ManisoftBluePalette.TextPrimary,
            textContentColor = ManisoftBluePalette.TextSecondary,
            icon = { Icon(Icons.Filled.Campaign, contentDescription = null, tint = ManisoftBluePalette.SkyCyan) },
            title = { Text("$groupTitle • Members (${latestGroup.participantUids.size})") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(latestGroup.participantUids, key = { it }) { uid ->
                        val profile = usersByUid[uid]
                        val displayName = profile?.displayName?.ifBlank { "Elzi User" } ?: "User ${uid.take(6)}"
                        val isCreator = uid == latestGroup.creatorUid
                        val isAdmin = uid in admins
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ManisoftBluePalette.ElevatedNavy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ManisoftBluePalette.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = when {
                                            isCreator -> "Group Creator"
                                            isAdmin -> "Group Admin"
                                            else -> "Member"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAdmin) ManisoftBluePalette.SkyCyan else ManisoftBluePalette.TextSecondary,
                                    )
                                }
                                if (profile != null) {
                                    IconButton(onClick = {
                                        inspectGroup = null
                                        onMessageUserOfficial(profile)
                                    }) {
                                        Icon(
                                            imageVector = Icons.Filled.Send,
                                            contentDescription = "Message as Official",
                                            tint = ManisoftBluePalette.SkyCyan,
                                        )
                                    }
                                }
                                if (isOwnerAdmin && !isCreator && latestGroup.participantUids.size > 1) {
                                    IconButton(onClick = { onRemoveMember(latestGroup, uid, displayName) }) {
                                        Icon(
                                            imageVector = Icons.Filled.PersonRemove,
                                            contentDescription = "Remove from Group",
                                            tint = ManisoftBluePalette.AlertCrimson,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectGroup = null }) {
                    Text("Close", color = ManisoftBluePalette.SkyCyan)
                }
            },
        )
    }

    dissolveConfirmGroup?.let { group ->
        val groupTitle = group.groupName?.ifBlank { group.peerName } ?: group.peerName
        AlertDialog(
            onDismissRequest = { dissolveConfirmGroup = null },
            containerColor = ManisoftBluePalette.CardNavy,
            titleContentColor = ManisoftBluePalette.TextPrimary,
            textContentColor = ManisoftBluePalette.TextSecondary,
            title = { Text("Dissolve Group?") },
            text = {
                Text(
                    "Permanently delete \"$groupTitle\" (${group.participantUids.size} members)? This action is recorded in the Mani\$oft Governance Audit Log."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDissolveGroup(group)
                        dissolveConfirmGroup = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.AlertCrimson),
                ) {
                    Text("Dissolve Group", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { dissolveConfirmGroup = null }) {
                    Text("Cancel", color = ManisoftBluePalette.TextSecondary)
                }
            },
        )
    }
}
