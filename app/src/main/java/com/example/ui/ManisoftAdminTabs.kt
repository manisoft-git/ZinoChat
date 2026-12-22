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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminAuditEvent
import com.example.data.DirectoryProfile
import com.example.data.ElziMessageFormatter
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.PlatformConfig
import com.example.data.REPORT_ALSO_BLOCKED_TAG
import com.example.data.UserReport
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ManisoftUsersTab(
    users: List<DirectoryProfile>,
    currentUserId: String,
    isOwnerAdmin: Boolean,
    suspendedUids: List<String>,
    reports: List<UserReport>,
    onMessageOfficial: (DirectoryProfile) -> Unit,
    onBroadcastFiltered: (List<DirectoryProfile>, String) -> Unit,
    onToggleVisibility: (DirectoryProfile) -> Unit,
    onToggleSuspension: (DirectoryProfile) -> Unit,
    onUnfreezeAllUsers: () -> Unit = {},
    onDeleteUser: (DirectoryProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) } // 0=All, 1=Online, 2=Private, 3=Suspended, 4=Phone Linked
    var confirmDeleteUser by remember { mutableStateOf<DirectoryProfile?>(null) }
    var confirmUnfreezeAll by remember { mutableStateOf(false) }
    var inspectedUser by remember { mutableStateOf<DirectoryProfile?>(null) }
    var showCohortBroadcastDialog by remember { mutableStateOf(false) }
    var cohortBroadcastDraft by remember { mutableStateOf("") }

    val suspendedSet = remember(suspendedUids) { suspendedUids.toSet() }
    val reportsCountByUid = remember(reports) { reports.groupingBy { it.reportedUid }.eachCount() }

    val filtered = remember(users, search, filter, suspendedSet) {
        val q = search.trim().lowercase()
        users.filter { u ->
            val matchesFilter = when (filter) {
                1 -> u.online
                2 -> !u.discoverable
                3 -> u.userId in suspendedSet
                4 -> u.hasLinkedPhone
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                u.displayName.lowercase().contains(q) ||
                u.handle.lowercase().contains(q) ||
                u.userId.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search users by name, @handle, or UID…", color = ManisoftBluePalette.TextSecondary) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ManisoftBluePalette.SkyCyan) },
                singleLine = true,
                colors = manisoftBlueTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_users_search"),
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "All (${users.size})",
                    "Online",
                    "Private (${users.count { !it.discoverable }})",
                    "Suspended (${suspendedSet.size})",
                    "Phone (${users.count { it.hasLinkedPhone }})",
                ).forEachIndexed { idx, title ->
                    FilterChip(
                        selected = filter == idx,
                        onClick = { filter = idx },
                        label = { Text(title) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (idx == 3) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.RoyalBlue,
                            selectedLabelColor = Color.White,
                            containerColor = ManisoftBluePalette.CardNavy,
                            labelColor = ManisoftBluePalette.TextSecondary,
                        ),
                        modifier = Modifier.testTag("admin_users_filter_$idx"),
                    )
                }
            }
        }

        val filteredCohortTargets = filtered.filter { it.userId != currentUserId }
        if (isOwnerAdmin && filteredCohortTargets.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = { showCohortBroadcastDialog = true },
                    border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_cohort_broadcast_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = ManisoftBluePalette.SkyCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Broadcast as $OFFICIAL_ADMIN_SENDER to Filtered (${filteredCohortTargets.size})",
                        color = ManisoftBluePalette.SkyCyan,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (isOwnerAdmin && suspendedSet.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = { confirmUnfreezeAll = true },
                    border = BorderStroke(1.dp, ManisoftBluePalette.OnlineGreen.copy(alpha = 0.75f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_unfreeze_all_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockOpen,
                        contentDescription = null,
                        tint = ManisoftBluePalette.OnlineGreen,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Unfreeze All Frozen Accounts (${suspendedSet.size})",
                        color = ManisoftBluePalette.OnlineGreen,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Text(
                    text = "No matching Elzi accounts found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ManisoftBluePalette.TextSecondary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else {
            items(filtered, key = { it.userId }) { user ->
                val isSelf = user.userId == currentUserId
                val isFrozen = user.userId in suspendedSet
                val reportCount = reportsCountByUid[user.userId] ?: 0

                Surface(
                    onClick = { inspectedUser = user },
                    shape = RoundedCornerShape(18.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isFrozen -> ManisoftBluePalette.AlertCrimson.copy(alpha = 0.8f)
                            !user.discoverable -> ManisoftBluePalette.WarningAmber.copy(alpha = 0.55f)
                            else -> ManisoftBluePalette.BorderBlue
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_user_card_${user.userId}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isFrozen) ManisoftBluePalette.AlertCrimson.copy(alpha = 0.25f)
                                        else ManisoftBluePalette.RoyalBlue.copy(alpha = 0.25f)
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = user.displayName.take(1).uppercase().ifBlank { "E" },
                                    color = if (isFrozen) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.SkyCyan,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = user.displayName + if (isSelf) " (Owner)" else "",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ManisoftBluePalette.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (user.online) ManisoftBluePalette.OnlineGreen
                                                else ManisoftBluePalette.TextSecondary.copy(alpha = 0.4f)
                                            )
                                    )
                                    if (isFrozen) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ManisoftBluePalette.AlertCrimson.copy(alpha = 0.22f),
                                        ) {
                                            Text(
                                                text = "FROZEN",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ManisoftBluePalette.AlertCrimson,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    if (reportCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ManisoftBluePalette.WarningAmber.copy(alpha = 0.22f),
                                        ) {
                                            Text(
                                                text = "$reportCount ${if (reportCount == 1) "FLAG" else "FLAGS"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ManisoftBluePalette.WarningAmber,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                    if (user.hasLinkedPhone) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ManisoftBluePalette.OnlineGreen.copy(alpha = 0.2f),
                                        ) {
                                            Text(
                                                text = "PHONE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ManisoftBluePalette.OnlineGreen,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "@${user.handle} • ${if (user.discoverable) "Public" else "Private (Contacts Only)"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (user.discoverable) ManisoftBluePalette.SkyCyan else ManisoftBluePalette.WarningAmber,
                                )
                            }
                            IconButton(
                                onClick = { inspectedUser = user },
                                modifier = Modifier.testTag("admin_inspect_user_${user.userId}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonSearch,
                                    contentDescription = "Inspect user dossier",
                                    tint = ManisoftBluePalette.SkyCyan,
                                )
                            }
                        }

                        if (user.statusBio.isNotBlank()) {
                            Text(
                                text = user.statusBio,
                                style = MaterialTheme.typography.bodySmall,
                                color = ManisoftBluePalette.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Text(
                            text = "Key: ${user.keyFingerprint.take(28)}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary.copy(alpha = 0.8f),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onMessageOfficial(user) },
                                colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Msg Official", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (isOwnerAdmin && !isSelf) {
                                OutlinedButton(
                                    onClick = { onToggleSuspension(user) },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isFrozen) ManisoftBluePalette.OnlineGreen.copy(alpha = 0.75f)
                                        else ManisoftBluePalette.WarningAmber.copy(alpha = 0.75f),
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("admin_freeze_user_${user.userId}"),
                                ) {
                                    Icon(
                                        imageVector = if (isFrozen) Icons.Filled.LockOpen else Icons.Filled.Block,
                                        contentDescription = if (isFrozen) "Unfreeze account" else "Freeze account",
                                        tint = if (isFrozen) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.WarningAmber,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onToggleVisibility(user) },
                                    border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (user.discoverable) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (user.discoverable) "Hide user" else "Restore user",
                                        tint = ManisoftBluePalette.SkyCyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                OutlinedButton(
                                    onClick = { confirmDeleteUser = user },
                                    border = BorderStroke(1.dp, ManisoftBluePalette.AlertCrimson.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteForever,
                                        contentDescription = "Delete user",
                                        tint = ManisoftBluePalette.AlertCrimson,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    inspectedUser?.let { target ->
        val isSelf = target.userId == currentUserId
        val isFrozen = target.userId in suspendedSet
        val reportCount = reportsCountByUid[target.userId] ?: 0
        ManisoftUserInspectorDialog(
            user = target,
            isSelf = isSelf,
            isOwnerAdmin = isOwnerAdmin,
            isFrozen = isFrozen,
            reportCount = reportCount,
            onMessageOfficial = {
                inspectedUser = null
                onMessageOfficial(target)
            },
            onToggleSuspension = {
                onToggleSuspension(target)
                inspectedUser = null
            },
            onToggleVisibility = {
                onToggleVisibility(target)
                inspectedUser = null
            },
            onRequestDelete = {
                inspectedUser = null
                confirmDeleteUser = target
            },
            onDismiss = { inspectedUser = null },
        )
    }

    confirmDeleteUser?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteUser = null },
            containerColor = ManisoftBluePalette.CardNavy,
            title = { Text("Delete ${target.displayName}?", color = ManisoftBluePalette.TextPrimary) },
            text = {
                Text(
                    text = "This permanently removes @${target.handle}'s directory listing and Elzi account record. This action cannot be undone.",
                    color = ManisoftBluePalette.TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(target)
                        confirmDeleteUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.AlertCrimson),
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteUser = null }) {
                    Text("Cancel", color = ManisoftBluePalette.TextSecondary)
                }
            },
        )
    }

    if (showCohortBroadcastDialog) {
        val targets = filtered.filter { it.userId != currentUserId }
        AlertDialog(
            onDismissRequest = { showCohortBroadcastDialog = false },
            containerColor = ManisoftBluePalette.CardNavy,
            title = {
                Column {
                    Text(
                        text = "Broadcast to ${targets.size} Filtered Users",
                        color = ManisoftBluePalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Sender: $OFFICIAL_ADMIN_SENDER",
                        style = MaterialTheme.typography.labelSmall,
                        color = ManisoftBluePalette.SkyCyan,
                    )
                }
            },
            text = {
                OutlinedTextField(
                    value = cohortBroadcastDraft,
                    onValueChange = { if (it.length <= 1500) cohortBroadcastDraft = it },
                    label = { Text("Targeted official notice") },
                    minLines = 2,
                    maxLines = 4,
                    colors = manisoftBlueTextFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (cohortBroadcastDraft.isNotBlank() && targets.isNotEmpty()) {
                            onBroadcastFiltered(targets, cohortBroadcastDraft)
                            cohortBroadcastDraft = ""
                            showCohortBroadcastDialog = false
                        }
                    },
                    enabled = cohortBroadcastDraft.isNotBlank() && targets.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                ) {
                    Text("Send to ${targets.size}")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCohortBroadcastDialog = false }) {
                    Text("Cancel", color = ManisoftBluePalette.TextSecondary)
                }
            },
        )
    }

    if (confirmUnfreezeAll) {
        AlertDialog(
            onDismissRequest = { confirmUnfreezeAll = false },
            containerColor = ManisoftBluePalette.CardNavy,
            title = {
                Text(
                    text = "Unfreeze All ${suspendedSet.size} Accounts?",
                    color = ManisoftBluePalette.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "This immediately restores messaging, stories, and calling privileges for every currently frozen user and records an audit event.",
                    color = ManisoftBluePalette.TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUnfreezeAllUsers()
                        confirmUnfreezeAll = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ManisoftBluePalette.OnlineGreen,
                        contentColor = Color.Black,
                    ),
                ) {
                    Text("Restore All", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnfreezeAll = false }) {
                    Text("Cancel", color = ManisoftBluePalette.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ManisoftUserInspectorDialog(
    user: DirectoryProfile,
    isSelf: Boolean,
    isOwnerAdmin: Boolean,
    isFrozen: Boolean,
    reportCount: Int,
    onMessageOfficial: () -> Unit,
    onToggleSuspension: () -> Unit,
    onToggleVisibility: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ManisoftBluePalette.CardNavy,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonSearch,
                        contentDescription = null,
                        tint = ManisoftBluePalette.SkyCyan,
                    )
                    Text(
                        text = user.displayName,
                        color = ManisoftBluePalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "@${user.handle} • Executive User Dossier",
                    style = MaterialTheme.typography.labelSmall,
                    color = ManisoftBluePalette.SkyCyan,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ManisoftBluePalette.ElevatedNavy,
                    border = BorderStroke(
                        1.dp,
                        if (isFrozen) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.BorderBlue,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        InspectorRow(
                            label = "Standing",
                            value = if (isFrozen) "FROZEN (Blocked Globally)" else "ACTIVE",
                            valueColor = if (isFrozen) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.OnlineGreen,
                        )
                        InspectorRow(
                            label = "Presence",
                            value = if (user.online) "Online now" else "Offline",
                            valueColor = if (user.online) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.TextSecondary,
                        )
                        InspectorRow(
                            label = "Directory",
                            value = if (user.discoverable) "Visible" else "Hidden",
                            valueColor = if (user.discoverable) ManisoftBluePalette.SkyCyan else ManisoftBluePalette.WarningAmber,
                        )
                        InspectorRow(
                            label = "Safety Reports",
                            value = reportCount.toString(),
                            valueColor = if (reportCount > 0) ManisoftBluePalette.WarningAmber else ManisoftBluePalette.TextPrimary,
                        )
                        InspectorRow(
                            label = "UID",
                            value = user.userId.take(18),
                            valueColor = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
                if (user.statusBio.isNotBlank()) {
                    Text(
                        text = "Bio: ${user.statusBio}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ManisoftBluePalette.TextPrimary,
                    )
                }
                Text(
                    text = "E2EE Key: ${user.keyFingerprint.ifBlank { "Pending handshake" }}",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = ManisoftBluePalette.TextSecondary,
                )

                Button(
                    onClick = onMessageOfficial,
                    colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Message as $OFFICIAL_ADMIN_SENDER", fontWeight = FontWeight.Bold)
                }

                if (isOwnerAdmin && !isSelf) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onToggleSuspension,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFrozen) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.WarningAmber,
                                contentColor = Color.Black,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (isFrozen) "Unfreeze" else "Freeze", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onToggleVisibility,
                            border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (user.discoverable) "Hide" else "Restore",
                                color = ManisoftBluePalette.SkyCyan,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onRequestDelete,
                        border = BorderStroke(1.dp, ManisoftBluePalette.AlertCrimson.copy(alpha = 0.8f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteForever,
                            contentDescription = null,
                            tint = ManisoftBluePalette.AlertCrimson,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Account Permanently", color = ManisoftBluePalette.AlertCrimson)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ManisoftBluePalette.SkyCyan)
            }
        },
    )
}

@Composable
private fun InspectorRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ManisoftBluePalette.TextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = valueColor,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun ManisoftReportsTab(
    reports: List<UserReport>,
    users: List<DirectoryProfile>,
    isOwnerAdmin: Boolean,
    suspendedUids: List<String>,
    onMessageUserOfficial: (DirectoryProfile) -> Unit,
    onToggleUserSuspension: (DirectoryProfile) -> Unit,
    onUpdateStatus: (String, String, String?) -> Unit,
    onDeleteReport: (String) -> Unit,
    onDeleteReportedUser: (DirectoryProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    var statusFilter by remember { mutableStateOf("open") }
    var pendingDeleteTarget by remember { mutableStateOf<DirectoryProfile?>(null) }

    val usersByUid = remember(users) { users.associateBy { it.userId } }
    val filtered = remember(reports, statusFilter) {
        if (statusFilter == "all") reports else reports.filter { it.status == statusFilter }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            val openCount = reports.count { it.status == "open" }
            val blockedEscalations = reports.count { REPORT_ALSO_BLOCKED_TAG in it.details }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(
                    1.dp,
                    if (blockedEscalations > 0) ManisoftBluePalette.AlertCrimson.copy(alpha = 0.6f)
                    else ManisoftBluePalette.BorderBlue,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_reports_safety_telemetry"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("OPEN", style = MaterialTheme.typography.labelSmall, color = ManisoftBluePalette.TextSecondary)
                        Text(
                            text = "$openCount",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (openCount > 0) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.OnlineGreen,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("BLOCKED ESCALATIONS", style = MaterialTheme.typography.labelSmall, color = ManisoftBluePalette.TextSecondary)
                        Text(
                            text = "$blockedEscalations",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (blockedEscalations > 0) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.SkyCyan,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("FROZEN USERS", style = MaterialTheme.typography.labelSmall, color = ManisoftBluePalette.TextSecondary)
                        Text(
                            text = "${suspendedUids.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (suspendedUids.isNotEmpty()) ManisoftBluePalette.WarningAmber else ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("open" to "Open", "resolved" to "Resolved", "dismissed" to "Dismissed", "all" to "All").forEach { (key, label) ->
                    val count = if (key == "all") reports.size else reports.count { it.status == key }
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text("$label ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ManisoftBluePalette.RoyalBlue,
                            selectedLabelColor = Color.White,
                            containerColor = ManisoftBluePalette.CardNavy,
                            labelColor = ManisoftBluePalette.TextSecondary,
                        ),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = ManisoftBluePalette.OnlineGreen,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = "No $statusFilter user reports",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Reports filed by users against accounts or messages appear here instantly in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { report ->
                val badgeColor = when (report.status) {
                    "open" -> ManisoftBluePalette.AlertCrimson
                    "resolved" -> ManisoftBluePalette.OnlineGreen
                    else -> ManisoftBluePalette.TextSecondary
                }
                val reportedProfile = usersByUid[report.reportedUid] ?: DirectoryProfile(
                    userId = report.reportedUid,
                    displayName = report.reportedName,
                )
                val reporterProfile = usersByUid[report.reporterUid] ?: DirectoryProfile(
                    userId = report.reporterUid,
                    displayName = report.reporterName,
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Flag,
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = report.reason,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ManisoftBluePalette.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeColor.copy(alpha = 0.2f),
                            ) {
                                Text(
                                    text = report.status.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        Text(
                            text = "Reported: ${report.reportedName}  •  By: ${report.reporterName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ManisoftBluePalette.SkyCyan,
                        )

                        if (REPORT_ALSO_BLOCKED_TAG in report.details) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ManisoftBluePalette.AlertCrimson.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, ManisoftBluePalette.AlertCrimson.copy(alpha = 0.65f)),
                                modifier = Modifier.testTag("report_blocked_escalation_badge_${report.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Block,
                                        contentDescription = null,
                                        tint = ManisoftBluePalette.AlertCrimson,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "HIGH SEVERITY • REPORTER BLOCKED USER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ManisoftBluePalette.AlertCrimson,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        if (report.details.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ManisoftBluePalette.ElevatedNavy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = report.details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ManisoftBluePalette.TextPrimary,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        if (!report.adminNote.isNullOrBlank()) {
                            Text(
                                text = "Admin note: ${report.adminNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.OnlineGreen,
                            )
                        }

                        if (isOwnerAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Button(
                                    onClick = { onMessageUserOfficial(reportedProfile) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Warn Reported", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { onMessageUserOfficial(reporterProfile) },
                                    border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Reply Reporter", color = ManisoftBluePalette.SkyCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (report.status == "open") {
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(report.id, "resolved", "Handled by $OFFICIAL_ADMIN_SENDER") },
                                        border = BorderStroke(1.dp, ManisoftBluePalette.OnlineGreen.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Filled.DoneAll, contentDescription = null, tint = ManisoftBluePalette.OnlineGreen, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Resolve", color = ManisoftBluePalette.OnlineGreen)
                                    }
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(report.id, "dismissed", "Dismissed by admin") },
                                        border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Dismiss", color = ManisoftBluePalette.TextSecondary)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onDeleteReport(report.id) },
                                        border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Delete Log", color = ManisoftBluePalette.TextSecondary)
                                    }
                                }
                                if (usersByUid.containsKey(report.reportedUid)) {
                                    val isReportedFrozen = report.reportedUid in suspendedUids
                                    OutlinedButton(
                                        onClick = { onToggleUserSuspension(reportedProfile) },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isReportedFrozen) ManisoftBluePalette.OnlineGreen.copy(alpha = 0.75f)
                                            else ManisoftBluePalette.WarningAmber.copy(alpha = 0.75f),
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isReportedFrozen) Icons.Filled.LockOpen else Icons.Filled.Block,
                                            contentDescription = if (isReportedFrozen) "Unfreeze reported user" else "Freeze reported user",
                                            tint = if (isReportedFrozen) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.WarningAmber,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { pendingDeleteTarget = reportedProfile },
                                        border = BorderStroke(1.dp, ManisoftBluePalette.AlertCrimson.copy(alpha = 0.75f)),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Icon(Icons.Filled.PersonOff, contentDescription = "Delete reported user", tint = ManisoftBluePalette.AlertCrimson, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    pendingDeleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTarget = null },
            containerColor = ManisoftBluePalette.CardNavy,
            title = { Text("Delete Reported User?", color = ManisoftBluePalette.TextPrimary) },
            text = {
                Text(
                    text = "Permanently remove ${target.displayName} from Elzi directory and accounts?",
                    color = ManisoftBluePalette.TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReportedUser(target)
                        pendingDeleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.AlertCrimson),
                ) {
                    Text("Delete User")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTarget = null }) {
                    Text("Cancel", color = ManisoftBluePalette.TextSecondary)
                }
            },
        )
    }
}

@Composable
fun ManisoftOfficialCommsTab(
    users: List<DirectoryProfile>,
    currentUserId: String,
    onSendOfficialMessage: (DirectoryProfile, String) -> Unit,
    onBroadcastOfficialMessage: (List<DirectoryProfile>, String) -> Unit,
    onPostOfficialStatus: (String, Int, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val recipientList = remember(users, currentUserId) { users.filter { it.userId != currentUserId } }
    var selectedRecipientUid by remember(recipientList) { mutableStateOf(recipientList.firstOrNull()?.userId ?: "") }
    var directMessageText by remember { mutableStateOf("") }
    var broadcastText by remember { mutableStateOf("") }
    var officialStoryText by remember { mutableStateOf("") }
    var officialStoryHours by remember { mutableStateOf(24L) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Direct Official Message as ELZI| • |MANI$OFT
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Verified, contentDescription = null, tint = ManisoftBluePalette.SkyCyan, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Direct Message as $OFFICIAL_ADMIN_SENDER",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (recipientList.isEmpty()) {
                        Text(
                            text = "No other users registered yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recipientList.forEach { user ->
                                FilterChip(
                                    selected = selectedRecipientUid == user.userId,
                                    onClick = { selectedRecipientUid = user.userId },
                                    label = { Text(user.displayName, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ManisoftBluePalette.RoyalBlue,
                                        selectedLabelColor = Color.White,
                                        containerColor = ManisoftBluePalette.ElevatedNavy,
                                        labelColor = ManisoftBluePalette.TextSecondary,
                                    ),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = directMessageText,
                            onValueChange = { if (it.length <= 1500) directMessageText = it },
                            label = { Text("Official encrypted message") },
                            minLines = 2,
                            maxLines = 4,
                            colors = manisoftBlueTextFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_official_dm_input"),
                        )
                        Button(
                            onClick = {
                                val target = recipientList.firstOrNull { it.userId == selectedRecipientUid }
                                if (target != null && directMessageText.isNotBlank()) {
                                    onSendOfficialMessage(target, directMessageText)
                                    directMessageText = ""
                                }
                            },
                            enabled = directMessageText.isNotBlank() && selectedRecipientUid.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_official_dm_send"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send as $OFFICIAL_ADMIN_SENDER", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Global Official Broadcast to ALL Users
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = ManisoftBluePalette.SkyCyan, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Global Official Broadcast (${recipientList.size} users)",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "Delivers an encrypted official notice from $OFFICIAL_ADMIN_SENDER to every user's inbox.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ManisoftBluePalette.TextSecondary,
                    )
                    OutlinedTextField(
                        value = broadcastText,
                        onValueChange = { if (it.length <= 1500) broadcastText = it },
                        label = { Text("Announcement to all Elzi users") },
                        minLines = 2,
                        maxLines = 4,
                        colors = manisoftBlueTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            if (broadcastText.isNotBlank()) {
                                onBroadcastOfficialMessage(recipientList, broadcastText)
                                broadcastText = ""
                            }
                        },
                        enabled = broadcastText.isNotBlank() && recipientList.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Broadcast to All Users", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Official Global Story in Updates (6h / 24h / 48h)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Post Official $OFFICIAL_ADMIN_SENDER Story",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${officialStoryText.length}/400",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6L to "6 Hours", 24L to "24 Hours", 48L to "48 Hours").forEach { (hrs, label) ->
                            FilterChip(
                                selected = officialStoryHours == hrs,
                                onClick = { officialStoryHours = hrs },
                                label = { Text(label) },
                                modifier = Modifier.testTag("admin_official_story_ttl_$hrs"),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = officialStoryText,
                        onValueChange = { if (it.length <= 400) officialStoryText = it },
                        label = { Text("Verified global announcement story") },
                        minLines = 2,
                        maxLines = 3,
                        colors = manisoftBlueTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            if (officialStoryText.isNotBlank()) {
                                onPostOfficialStatus(officialStoryText, 3, officialStoryHours)
                                officialStoryText = ""
                            }
                        },
                        enabled = officialStoryText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_publish_official_story_button"),
                    ) {
                        Text("Publish Official Story (${officialStoryHours}h)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun OfficialQuickMessageDialog(
    target: DirectoryProfile,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ManisoftBluePalette.CardNavy,
        title = {
            Column {
                Text("Message ${target.displayName}", color = ManisoftBluePalette.TextPrimary, fontWeight = FontWeight.Bold)
                Text(
                    text = "Sender: $OFFICIAL_ADMIN_SENDER",
                    style = MaterialTheme.typography.labelSmall,
                    color = ManisoftBluePalette.SkyCyan,
                )
            }
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 1500) text = it },
                label = { Text("Official message") },
                minLines = 2,
                maxLines = 5,
                colors = manisoftBlueTextFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onSend(text) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
            ) {
                Text("Send Official")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ManisoftBluePalette.TextSecondary)
            }
        },
    )
}

@Composable
fun ReportUserDialog(
    reportedName: String,
    initialDetails: String = "",
    showBlockOption: Boolean = false,
    onSubmit: (reason: String, details: String) -> Unit,
    onSubmitWithBlock: ((reason: String, details: String, alsoBlock: Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val reasons = listOf("Spam", "Harassment", "Impersonation", "Scam / Fraud", "Inappropriate Content")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember(initialDetails) { mutableStateOf(initialDetails) }
    var alsoBlock by remember(showBlockOption) { mutableStateOf(showBlockOption) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Flag,
                contentDescription = null,
                tint = ManisoftBluePalette.AlertCrimson,
            )
        },
        title = { Text("Report $reportedName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Your report goes directly to the Mani\$oft Safety Team for immediate review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    reasons.forEach { reason ->
                        FilterChip(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            label = { Text(reason) },
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 500) details = it },
                    label = { Text("Additional details (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_details_input"),
                )
                if (showBlockOption) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { alsoBlock = !alsoBlock },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = alsoBlock,
                                onCheckedChange = { alsoBlock = it },
                                colors = CheckboxDefaults.colors(checkedColor = ManisoftBluePalette.AlertCrimson),
                                modifier = Modifier.testTag("report_also_block_checkbox"),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Also block $reportedName",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Silences their calls, stories & chat alerts immediately",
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
                onClick = {
                    if (onSubmitWithBlock != null) {
                        onSubmitWithBlock(selectedReason, details, showBlockOption && alsoBlock)
                    } else {
                        onSubmit(selectedReason, details)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.AlertCrimson),
                modifier = Modifier.testTag("submit_user_report_button"),
            ) {
                Text(if (showBlockOption && alsoBlock) "Report & Block" else "Submit Report")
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
fun ManisoftPlatformControlsTab(
    config: PlatformConfig,
    isOwnerAdmin: Boolean,
    onSaveConfig: (PlatformConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var bannerText by remember(config.bannerText) { mutableStateOf(config.bannerText) }
    var bannerSeverity by remember(config.bannerSeverity) { mutableStateOf(config.bannerSeverity) }
    var allowStories by remember(config.allowStories) { mutableStateOf(config.allowStories) }
    var allowVideoStories by remember(config.allowVideoStories) { mutableStateOf(config.allowVideoStories) }
    var maxVideoStorySeconds by remember(config.maxVideoStorySeconds) { mutableStateOf(config.effectiveMaxVideoStorySeconds) }
    var allowCalls by remember(config.allowCalls) { mutableStateOf(config.allowCalls) }
    var allowVideoCalls by remember(config.allowVideoCalls) { mutableStateOf(config.allowVideoCalls) }
    var allowCallLinks by remember(config.allowCallLinks) { mutableStateOf(config.allowCallLinks) }
    var maxCallMinutes by remember(config.maxCallMinutes) { mutableStateOf(config.maxCallMinutes) }
    var allowBurnMessages by remember(config.allowBurnMessages) { mutableStateOf(config.allowBurnMessages) }
    var allowBroadcasts by remember(config.allowBroadcasts) { mutableStateOf(config.allowBroadcasts) }
    var allowVoiceNotes by remember(config.allowVoiceNotes) { mutableStateOf(config.allowVoiceNotes) }
    var allowMediaUploads by remember(config.allowMediaUploads) { mutableStateOf(config.allowMediaUploads) }
    var allowVideoMessages by remember(config.allowVideoMessages) { mutableStateOf(config.allowVideoMessages) }
    var maxVideoMessageSeconds by remember(config.maxVideoMessageSeconds) { mutableStateOf(config.effectiveMaxVideoMessageSeconds) }
    var allowSharedPins by remember(config.allowSharedPins) { mutableStateOf(config.allowSharedPins) }
    var maxPinnedMessagesPerChat by remember(config.maxPinnedMessagesPerChat) { mutableStateOf(config.effectiveMaxPinnedMessages.toLong()) }
    var allowGroupInvites by remember(config.allowGroupInvites) { mutableStateOf(config.allowGroupInvites) }
    var allowChannels by remember(config.allowChannels) { mutableStateOf(config.allowChannels) }
    var allowContactDiscovery by remember(config.allowContactDiscovery) { mutableStateOf(config.allowContactDiscovery) }
    var enforceAntiSpamShield by remember(config.enforceAntiSpamShield) { mutableStateOf(config.enforceAntiSpamShield) }
    var maintenanceMode by remember(config.maintenanceMode) { mutableStateOf(config.maintenanceMode) }
    var slowModeSeconds by remember(config.slowModeSeconds) { mutableStateOf(config.slowModeSeconds) }

    fun pushConfig(
        nextBanner: String = bannerText,
        nextSeverity: String = bannerSeverity,
        nextStories: Boolean = allowStories,
        nextVideoStories: Boolean = allowVideoStories,
        nextMaxVideoStorySeconds: Long = maxVideoStorySeconds,
        nextCalls: Boolean = allowCalls,
        nextVideoCalls: Boolean = allowVideoCalls,
        nextCallLinks: Boolean = allowCallLinks,
        nextMaxCallMinutes: Long = maxCallMinutes,
        nextBurn: Boolean = allowBurnMessages,
        nextBroadcasts: Boolean = allowBroadcasts,
        nextVoiceNotes: Boolean = allowVoiceNotes,
        nextMediaUploads: Boolean = allowMediaUploads,
        nextVideoMessages: Boolean = allowVideoMessages,
        nextMaxVideoMessageSeconds: Long = maxVideoMessageSeconds,
        nextSharedPins: Boolean = allowSharedPins,
        nextMaxPinnedMessages: Long = maxPinnedMessagesPerChat,
        nextGroupInvites: Boolean = allowGroupInvites,
        nextChannels: Boolean = allowChannels,
        nextContactDiscovery: Boolean = allowContactDiscovery,
        nextAntiSpamShield: Boolean = enforceAntiSpamShield,
        nextMaintenance: Boolean = maintenanceMode,
        nextSlowMode: Long = slowModeSeconds,
    ) {
        onSaveConfig(
            config.copy(
                bannerText = nextBanner,
                bannerSeverity = nextSeverity,
                allowStories = nextStories,
                allowVideoStories = nextVideoStories,
                maxVideoStorySeconds = nextMaxVideoStorySeconds,
                allowCalls = nextCalls,
                allowVideoCalls = nextVideoCalls,
                allowCallLinks = nextCallLinks,
                maxCallMinutes = nextMaxCallMinutes,
                allowBurnMessages = nextBurn,
                allowBroadcasts = nextBroadcasts,
                allowVoiceNotes = nextVoiceNotes,
                allowMediaUploads = nextMediaUploads,
                allowVideoMessages = nextVideoMessages,
                maxVideoMessageSeconds = nextMaxVideoMessageSeconds,
                allowSharedPins = nextSharedPins,
                maxPinnedMessagesPerChat = nextMaxPinnedMessages,
                allowGroupInvites = nextGroupInvites,
                allowChannels = nextChannels,
                allowContactDiscovery = nextContactDiscovery,
                enforceAntiSpamShield = nextAntiSpamShield,
                maintenanceMode = nextMaintenance,
                slowModeSeconds = nextSlowMode,
            )
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Version Governance & Remote App Kill-Switch
        item {
            ManisoftVersionAndKillSwitchCard(
                config = config,
                isOwnerAdmin = isOwnerAdmin,
                onSaveConfig = onSaveConfig,
            )
        }

        // 1-Tap Executive Operational Presets
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "1-Tap Executive Presets",
                        style = MaterialTheme.typography.titleSmall,
                        color = ManisoftBluePalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                bannerText = ""
                                bannerSeverity = "info"
                                allowStories = true
                                allowVideoStories = true
                                maxVideoStorySeconds = 30L
                                allowCalls = true
                                allowVideoCalls = true
                                allowCallLinks = true
                                maxCallMinutes = 0L
                                allowBurnMessages = true
                                allowBroadcasts = true
                                allowVoiceNotes = true
                                allowMediaUploads = true
                                allowVideoMessages = true
                                maxVideoMessageSeconds = 30L
                                allowSharedPins = true
                                maxPinnedMessagesPerChat = 3L
                                allowGroupInvites = true
                                allowChannels = true
                                allowContactDiscovery = true
                                enforceAntiSpamShield = false
                                maintenanceMode = false
                                slowModeSeconds = 0L
                                pushConfig(
                                    nextBanner = "",
                                    nextSeverity = "info",
                                    nextStories = true,
                                    nextVideoStories = true,
                                    nextMaxVideoStorySeconds = 30L,
                                    nextCalls = true,
                                    nextVideoCalls = true,
                                    nextCallLinks = true,
                                    nextMaxCallMinutes = 0L,
                                    nextBurn = true,
                                    nextBroadcasts = true,
                                    nextVoiceNotes = true,
                                    nextMediaUploads = true,
                                    nextVideoMessages = true,
                                    nextMaxVideoMessageSeconds = 30L,
                                    nextSharedPins = true,
                                    nextMaxPinnedMessages = 3L,
                                    nextGroupInvites = true,
                                    nextChannels = true,
                                    nextContactDiscovery = true,
                                    nextAntiSpamShield = false,
                                    nextMaintenance = false,
                                    nextSlowMode = 0L,
                                )
                            },
                            enabled = isOwnerAdmin,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_preset_normal"),
                        ) {
                            Text("Normal Ops", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = {
                                val msg = "Quiet Hours active — 15s slow-mode & Stranger Call Shield enabled"
                                bannerText = msg
                                bannerSeverity = "info"
                                allowStories = false
                                allowVideoStories = false
                                allowVideoMessages = false
                                allowCalls = true
                                allowBurnMessages = true
                                allowBroadcasts = false
                                enforceAntiSpamShield = true
                                maintenanceMode = false
                                slowModeSeconds = 15L
                                pushConfig(
                                    nextBanner = msg,
                                    nextSeverity = "info",
                                    nextStories = false,
                                    nextVideoStories = false,
                                    nextVideoMessages = false,
                                    nextCalls = true,
                                    nextBurn = true,
                                    nextBroadcasts = false,
                                    nextAntiSpamShield = true,
                                    nextMaintenance = false,
                                    nextSlowMode = 15L,
                                )
                            },
                            enabled = isOwnerAdmin,
                            colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_preset_quiet"),
                        ) {
                            Text("Quiet Hours", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = {
                                val msg = "Scheduled Mani\$oft security lockdown in progress"
                                bannerText = msg
                                bannerSeverity = "alert"
                                enforceAntiSpamShield = true
                                maintenanceMode = true
                                pushConfig(
                                    nextBanner = msg,
                                    nextSeverity = "alert",
                                    nextAntiSpamShield = true,
                                    nextMaintenance = true,
                                )
                            },
                            enabled = isOwnerAdmin,
                            colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.AlertCrimson),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_preset_lockdown"),
                        ) {
                            Text("Lockdown", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Live Global Announcement Banner Controller
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = ManisoftBluePalette.SkyCyan, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Live Global App Banner",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "Pin an instant real-time $OFFICIAL_ADMIN_SENDER banner across every active user's screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ManisoftBluePalette.TextSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = bannerSeverity == "info",
                            onClick = { bannerSeverity = "info" },
                            label = { Text("Sapphire Info") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ManisoftBluePalette.RoyalBlue,
                                selectedLabelColor = Color.White,
                                containerColor = ManisoftBluePalette.ElevatedNavy,
                                labelColor = ManisoftBluePalette.TextSecondary,
                            ),
                        )
                        FilterChip(
                            selected = bannerSeverity == "alert",
                            onClick = { bannerSeverity = "alert" },
                            label = { Text("Urgent Alert") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ManisoftBluePalette.AlertCrimson,
                                selectedLabelColor = Color.White,
                                containerColor = ManisoftBluePalette.ElevatedNavy,
                                labelColor = ManisoftBluePalette.TextSecondary,
                            ),
                        )
                    }
                    OutlinedTextField(
                        value = bannerText,
                        onValueChange = { if (it.length <= 240) bannerText = it },
                        label = { Text("Global banner text (empty to hide)") },
                        minLines = 2,
                        maxLines = 3,
                        colors = manisoftBlueTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_global_banner_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { pushConfig() },
                            enabled = isOwnerAdmin,
                            colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_publish_banner_button"),
                        ) {
                            Text("Publish Banner", fontWeight = FontWeight.Bold)
                        }
                        if (config.bannerText.isNotBlank() || bannerText.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    bannerText = ""
                                    pushConfig(nextBanner = "")
                                },
                                enabled = isOwnerAdmin,
                                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Clear", color = ManisoftBluePalette.TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Live Global Slow-Mode Cooldown Controller
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(
                    1.dp,
                    if (slowModeSeconds > 0L) ManisoftBluePalette.WarningAmber.copy(alpha = 0.75f)
                    else ManisoftBluePalette.BorderBlue,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_slow_mode_card"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Global Chat Slow-Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (slowModeSeconds > 0L) ManisoftBluePalette.WarningAmber.copy(alpha = 0.22f)
                            else ManisoftBluePalette.OnlineGreen.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = if (slowModeSeconds > 0L) "${slowModeSeconds}s COOLDOWN" else "UNLIMITED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (slowModeSeconds > 0L) ManisoftBluePalette.WarningAmber else ManisoftBluePalette.OnlineGreen,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = "Throttle rapid spam bursts across active chats in real time. $OFFICIAL_ADMIN_SENDER and personal vaults are always exempt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ManisoftBluePalette.TextSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0L to "Off", 5L to "5s", 15L to "15s", 30L to "30s", 60L to "60s").forEach { (sec, label) ->
                            FilterChip(
                                selected = slowModeSeconds == sec,
                                enabled = isOwnerAdmin,
                                onClick = {
                                    slowModeSeconds = sec
                                    pushConfig(nextSlowMode = sec)
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (sec == 0L) ManisoftBluePalette.RoyalBlue else ManisoftBluePalette.WarningAmber,
                                    selectedLabelColor = if (sec == 0L) Color.White else Color.Black,
                                    containerColor = ManisoftBluePalette.ElevatedNavy,
                                    labelColor = ManisoftBluePalette.TextSecondary,
                                ),
                                modifier = Modifier.testTag("admin_slow_mode_$sec"),
                            )
                        }
                    }
                }
            }
        }

        // Instant Feature Kill-Switches
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Live Feature Governance",
                        style = MaterialTheme.typography.titleSmall,
                        color = ManisoftBluePalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    AdminFeatureToggleRow(
                        title = "Burn-After-Reading Messages",
                        subtitle = "Allow 15s / 30s / 60s self-destructing encrypted messages",
                        checked = allowBurnMessages,
                        enabled = isOwnerAdmin,
                        onCheckedChange = {
                            allowBurnMessages = it
                            pushConfig(nextBurn = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "24-Hour Stories / Updates",
                        subtitle = "Allow users to post new text, photo, and video stories",
                        checked = allowStories,
                        enabled = isOwnerAdmin,
                        onCheckedChange = {
                            allowStories = it
                            pushConfig(nextStories = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Video Status Stories",
                        subtitle = "Allow trimmed gallery MP4 video status uploads & playback",
                        checked = allowVideoStories,
                        enabled = isOwnerAdmin && allowStories,
                        tag = "admin_toggle_video_stories",
                        onCheckedChange = {
                            allowVideoStories = it
                            pushConfig(nextVideoStories = it)
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Max Video Story Clip Length",
                            style = MaterialTheme.typography.labelLarge,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Controls maximum duration per video story clip across Elzi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(15L to "15s", 30L to "30s", 60L to "60s").forEach { (sec, label) ->
                                FilterChip(
                                    selected = maxVideoStorySeconds == sec,
                                    enabled = isOwnerAdmin && allowStories && allowVideoStories,
                                    onClick = {
                                        maxVideoStorySeconds = sec
                                        pushConfig(nextMaxVideoStorySeconds = sec)
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ManisoftBluePalette.SkyCyan,
                                        selectedLabelColor = Color.Black,
                                        containerColor = ManisoftBluePalette.ElevatedNavy,
                                        labelColor = ManisoftBluePalette.TextSecondary,
                                    ),
                                    modifier = Modifier.testTag("admin_max_video_story_$sec"),
                                )
                            }
                        }
                    }
                    AdminFeatureToggleRow(
                        title = "Voice & Video Calls",
                        subtitle = "Allow starting new real-time E2EE calls",
                        checked = allowCalls,
                        enabled = isOwnerAdmin,
                        onCheckedChange = {
                            allowCalls = it
                            pushConfig(nextCalls = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "E2EE Video Calling",
                        subtitle = "Allow live CameraX video streaming & mid-call video upgrades",
                        checked = allowVideoCalls,
                        enabled = isOwnerAdmin && allowCalls,
                        onCheckedChange = {
                            allowVideoCalls = it
                            pushConfig(nextVideoCalls = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Shareable Call Links",
                        subtitle = "Allow minting & joining expiring zero-enumeration CALL-XXXX-XXXX links",
                        checked = allowCallLinks,
                        enabled = isOwnerAdmin && allowCalls,
                        onCheckedChange = {
                            allowCallLinks = it
                            pushConfig(nextCallLinks = it)
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Max Call Duration Safety Cap",
                            style = MaterialTheme.typography.labelLarge,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Automatically end non-admin calls after the selected cap (Off = unlimited).",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(0L to "Off", 15L to "15m", 30L to "30m", 60L to "60m").forEach { (mins, label) ->
                                FilterChip(
                                    selected = maxCallMinutes == mins,
                                    enabled = isOwnerAdmin,
                                    onClick = {
                                        maxCallMinutes = mins
                                        pushConfig(nextMaxCallMinutes = mins)
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (mins == 0L) ManisoftBluePalette.RoyalBlue else ManisoftBluePalette.WarningAmber,
                                        selectedLabelColor = if (mins == 0L) Color.White else Color.Black,
                                        containerColor = ManisoftBluePalette.ElevatedNavy,
                                        labelColor = ManisoftBluePalette.TextSecondary,
                                    ),
                                    modifier = Modifier.testTag("admin_max_call_min_$mins"),
                                )
                            }
                        }
                    }
                    AdminFeatureToggleRow(
                        title = "Encrypted Voice Notes",
                        subtitle = "Allow recording & sending E2EE voice notes with live waveform scrubbing",
                        checked = allowVoiceNotes,
                        enabled = isOwnerAdmin,
                        tag = "admin_toggle_voice_notes",
                        onCheckedChange = {
                            allowVoiceNotes = it
                            pushConfig(nextVoiceNotes = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Encrypted Photos & Documents",
                        subtitle = "Allow gallery photos, camera snapshots, and encrypted document uploads",
                        checked = allowMediaUploads,
                        enabled = isOwnerAdmin,
                        tag = "admin_toggle_media_uploads",
                        onCheckedChange = {
                            allowMediaUploads = it
                            pushConfig(nextMediaUploads = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Encrypted In-Chat Videos",
                        subtitle = "Allow trimmed AES-256-GCM chunked MP4 video messages inside chats",
                        checked = allowVideoMessages,
                        enabled = isOwnerAdmin && allowMediaUploads,
                        tag = "admin_toggle_video_messages",
                        onCheckedChange = {
                            allowVideoMessages = it
                            pushConfig(nextVideoMessages = it)
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Max Chat Video Clip Length",
                            style = MaterialTheme.typography.labelLarge,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Controls maximum duration per E2EE chat video clip across Elzi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(15L to "15s", 30L to "30s", 60L to "60s").forEach { (sec, label) ->
                                FilterChip(
                                    selected = maxVideoMessageSeconds == sec,
                                    enabled = isOwnerAdmin && allowMediaUploads && allowVideoMessages,
                                    onClick = {
                                        maxVideoMessageSeconds = sec
                                        pushConfig(nextMaxVideoMessageSeconds = sec)
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ManisoftBluePalette.SkyCyan,
                                        selectedLabelColor = Color.Black,
                                        containerColor = ManisoftBluePalette.ElevatedNavy,
                                        labelColor = ManisoftBluePalette.TextSecondary,
                                    ),
                                    modifier = Modifier.testTag("admin_max_video_msg_$sec"),
                                )
                            }
                        }
                    }
                    AdminFeatureToggleRow(
                        title = "Shared E2EE Pinned Messages",
                        subtitle = "Allow syncing encrypted pinned messages across all chat participants",
                        checked = allowSharedPins,
                        enabled = isOwnerAdmin,
                        tag = "admin_toggle_shared_pins",
                        onCheckedChange = {
                            allowSharedPins = it
                            pushConfig(nextSharedPins = it)
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Max Shared Pins Per Chat",
                            style = MaterialTheme.typography.labelLarge,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Controls how many synced E2EE pins can stay active in a single chat header.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(1L to "1 Pin", 3L to "3 Pins", 5L to "5 Pins").forEach { (cap, label) ->
                                FilterChip(
                                    selected = maxPinnedMessagesPerChat == cap,
                                    enabled = isOwnerAdmin && allowSharedPins,
                                    onClick = {
                                        maxPinnedMessagesPerChat = cap
                                        pushConfig(nextMaxPinnedMessages = cap)
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ManisoftBluePalette.SkyCyan,
                                        selectedLabelColor = Color.Black,
                                        containerColor = ManisoftBluePalette.ElevatedNavy,
                                        labelColor = ManisoftBluePalette.TextSecondary,
                                    ),
                                    modifier = Modifier.testTag("admin_max_shared_pins_$cap"),
                                )
                            }
                        }
                    }
                    AdminFeatureToggleRow(
                        title = "Smart Group Invite Passes",
                        subtitle = "Allow group admins to mint expiring, seat-capped invite passes & users to join by code",
                        checked = allowGroupInvites,
                        enabled = isOwnerAdmin,
                        tag = "admin_toggle_group_invites",
                        onCheckedChange = {
                            allowGroupInvites = it
                            pushConfig(nextGroupInvites = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Broadcast Channels",
                        subtitle = "Allow creating, following, and posting to privacy-first verified broadcast channels",
                        checked = allowChannels,
                        enabled = isOwnerAdmin,
                        tag = "admin_toggle_channels",
                        onCheckedChange = {
                            allowChannels = it
                            pushConfig(nextChannels = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Phonebook Contact Discovery",
                        subtitle = "Allow SHA-256 device contact sync for Public & Private account matching",
                        checked = allowContactDiscovery,
                        enabled = isOwnerAdmin,
                        tag = "admin_toggle_contact_discovery",
                        onCheckedChange = {
                            allowContactDiscovery = it
                            pushConfig(nextContactDiscovery = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Global Anti-Spam & Stranger Call Shield",
                        subtitle = "Enforce Silence Unknown Callers across every Elzi account to stop spam waves",
                        checked = enforceAntiSpamShield,
                        enabled = isOwnerAdmin,
                        tag = "admin_toggle_anti_spam_shield",
                        onCheckedChange = {
                            enforceAntiSpamShield = it
                            pushConfig(nextAntiSpamShield = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Multi-Chat Broadcasts",
                        subtitle = "Allow users to broadcast messages to multiple chats",
                        checked = allowBroadcasts,
                        enabled = isOwnerAdmin,
                        onCheckedChange = {
                            allowBroadcasts = it
                            pushConfig(nextBroadcasts = it)
                        },
                    )
                    AdminFeatureToggleRow(
                        title = "Maintenance Lockdown Mode",
                        subtitle = "Pause non-admin sending globally (Owner retains full override)",
                        checked = maintenanceMode,
                        enabled = isOwnerAdmin,
                        danger = true,
                        onCheckedChange = {
                            maintenanceMode = it
                            pushConfig(nextMaintenance = it)
                        },
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun AdminFeatureToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    danger: Boolean = false,
    tag: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (danger && checked) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ManisoftBluePalette.TextSecondary,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = if (danger) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.RoyalBlue,
            ),
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
        )
    }
}

@Composable
fun ManisoftAuditLogTab(
    auditLogs: List<AdminAuditEvent>,
    isOwnerAdmin: Boolean,
    onDeleteAuditLog: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("all") }

    val filtered = remember(auditLogs, search, categoryFilter) {
        val q = search.trim().lowercase()
        auditLogs.filter { evt ->
            val matchesCat = categoryFilter == "all" || evt.category == categoryFilter
            val matchesQ = q.isEmpty() ||
                evt.action.lowercase().contains(q) ||
                evt.targetLabel.lowercase().contains(q) ||
                evt.summary.lowercase().contains(q)
            matchesCat && matchesQ
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = ManisoftBluePalette.SkyCyan,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Immutable Governance Audit Trail",
                                style = MaterialTheme.typography.titleSmall,
                                color = ManisoftBluePalette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Every moderation action, official broadcast, and platform switch change is logged securely.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.TextSecondary,
                            )
                        }
                    }
                    if (isOwnerAdmin && filtered.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                val reportBody = buildString {
                                    appendLine("ELZI • MANI\$OFT EXECUTIVE AUDIT REPORT")
                                    appendLine("Filter: ${categoryFilter.uppercase()} • Events: ${filtered.size}")
                                    appendLine("----------------------------------------")
                                    filtered.forEach { evt ->
                                        val time = ElziMessageFormatter.formatMessageTime(evt.createdAtMs)
                                        appendLine("[$time] ${evt.action} (${evt.category.uppercase()})")
                                        if (evt.targetLabel.isNotBlank()) appendLine("  Target: ${evt.targetLabel}")
                                        appendLine("  Summary: ${evt.summary}")
                                        appendLine("  Actor: ${evt.actorName}")
                                    }
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Elzi Mani\$oft Governance Audit Report")
                                    putExtra(Intent.EXTRA_TEXT, reportBody)
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "Export Governance Audit Report")
                                )
                            },
                            border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_export_audit_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                tint = ManisoftBluePalette.SkyCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Export Audit Report (${filtered.size} Events)",
                                color = ManisoftBluePalette.SkyCyan,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter audit events by action, target, or summary…", color = ManisoftBluePalette.TextSecondary) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ManisoftBluePalette.SkyCyan) },
                singleLine = true,
                colors = manisoftBlueTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_audit_search"),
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
                    "all" to "All (${auditLogs.size})",
                    "moderation" to "Moderation",
                    "comms" to "Comms",
                    "controls" to "Controls",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = categoryFilter == key,
                        onClick = { categoryFilter = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ManisoftBluePalette.RoyalBlue,
                            selectedLabelColor = Color.White,
                            containerColor = ManisoftBluePalette.CardNavy,
                            labelColor = ManisoftBluePalette.TextSecondary,
                        ),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (!isOwnerAdmin) {
                            "Sign in with the verified Mani\$oft owner account to inspect the global governance audit log."
                        } else {
                            "No governance events recorded yet. Actions you take in Users, Reports, Comms, or Controls will appear here live."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ManisoftBluePalette.TextSecondary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(filtered, key = { it.id.ifBlank { "${it.action}_${it.createdAtMs}" } }) { evt ->
                val accentColor = when (evt.severity) {
                    "critical" -> ManisoftBluePalette.AlertCrimson
                    "warning" -> ManisoftBluePalette.WarningAmber
                    else -> ManisoftBluePalette.SkyCyan
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accentColor.copy(alpha = 0.18f),
                                ) {
                                    Text(
                                        text = evt.action,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                                Text(
                                    text = evt.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ManisoftBluePalette.TextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (isOwnerAdmin && evt.id.isNotBlank()) {
                                IconButton(
                                    onClick = { onDeleteAuditLog(evt.id) },
                                    modifier = Modifier.testTag("delete_audit_${evt.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteForever,
                                        contentDescription = "Prune audit entry",
                                        tint = ManisoftBluePalette.TextSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        if (evt.targetLabel.isNotBlank()) {
                            Text(
                                text = "Target: ${evt.targetLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ManisoftBluePalette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = evt.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = evt.actorName,
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.SkyCyan,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = ElziMessageFormatter.formatMessageTime(evt.createdAtMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.TextSecondary.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}



