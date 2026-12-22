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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AdminAuditEvent
import com.example.data.CallSession
import com.example.data.ChatThread
import com.example.data.DEFAULT_SECRET_PIN
import com.example.data.DirectoryProfile
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.PlatformConfig
import com.example.data.RawCipherRecord
import com.example.data.StatusUpdate
import com.example.data.UserAccount
import com.example.data.UserReport
import com.example.data.VaultStats
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Executive Sapphire-Blue color palette dedicated exclusively to the Mani$oft Owner Command Center.
 */
object ManisoftBluePalette {
    val DeepNavy = Color(0xFF061124)
    val CardNavy = Color(0xFF0D1E3B)
    val ElevatedNavy = Color(0xFF13294E)
    val BorderBlue = Color(0xFF1E3F73)
    val RoyalBlue = Color(0xFF2563EB)
    val ElectricBlue = Color(0xFF3B82F6)
    val SkyCyan = Color(0xFF38BDF8)
    val BadgeBg = Color(0xFF173566)
    val TextPrimary = Color(0xFFF0F7FF)
    val TextSecondary = Color(0xFF93B4DC)
    val OnlineGreen = Color(0xFF22C55E)
    val AlertCrimson = Color(0xFFF43F5E)
    val WarningAmber = Color(0xFFF59E0B)
}

@Composable
fun SecretPinGateDialog(
    expectedPin: String,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit,
) {
    var enteredPin by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ManisoftBluePalette.CardNavy,
        titleContentColor = ManisoftBluePalette.TextPrimary,
        textContentColor = ManisoftBluePalette.TextSecondary,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(ManisoftBluePalette.RoyalBlue, ManisoftBluePalette.SkyCyan)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Mani\$oft Command Center",
                    fontWeight = FontWeight.Bold,
                    color = ManisoftBluePalette.TextPrimary,
                )
                Text(
                    text = OFFICIAL_ADMIN_SENDER,
                    style = MaterialTheme.typography.labelMedium,
                    color = ManisoftBluePalette.SkyCyan,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your owner passcode to unlock user governance, live reports, and official messaging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ManisoftBluePalette.TextSecondary,
                )
                OutlinedTextField(
                    value = enteredPin,
                    onValueChange = { next ->
                        if (next.length <= 32) {
                            enteredPin = next
                            wrongPin = false
                        }
                    },
                    label = { Text("Secret Passcode") },
                    isError = wrongPin,
                    supportingText = {
                        if (wrongPin) {
                            Text("Incorrect passcode. Access denied.", color = ManisoftBluePalette.AlertCrimson)
                        }
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = manisoftBlueTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("secret_pin_gate_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (enteredPin == expectedPin) {
                        onUnlocked()
                    } else {
                        wrongPin = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ManisoftBluePalette.RoyalBlue,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("secret_pin_unlock_button"),
            ) {
                Text("Unlock Console", fontWeight = FontWeight.Bold)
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
fun ManisoftSecretPanelDialog(
    isOwnerAdmin: Boolean,
    currentUserId: String,
    userAccount: UserAccount?,
    keyFingerprint: String,
    vaultStats: VaultStats,
    allUsers: List<DirectoryProfile>,
    adminGroups: List<ChatThread> = emptyList(),
    adminGroupInvites: List<com.example.data.GroupInvite> = emptyList(),
    adminChannels: List<com.example.data.BroadcastChannel> = emptyList(),
    adminCalls: List<CallSession> = emptyList(),
    adminCallInvites: List<com.example.data.CallInvite> = emptyList(),
    userReports: List<UserReport>,
    activeStatuses: List<StatusUpdate>,
    platformConfig: PlatformConfig,
    auditLogs: List<AdminAuditEvent>,
    rawCipherRecords: List<RawCipherRecord>,
    onDeleteUser: (DirectoryProfile) -> Unit,
    onToggleUserVisibility: (DirectoryProfile) -> Unit,
    onToggleUserSuspension: (DirectoryProfile) -> Unit,
    onUnfreezeAllUsers: () -> Unit = {},
    onToggleGroupLock: (ChatThread, Boolean) -> Unit = { _, _ -> },
    onSetGroupSlowMode: (ChatThread, Long) -> Unit = { _, _ -> },
    onRemoveGroupMember: (ChatThread, String, String) -> Unit = { _, _, _ -> },
    onRevokeGroupInvite: (ChatThread, com.example.data.GroupInvite?) -> Unit = { _, _ -> },
    onDissolveGroup: (ChatThread) -> Unit = {},
    onCreateOfficialChannel: () -> Unit = {},
    onOpenChannelFeed: (com.example.data.BroadcastChannel) -> Unit = {},
    onToggleChannelVerified: (com.example.data.BroadcastChannel, Boolean) -> Unit = { _, _ -> },
    onToggleChannelSuspended: (com.example.data.BroadcastChannel, Boolean) -> Unit = { _, _ -> },
    onDeleteChannel: (com.example.data.BroadcastChannel) -> Unit = {},
    onForceEndCall: (CallSession) -> Unit = {},
    onForceEndAllLiveCalls: () -> Unit = {},
    onRevokeCallInvite: (com.example.data.CallInvite) -> Unit = {},
    onSendOfficialMessage: (DirectoryProfile, String) -> Unit,
    onBroadcastOfficialMessage: (List<DirectoryProfile>, String) -> Unit,
    onPostOfficialStatus: (String, Int, Long) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onUpdateReportStatus: (String, String, String?) -> Unit,
    onDeleteReport: (String) -> Unit,
    onUpdatePlatformConfig: (PlatformConfig) -> Unit,
    onDeleteAuditLog: (String) -> Unit,
    onSaveSecretSettings: (newPin: String, stealthMode: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Overview, 1=Users, 2=Reports, 3=Comms, 4=Controls, 5=Audit, 6=Security, 7=Groups, 8=Calls, 9=Channels
    var newPin by remember(userAccount?.secretPin) {
        mutableStateOf(userAccount?.secretPin?.ifBlank { DEFAULT_SECRET_PIN } ?: DEFAULT_SECRET_PIN)
    }
    var stealthMode by remember(userAccount?.stealthMode) { mutableStateOf(userAccount?.stealthMode ?: false) }

    val openReportsCount = remember(userReports) { userReports.count { it.status == "open" } }
    val activeCallsCount = remember(adminCalls) { adminCalls.count { it.status == "ringing" || it.status == "connected" } }
    val onlineUsersCount = remember(allUsers) { allUsers.count { it.online } }
    var directMessageTarget by remember { mutableStateOf<DirectoryProfile?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF050E1E),
                            ManisoftBluePalette.DeepNavy,
                            Color(0xFF081834),
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Executive Sapphire Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF0C234B),
                                Color(0xFF153875),
                                Color(0xFF0D2857),
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(ManisoftBluePalette.RoyalBlue, ManisoftBluePalette.SkyCyan)
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = OFFICIAL_ADMIN_SENDER,
                                style = MaterialTheme.typography.titleMedium,
                                color = ManisoftBluePalette.TextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified Owner",
                                tint = ManisoftBluePalette.SkyCyan,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isOwnerAdmin) ManisoftBluePalette.OnlineGreen
                                        else ManisoftBluePalette.WarningAmber
                                    )
                            )
                            Text(
                                text = if (isOwnerAdmin) {
                                    "Executive Command • Full Privileges"
                                } else {
                                    "Local Console • Sign in with Owner Email for Global Ops"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.SkyCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("manisoft_panel_close"),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close Command Center",
                            tint = ManisoftBluePalette.TextPrimary,
                        )
                    }
                }
            }

            // Sleek Scrollable Sapphire Command Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ManisoftTabChip(
                    label = "Overview",
                    icon = Icons.Filled.Dashboard,
                    selected = selectedTab == 0,
                    badgeCount = 0,
                    onClick = { selectedTab = 0 },
                    tag = "admin_tab_overview",
                )
                ManisoftTabChip(
                    label = "Users (${allUsers.size})",
                    icon = Icons.Filled.People,
                    selected = selectedTab == 1,
                    badgeCount = platformConfig.suspendedUids.size,
                    onClick = { selectedTab = 1 },
                    tag = "admin_tab_users",
                )
                ManisoftTabChip(
                    label = "Groups (${adminGroups.size})",
                    icon = Icons.Filled.Groups,
                    selected = selectedTab == 7,
                    badgeCount = adminGroups.count { it.isAdminOnlyPosting },
                    onClick = { selectedTab = 7 },
                    tag = "admin_tab_groups",
                )
                ManisoftTabChip(
                    label = "Channels (${adminChannels.size})",
                    icon = Icons.Filled.Campaign,
                    selected = selectedTab == 9,
                    badgeCount = adminChannels.count { it.suspended },
                    onClick = { selectedTab = 9 },
                    tag = "admin_tab_channels",
                )
                ManisoftTabChip(
                    label = "Calls (${adminCalls.size})",
                    icon = Icons.Filled.Call,
                    selected = selectedTab == 8,
                    badgeCount = activeCallsCount,
                    onClick = { selectedTab = 8 },
                    tag = "admin_tab_calls",
                )
                ManisoftTabChip(
                    label = "Reports",
                    icon = Icons.Filled.Flag,
                    selected = selectedTab == 2,
                    badgeCount = openReportsCount,
                    onClick = { selectedTab = 2 },
                    tag = "admin_tab_reports",
                )
                ManisoftTabChip(
                    label = "Official Comms",
                    icon = Icons.Filled.Campaign,
                    selected = selectedTab == 3,
                    badgeCount = 0,
                    onClick = { selectedTab = 3 },
                    tag = "admin_tab_comms",
                )
                ManisoftTabChip(
                    label = "Controls",
                    icon = Icons.Filled.Tune,
                    selected = selectedTab == 4,
                    badgeCount = listOf(
                        platformConfig.appKillSwitch,
                        platformConfig.maintenanceMode,
                        platformConfig.minRequiredVersionCode > 1L,
                    ).count { it },
                    onClick = { selectedTab = 4 },
                    tag = "admin_tab_controls",
                )
                ManisoftTabChip(
                    label = "Audit (${auditLogs.size})",
                    icon = Icons.Filled.History,
                    selected = selectedTab == 5,
                    badgeCount = 0,
                    onClick = { selectedTab = 5 },
                    tag = "admin_tab_audit",
                )
                ManisoftTabChip(
                    label = "Security",
                    icon = Icons.Filled.Security,
                    selected = selectedTab == 6,
                    badgeCount = 0,
                    onClick = { selectedTab = 6 },
                    tag = "admin_tab_security",
                )
            }

            when (selectedTab) {
                0 -> ManisoftOverviewTab(
                    isOwnerAdmin = isOwnerAdmin,
                    totalUsers = allUsers.size,
                    onlineUsers = onlineUsersCount,
                    hiddenUsers = allUsers.count { !it.discoverable },
                    phoneLinkedUsers = allUsers.count { it.hasLinkedPhone },
                    totalGroups = adminGroups.size,
                    lockedGroups = adminGroups.count { it.isAdminOnlyPosting },
                    activeGroupPinsCount = adminGroups.sumOf { it.activeSharedPinsCount },
                    groupsWithPinsCount = adminGroups.count { it.activeSharedPinsCount > 0 },
                    activeGroupInvitesCount = adminGroupInvites.count { it.isUsableAt() },
                    totalChannels = adminChannels.size,
                    verifiedChannels = adminChannels.count { it.verified },
                    totalChannelFollowers = adminChannels.sumOf { it.followerCount },
                    suspendedChannels = adminChannels.count { it.suspended },
                    activeCallsCount = activeCallsCount,
                    totalPlatformCalls = adminCalls.size,
                    activeCallLinksCount = adminCallInvites.count { it.isUsableAt() },
                    openReports = openReportsCount,
                    totalReports = userReports.size,
                    resolvedReports = userReports.count { it.status == "resolved" },
                    vaultStats = vaultStats,
                    platformConfig = platformConfig,
                    recentAuditLogs = auditLogs.take(3),
                    keyFingerprint = keyFingerprint,
                    activeStatuses = activeStatuses,
                    onJumpToTab = { selectedTab = it },
                    onDeleteStatus = onDeleteStatus,
                    modifier = Modifier.weight(1f),
                )

                1 -> ManisoftUsersTab(
                    users = allUsers,
                    currentUserId = currentUserId,
                    isOwnerAdmin = isOwnerAdmin,
                    suspendedUids = platformConfig.suspendedUids,
                    reports = userReports,
                    onMessageOfficial = { user -> directMessageTarget = user },
                    onBroadcastFiltered = onBroadcastOfficialMessage,
                    onToggleVisibility = onToggleUserVisibility,
                    onToggleSuspension = onToggleUserSuspension,
                    onUnfreezeAllUsers = onUnfreezeAllUsers,
                    onDeleteUser = onDeleteUser,
                    modifier = Modifier.weight(1f),
                )

                2 -> ManisoftReportsTab(
                    reports = userReports,
                    users = allUsers,
                    isOwnerAdmin = isOwnerAdmin,
                    suspendedUids = platformConfig.suspendedUids,
                    onMessageUserOfficial = { target -> directMessageTarget = target },
                    onToggleUserSuspension = onToggleUserSuspension,
                    onUpdateStatus = onUpdateReportStatus,
                    onDeleteReport = onDeleteReport,
                    onDeleteReportedUser = onDeleteUser,
                    modifier = Modifier.weight(1f),
                )

                3 -> ManisoftOfficialCommsTab(
                    users = allUsers,
                    currentUserId = currentUserId,
                    onSendOfficialMessage = onSendOfficialMessage,
                    onBroadcastOfficialMessage = onBroadcastOfficialMessage,
                    onPostOfficialStatus = onPostOfficialStatus,
                    modifier = Modifier.weight(1f),
                )

                4 -> ManisoftPlatformControlsTab(
                    config = platformConfig,
                    isOwnerAdmin = isOwnerAdmin,
                    onSaveConfig = onUpdatePlatformConfig,
                    modifier = Modifier.weight(1f),
                )

                5 -> ManisoftAuditLogTab(
                    auditLogs = auditLogs,
                    isOwnerAdmin = isOwnerAdmin,
                    onDeleteAuditLog = onDeleteAuditLog,
                    modifier = Modifier.weight(1f),
                )

                6 -> ManisoftSecurityTab(
                    newPin = newPin,
                    onPinChange = { if (it.length <= 32) newPin = it },
                    stealthMode = stealthMode,
                    onStealthChange = { stealthMode = it },
                    rawCipherRecords = rawCipherRecords,
                    onSave = { onSaveSecretSettings(newPin, stealthMode) },
                    modifier = Modifier.weight(1f),
                )

                7 -> ManisoftGroupsTab(
                    groups = adminGroups,
                    allUsers = allUsers,
                    isOwnerAdmin = isOwnerAdmin,
                    groupInvites = adminGroupInvites,
                    onToggleGroupLock = onToggleGroupLock,
                    onSetGroupSlowMode = onSetGroupSlowMode,
                    onRemoveMember = onRemoveGroupMember,
                    onRevokeGroupInvite = onRevokeGroupInvite,
                    onDissolveGroup = onDissolveGroup,
                    onMessageUserOfficial = { target -> directMessageTarget = target },
                    modifier = Modifier.weight(1f),
                )

                8 -> ManisoftCallsTab(
                    calls = adminCalls,
                    isOwnerAdmin = isOwnerAdmin,
                    onForceEndCall = onForceEndCall,
                    onForceEndAllLiveCalls = onForceEndAllLiveCalls,
                    callInvites = adminCallInvites,
                    onRevokeCallInvite = onRevokeCallInvite,
                    modifier = Modifier.weight(1f),
                )

                9 -> ManisoftChannelsTab(
                    channels = adminChannels,
                    isOwnerAdmin = isOwnerAdmin,
                    onCreateOfficialChannel = onCreateOfficialChannel,
                    onOpenChannelFeed = onOpenChannelFeed,
                    onToggleVerified = onToggleChannelVerified,
                    onToggleSuspended = onToggleChannelSuspended,
                    onDeleteChannel = onDeleteChannel,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    directMessageTarget?.let { target ->
        OfficialQuickMessageDialog(
            target = target,
            onSend = { text ->
                onSendOfficialMessage(target, text)
                directMessageTarget = null
            },
            onDismiss = { directMessageTarget = null },
        )
    }
}

@Composable
private fun ManisoftTabChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) ManisoftBluePalette.RoyalBlue else ManisoftBluePalette.CardNavy,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) ManisoftBluePalette.SkyCyan else ManisoftBluePalette.BorderBlue,
        ),
        modifier = Modifier.testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else ManisoftBluePalette.SkyCyan,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else ManisoftBluePalette.TextPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
            if (badgeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = ManisoftBluePalette.AlertCrimson,
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ManisoftOverviewTab(
    isOwnerAdmin: Boolean,
    totalUsers: Int,
    onlineUsers: Int,
    hiddenUsers: Int,
    phoneLinkedUsers: Int = 0,
    totalGroups: Int,
    lockedGroups: Int,
    activeGroupPinsCount: Int = 0,
    groupsWithPinsCount: Int = 0,
    activeGroupInvitesCount: Int = 0,
    totalChannels: Int = 0,
    verifiedChannels: Int = 0,
    totalChannelFollowers: Int = 0,
    suspendedChannels: Int = 0,
    activeCallsCount: Int,
    totalPlatformCalls: Int,
    activeCallLinksCount: Int = 0,
    openReports: Int,
    totalReports: Int,
    resolvedReports: Int,
    vaultStats: VaultStats,
    platformConfig: PlatformConfig,
    recentAuditLogs: List<AdminAuditEvent>,
    keyFingerprint: String,
    activeStatuses: List<StatusUpdate>,
    onJumpToTab: (Int) -> Unit,
    onDeleteStatus: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                onClick = { onJumpToTab(4) },
                shape = RoundedCornerShape(16.dp),
                color = if (platformConfig.appKillSwitch || platformConfig.maintenanceMode) ManisoftBluePalette.AlertCrimson.copy(alpha = 0.22f)
                else ManisoftBluePalette.BadgeBg,
                border = BorderStroke(
                    1.dp,
                    if (platformConfig.appKillSwitch || platformConfig.maintenanceMode) ManisoftBluePalette.AlertCrimson
                    else ManisoftBluePalette.SkyCyan.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = if (platformConfig.appKillSwitch || platformConfig.maintenanceMode) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.SkyCyan,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                platformConfig.appKillSwitch -> "REMOTE KILL-SWITCH ENGAGED (APP STOPPED)"
                                platformConfig.maintenanceMode -> "MAINTENANCE LOCKDOWN ACTIVE"
                                platformConfig.minRequiredVersionCode > 1L -> "Version Gate Active • Block < Build #${platformConfig.minRequiredVersionCode}"
                                platformConfig.latestVersionCode > 1L -> "Outdated Warning Active • Warn < Build #${platformConfig.latestVersionCode}"
                                platformConfig.slowModeSeconds > 0L -> "Slow-Mode Active (${platformConfig.slowModeSeconds}s cooldown)"
                                else -> "System Healthy • All Core Services Live"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (platformConfig.bannerText.isNotBlank()) "Live Banner: ${platformConfig.bannerText}"
                            else "Tap to configure feature switches & global banner",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Live Platform Telemetry",
                        style = MaterialTheme.typography.titleMedium,
                        color = ManisoftBluePalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BlueMetricTile("Total Users", totalUsers.toString(), ManisoftBluePalette.SkyCyan, Modifier.weight(1f))
                        BlueMetricTile("Online", onlineUsers.toString(), ManisoftBluePalette.OnlineGreen, Modifier.weight(1f))
                        BlueMetricTile(
                            "Open Reports",
                            openReports.toString(),
                            if (openReports > 0) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.SkyCyan,
                            Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BlueMetricTile("Groups", totalGroups.toString(), ManisoftBluePalette.ElectricBlue, Modifier.weight(1f))
                        BlueMetricTile("Stories", activeStatuses.size.toString(), ManisoftBluePalette.SkyCyan, Modifier.weight(1f))
                        BlueMetricTile(
                            "Frozen",
                            platformConfig.suspendedUids.size.toString(),
                            if (platformConfig.suspendedUids.isNotEmpty()) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.ElectricBlue,
                            Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BlueMetricTile("Public", (totalUsers - hiddenUsers).coerceAtLeast(0).toString(), ManisoftBluePalette.SkyCyan, Modifier.weight(1f))
                        BlueMetricTile("Private", hiddenUsers.toString(), ManisoftBluePalette.WarningAmber, Modifier.weight(1f))
                        BlueMetricTile("Phone Linked", phoneLinkedUsers.toString(), ManisoftBluePalette.OnlineGreen, Modifier.weight(1f))
                    }
                }
            }
        }

        // Executive Risk & Incident Radar (Automated real-time anomaly alerts with 1-tap Inspect jump)
        item {
            data class RadarAlert(
                val title: String,
                val detail: String,
                val severityColor: Color,
                val targetTab: Int,
            )
            val alerts = buildList {
                if (platformConfig.appKillSwitch) {
                    add(
                        RadarAlert(
                            title = "Global Kill-Switch Active",
                            detail = "All non-owner clients are currently stopped.",
                            severityColor = ManisoftBluePalette.AlertCrimson,
                            targetTab = 4,
                        )
                    )
                }
                if (platformConfig.maintenanceMode) {
                    add(
                        RadarAlert(
                            title = "Maintenance Lockdown Engaged",
                            detail = "Messaging & stories paused for regular accounts.",
                            severityColor = ManisoftBluePalette.WarningAmber,
                            targetTab = 4,
                        )
                    )
                }
                if (openReports > 0) {
                    add(
                        RadarAlert(
                            title = "$openReports Open Safety ${if (openReports == 1) "Report" else "Reports"}",
                            detail = "Pending moderation triage in the Reports queue.",
                            severityColor = ManisoftBluePalette.AlertCrimson,
                            targetTab = 2,
                        )
                    )
                }
                if (activeCallsCount > 0) {
                    add(
                        RadarAlert(
                            title = "$activeCallsCount Live E2EE ${if (activeCallsCount == 1) "Call" else "Calls"} Active",
                            detail = "Monitor or emergency-stop in Call Ops.",
                            severityColor = ManisoftBluePalette.OnlineGreen,
                            targetTab = 8,
                        )
                    )
                }
                if (platformConfig.suspendedUids.isNotEmpty()) {
                    add(
                        RadarAlert(
                            title = "${platformConfig.suspendedUids.size} Frozen ${if (platformConfig.suspendedUids.size == 1) "Account" else "Accounts"}",
                            detail = "Blocked from messaging, stories, and calls.",
                            severityColor = ManisoftBluePalette.WarningAmber,
                            targetTab = 1,
                        )
                    )
                }
                if (!platformConfig.allowVoiceNotes || !platformConfig.allowMediaUploads || !platformConfig.allowVideoMessages || !platformConfig.allowSharedPins || !platformConfig.allowGroupInvites || !platformConfig.allowChannels || !platformConfig.allowCallLinks || !platformConfig.allowContactDiscovery) {
                    val pausedItems = buildList {
                        if (!platformConfig.allowVoiceNotes) add("Voice Notes")
                        if (!platformConfig.allowMediaUploads) add("Photos & Files")
                        if (!platformConfig.allowVideoMessages) add("Video Messages")
                        if (!platformConfig.allowSharedPins) add("Shared Pins")
                        if (!platformConfig.allowGroupInvites) add("Group Invites")
                        if (!platformConfig.allowChannels) add("Channels")
                        if (!platformConfig.allowCallLinks) add("Call Links")
                        if (!platformConfig.allowContactDiscovery) add("Contact Sync")
                    }.joinToString(", ")
                    add(
                        RadarAlert(
                            title = "$pausedItems Paused Globally",
                            detail = "Restricted for non-owner accounts via Live Feature Governance.",
                            severityColor = ManisoftBluePalette.WarningAmber,
                            targetTab = 4,
                        )
                    )
                }
                if (suspendedChannels > 0) {
                    add(
                        RadarAlert(
                            title = "$suspendedChannels Suspended ${if (suspendedChannels == 1) "Channel" else "Channels"}",
                            detail = "Posting paused by Mani\$oft Channel Governance.",
                            severityColor = ManisoftBluePalette.WarningAmber,
                            targetTab = 9,
                        )
                    )
                }
                if (lockedGroups > 0) {
                    add(
                        RadarAlert(
                            title = "$lockedGroups Admin-Locked ${if (lockedGroups == 1) "Group" else "Groups"}",
                            detail = "Announcement-only posting enabled.",
                            severityColor = ManisoftBluePalette.SkyCyan,
                            targetTab = 7,
                        )
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(
                    1.dp,
                    if (alerts.any { it.severityColor == ManisoftBluePalette.AlertCrimson }) {
                        ManisoftBluePalette.AlertCrimson.copy(alpha = 0.65f)
                    } else {
                        ManisoftBluePalette.BorderBlue
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_incident_radar_card"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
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
                                imageVector = if (alerts.isEmpty()) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (alerts.isEmpty()) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.WarningAmber,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Executive Risk & Incident Radar",
                                style = MaterialTheme.typography.titleSmall,
                                color = ManisoftBluePalette.TextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (alerts.isEmpty()) ManisoftBluePalette.OnlineGreen.copy(alpha = 0.18f)
                            else ManisoftBluePalette.AlertCrimson.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = if (alerts.isEmpty()) "ALL CLEAR" else "${alerts.size} ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (alerts.isEmpty()) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.AlertCrimson,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (alerts.isEmpty()) {
                        Text(
                            text = "Zero open reports, zero frozen accounts, and all E2EE messaging & call subsystems are operating nominally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    } else {
                        alerts.forEach { alert ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ManisoftBluePalette.ElevatedNavy,
                                border = BorderStroke(1.dp, alert.severityColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(alert.severityColor)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = alert.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ManisoftBluePalette.TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = alert.detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ManisoftBluePalette.TextSecondary,
                                        )
                                    }
                                    TextButton(
                                        onClick = { onJumpToTab(alert.targetTab) },
                                        modifier = Modifier.testTag("radar_inspect_tab_${alert.targetTab}"),
                                    ) {
                                        Text(
                                            text = "Inspect",
                                            color = ManisoftBluePalette.SkyCyan,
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

        item {
            val frozenCount = platformConfig.suspendedUids.size
            val activeStanding = (totalUsers - frozenCount - hiddenUsers).coerceAtLeast(0)
            val resolutionRate = if (totalReports > 0) ((resolvedReports * 100) / totalReports) else 100
            val activeRatio = if (totalUsers > 0) (activeStanding.toFloat() / totalUsers.toFloat()).coerceIn(0f, 1f) else 1f
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_governance_health_card"),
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
                        Text(
                            text = "Governance & Safety Health",
                            style = MaterialTheme.typography.labelLarge,
                            color = ManisoftBluePalette.SkyCyan,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Report Resolution: $resolutionRate%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (resolutionRate >= 80) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.WarningAmber,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { activeRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = ManisoftBluePalette.OnlineGreen,
                        trackColor = ManisoftBluePalette.AlertCrimson.copy(alpha = 0.45f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Active: $activeStanding • Hidden: $hiddenUsers • Frozen: $frozenCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                        Text(
                            text = buildString {
                                if (activeCallsCount > 0) {
                                    append("Live Calls: $activeCallsCount (${maxOf(totalPlatformCalls, vaultStats.totalCalls)})")
                                } else {
                                    append("Calls: ${maxOf(totalPlatformCalls, vaultStats.totalCalls)}")
                                }
                                if (activeCallLinksCount > 0) {
                                    append(" • $activeCallLinksCount Links")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeCallsCount > 0) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.SkyCyan,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ServiceStatusPill("Burn", platformConfig.allowBurnMessages)
                        ServiceStatusPill("Stories", platformConfig.allowStories)
                        ServiceStatusPill(
                            label = "Video Stories (${platformConfig.effectiveMaxVideoStorySeconds}s)",
                            enabled = platformConfig.allowStories && platformConfig.allowVideoStories,
                        )
                        ServiceStatusPill(
                            label = "Video Msgs (${platformConfig.effectiveMaxVideoMessageSeconds}s)",
                            enabled = platformConfig.allowMediaUploads && platformConfig.allowVideoMessages,
                        )
                        ServiceStatusPill(
                            label = "Shared Pins (${platformConfig.effectiveMaxPinnedMessages})",
                            enabled = platformConfig.allowSharedPins,
                        )
                        ServiceStatusPill("Group Invites", platformConfig.allowGroupInvites)
                        ServiceStatusPill("Channels", platformConfig.allowChannels)
                        ServiceStatusPill("Voice", platformConfig.allowCalls)
                        ServiceStatusPill("Video Calls", platformConfig.allowCalls && platformConfig.allowVideoCalls)
                        ServiceStatusPill("Call Links", platformConfig.allowCalls && platformConfig.allowCallLinks)
                        ServiceStatusPill("Broadcasts", platformConfig.allowBroadcasts)
                        ServiceStatusPill(
                            label = if (platformConfig.enforceAntiSpamShield) "Anti-Spam ON" else "Anti-Spam Opt-In",
                            enabled = platformConfig.enforceAntiSpamShield,
                        )
                        ServiceStatusPill(
                            label = if (platformConfig.slowModeSeconds > 0L) "Slow ${platformConfig.slowModeSeconds}s" else "Slow Off",
                            enabled = platformConfig.slowModeSeconds == 0L,
                        )
                    }
                }
            }
        }

        // Executive Engagement & Adoption Telemetry (Zero-Knowledge Aggregate Ratios)
        item {
            val onlineRate = if (totalUsers > 0) ((onlineUsers * 100) / totalUsers).coerceIn(0, 100) else 0
            val phoneAdoptionRate = if (totalUsers > 0) ((phoneLinkedUsers * 100) / totalUsers).coerceIn(0, 100) else 0
            val groupGovernanceRate = if (totalGroups > 0) ((lockedGroups * 100) / totalGroups).coerceIn(0, 100) else 0
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_engagement_telemetry_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Live Adoption & Engagement Telemetry",
                            style = MaterialTheme.typography.labelLarge,
                            color = ManisoftBluePalette.SkyCyan,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ManisoftBluePalette.BadgeBg,
                        ) {
                            Text(
                                text = "ZERO-KNOWLEDGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.SkyCyan,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }

                    // Online Active Rate
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Live Online Rate",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.TextSecondary,
                            )
                            Text(
                                text = "$onlineRate% ($onlineUsers/$totalUsers)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.OnlineGreen,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { onlineRate / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = ManisoftBluePalette.OnlineGreen,
                            trackColor = ManisoftBluePalette.ElevatedNavy,
                        )
                    }

                    // Phone-Verified Adoption
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Phone-Hash Discovery Adoption",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.TextSecondary,
                            )
                            Text(
                                text = "$phoneAdoptionRate% ($phoneLinkedUsers/$totalUsers)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.SkyCyan,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { phoneAdoptionRate / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = ManisoftBluePalette.SkyCyan,
                            trackColor = ManisoftBluePalette.ElevatedNavy,
                        )
                    }

                    // Group Pins + Invite Passes + Announcement Lock summary row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BlueMetricTile(
                            label = "Group Pins",
                            value = "$activeGroupPinsCount ($groupsWithPinsCount grp)",
                            accent = ManisoftBluePalette.SkyCyan,
                            modifier = Modifier.weight(1f),
                        )
                        BlueMetricTile(
                            label = "Invite Passes",
                            value = "$activeGroupInvitesCount",
                            accent = ManisoftBluePalette.OnlineGreen,
                            modifier = Modifier.weight(1f),
                        )
                        BlueMetricTile(
                            label = "Channels",
                            value = "$totalChannels (${formatCompactCount(totalChannelFollowers)} fol)",
                            accent = ManisoftBluePalette.ElectricBlue,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (verifiedChannels > 0 || lockedGroups > 0) {
                        Text(
                            text = "Verified Channels: $verifiedChannels/$totalChannels • Locked Groups: $groupGovernanceRate%",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onJumpToTab(1) },
                    colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Users", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { onJumpToTab(7) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (lockedGroups > 0) "Groups ($lockedGroups🔒)" else "Groups",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = { onJumpToTab(3) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Comms", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Owner Device E2EE Fingerprint",
                        style = MaterialTheme.typography.labelMedium,
                        color = ManisoftBluePalette.SkyCyan,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = keyFingerprint,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = ManisoftBluePalette.TextPrimary,
                    )
                }
            }
        }

        if (recentAuditLogs.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Recent Governance Activity",
                                style = MaterialTheme.typography.labelLarge,
                                color = ManisoftBluePalette.SkyCyan,
                                fontWeight = FontWeight.Bold,
                            )
                            TextButton(onClick = { onJumpToTab(5) }) {
                                Text("View All", color = ManisoftBluePalette.SkyCyan)
                            }
                        }
                        recentAuditLogs.forEach { evt ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (evt.severity) {
                                                "critical" -> ManisoftBluePalette.AlertCrimson
                                                "warning" -> ManisoftBluePalette.WarningAmber
                                                else -> ManisoftBluePalette.SkyCyan
                                            }
                                        )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${evt.action} • ${evt.targetLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ManisoftBluePalette.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = evt.summary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ManisoftBluePalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            val totalViews = remember(activeStatuses) { activeStatuses.sumOf { it.viewerUids.size } }
            val totalReactions = remember(activeStatuses) { activeStatuses.sumOf { it.totalReactions } }
            val uniqueAuthors = remember(activeStatuses) { activeStatuses.map { it.userId }.distinct().size }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_stories_ops_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Live Stories Ops & Engagement",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ManisoftBluePalette.SkyCyan.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = "$uniqueAuthors author(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.SkyCyan,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    val videoCount = activeStatuses.count { it.statusType == "video" }
                    val photoCount = activeStatuses.count { it.statusType == "image" }
                    val textCount = activeStatuses.count { it.statusType != "video" && it.statusType != "image" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BlueMetricTile("Stories", activeStatuses.size.toString(), ManisoftBluePalette.SkyCyan, Modifier.weight(1f))
                        BlueMetricTile("Videos", videoCount.toString(), Color(0xFFA855F7), Modifier.weight(1f))
                        BlueMetricTile("Views", totalViews.toString(), ManisoftBluePalette.OnlineGreen, Modifier.weight(1f))
                        BlueMetricTile("Reacts", totalReactions.toString(), ManisoftBluePalette.WarningAmber, Modifier.weight(1f))
                    }
                    Text(
                        text = "Breakdown: $videoCount video • $photoCount photo • $textCount text (deleting a video story purges all chunks)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ManisoftBluePalette.TextSecondary,
                    )
                }
            }
        }

        if (activeStatuses.isEmpty()) {
            item {
                Text(
                    text = "No active stories on Elzi right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ManisoftBluePalette.TextSecondary,
                )
            }
        } else {
            items(activeStatuses, key = { it.id }) { status ->
                val topReactionSummary = remember(status.reactions) {
                    status.reactionCounts.entries
                        .sortedByDescending { it.value }
                        .take(3)
                        .joinToString(" ") { "${it.key}${it.value}" }
                }
                val isVideo = status.statusType == "video"
                val isImage = status.statusType == "image"
                val mediaBadgeText = when {
                    isVideo -> "VIDEO ${status.effectiveVideoDurationSec}s"
                    isImage -> "PHOTO"
                    else -> "TEXT"
                }
                val mediaBadgeColor = when {
                    isVideo -> Color(0xFFA855F7)
                    isImage -> ManisoftBluePalette.SkyCyan
                    else -> ManisoftBluePalette.TextSecondary
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (status.authorName == OFFICIAL_ADMIN_SENDER) ManisoftBluePalette.SkyCyan.copy(alpha = 0.65f)
                        else if (isVideo) Color(0xFFA855F7).copy(alpha = 0.45f)
                        else ManisoftBluePalette.BorderBlue,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = status.authorName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ManisoftBluePalette.SkyCyan,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = mediaBadgeColor.copy(alpha = 0.18f),
                                ) {
                                    Text(
                                        text = mediaBadgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = mediaBadgeColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ManisoftBluePalette.ElevatedNavy,
                                ) {
                                    Text(
                                        text = "${status.effectiveDurationHours}h • ${formatStoryTimeRemaining(status.expiresAtMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ManisoftBluePalette.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (status.effectiveAudience == "contacts") ManisoftBluePalette.WarningAmber.copy(alpha = 0.16f)
                                    else ManisoftBluePalette.OnlineGreen.copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = if (status.effectiveAudience == "contacts") "CONTACTS" else "PUBLIC",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (status.effectiveAudience == "contacts") ManisoftBluePalette.WarningAmber
                                        else ManisoftBluePalette.OnlineGreen,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = status.text.ifBlank {
                                    if (isVideo) "[Video Story • ${status.effectiveVideoDurationSec}s]" else "[Photo Story]"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ManisoftBluePalette.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append("${status.viewerUids.size} view(s) • ${status.totalReactions} reaction(s)")
                                    if (isVideo) {
                                        val chunks = status.videoChunkCount ?: 0L
                                        val sizeKb = ((status.videoSizeBytes ?: 0L) / 1024L)
                                        if (chunks > 0L) append(" • $chunks chunk(s)")
                                        if (sizeKb > 0L) append(" (${sizeKb} KB)")
                                    }
                                    if (topReactionSummary.isNotBlank()) append(" • $topReactionSummary")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.TextSecondary,
                            )
                        }
                        if (isOwnerAdmin) {
                            IconButton(
                                onClick = { onDeleteStatus(status.id) },
                                modifier = Modifier.testTag("admin_delete_story_${status.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteForever,
                                    contentDescription = "Delete Story",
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
}

@Composable
private fun BlueMetricTile(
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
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

@Composable
private fun ServiceStatusPill(label: String, enabled: Boolean) {
    val accent = if (enabled) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.AlertCrimson
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f)),
    ) {
        Text(
            text = if (enabled) "$label: ON" else "$label: PAUSED",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ManisoftSecurityTab(
    newPin: String,
    onPinChange: (String) -> Unit,
    stealthMode: Boolean,
    onStealthChange: (Boolean) -> Unit,
    rawCipherRecords: List<RawCipherRecord>,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = ManisoftBluePalette.SkyCyan)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Passcode & Stealth Privacy",
                            style = MaterialTheme.typography.titleMedium,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedTextField(
                        value = newPin,
                        onValueChange = onPinChange,
                        label = { Text("Command Center Passcode") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = manisoftBlueTextFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = ManisoftBluePalette.SkyCyan)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Stealth Preview Mode",
                                style = MaterialTheme.typography.titleSmall,
                                color = ManisoftBluePalette.TextPrimary,
                            )
                            Text(
                                text = "Mask message previews on your Chats list screen",
                                style = MaterialTheme.typography.bodySmall,
                                color = ManisoftBluePalette.TextSecondary,
                            )
                        }
                        Switch(
                            checked = stealthMode,
                            onCheckedChange = onStealthChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ManisoftBluePalette.RoyalBlue,
                            ),
                        )
                    }

                    Button(
                        onClick = onSave,
                        enabled = newPin.length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Security Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ManisoftBluePalette.BadgeBg,
                border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ManisoftBluePalette.SkyCyan)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Live AES-256-GCM Ciphertext Inspector — zero plaintext ever leaves devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ManisoftBluePalette.TextPrimary,
                    )
                }
            }
        }

        if (rawCipherRecords.isEmpty()) {
            item {
                Text(
                    text = "Open any chat to inspect its live AES-256-GCM ciphertexts here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ManisoftBluePalette.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        } else {
            items(rawCipherRecords, key = { it.messageId }) { rec ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${rec.senderName} • ${rec.messageType.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ManisoftBluePalette.SkyCyan,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = formatMessageTime(rec.createdAtMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = ManisoftBluePalette.TextSecondary,
                            )
                        }
                        Text(
                            text = "CT: ${rec.ciphertextPreview}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextPrimary,
                        )
                        Text(
                            text = "IV: ${rec.ivPreview}" + if (rec.hasEncryptedMedia) "  •  [+AES MEDIA]" else "",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun manisoftBlueTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = ManisoftBluePalette.TextPrimary,
    unfocusedTextColor = ManisoftBluePalette.TextPrimary,
    focusedBorderColor = ManisoftBluePalette.SkyCyan,
    unfocusedBorderColor = ManisoftBluePalette.BorderBlue,
    focusedLabelColor = ManisoftBluePalette.SkyCyan,
    unfocusedLabelColor = ManisoftBluePalette.TextSecondary,
    cursorColor = ManisoftBluePalette.SkyCyan,
    focusedContainerColor = ManisoftBluePalette.ElevatedNavy,
    unfocusedContainerColor = ManisoftBluePalette.ElevatedNavy,
)
