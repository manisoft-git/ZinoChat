package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AppAppearanceMode
import com.example.data.AppAppearanceStore
import com.example.data.ChatFontScaleStore
import com.example.data.ChatFontSize
import com.example.data.ChatLockStore
import com.example.data.DirectoryProfile
import com.example.data.UserAccount
import com.example.ui.theme.AvatarPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    ownProfile: DirectoryProfile?,
    userAccount: UserAccount?,
    starredCount: Int,
    onOpenStarred: () -> Unit,
    onInviteFriends: () -> Unit,
    onSaveProfile: (displayName: String, handle: String, statusBio: String, avatarColor: Int, discoverable: Boolean) -> Unit,
    onUpdateAccountSettings: (dataSaverEnabled: Boolean, readReceiptsEnabled: Boolean) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val openSecretPanel = LocalSecretPanelTrigger.current
    val appearanceMode by AppAppearanceStore.mode.collectAsStateWithLifecycle()
    val chatFontSize by ChatFontScaleStore.fontSize.collectAsStateWithLifecycle()
    val hasChatLockPin by ChatLockStore.hasPin.collectAsStateWithLifecycle()
    val lockedChatIds by ChatLockStore.lockedChatIds.collectAsStateWithLifecycle()

    var showEditProfileSheet by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showChatLockDialog by remember { mutableStateOf(false) }
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val dataSaverEnabled = userAccount?.dataSaverEnabled ?: false
    val readReceiptsEnabled = userAccount?.readReceiptsEnabled ?: true

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // Clean Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Profile Row (Tap to edit)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showEditProfileSheet = true }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag("edit_profile_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonogramAvatar(
                    name = ownProfile?.displayName?.ifBlank { "Elzi" } ?: "Elzi",
                    colorIndex = ownProfile?.avatarColor?.toInt() ?: 0,
                    size = 60.dp,
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ownProfile?.displayName?.ifBlank { "Elzi User" } ?: "Elzi User",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = ownProfile?.statusBio?.ifBlank { "Hey there! I am using Elzi." }
                            ?: "Hey there! I am using Elzi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!ownProfile?.handle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "@${ownProfile?.handle.orEmpty()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Edit profile",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )

            // Invite & Share Elzi with Friends
            SettingsActionRow(
                icon = Icons.Filled.Share,
                title = "Invite a friend",
                subtitle = "Share Elzi so friends can chat with you",
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = onInviteFriends,
                modifier = Modifier.testTag("settings_invite_friends"),
            )

            // Starred Messages
            SettingsActionRow(
                icon = Icons.Filled.Star,
                title = "Starred messages",
                subtitle = if (starredCount == 0) "None" else "$starredCount saved",
                onClick = onOpenStarred,
                modifier = Modifier.testTag("settings_starred_card"),
            )

            // Appearance (Light / Dark / System)
            SettingsActionRow(
                icon = Icons.Filled.DarkMode,
                title = "Appearance",
                subtitle = appearanceMode.label,
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = { showAppearanceDialog = true },
                modifier = Modifier.testTag("settings_appearance_row"),
            )

            // Chat Text Size
            SettingsActionRow(
                icon = Icons.Filled.FormatSize,
                title = "Chat text size",
                subtitle = chatFontSize.label,
                onClick = { showFontSizeDialog = true },
                modifier = Modifier.testTag("settings_font_size_row"),
            )

            // Chat Lock PIN
            SettingsActionRow(
                icon = Icons.Filled.Lock,
                title = "Chat Lock PIN",
                subtitle = if (hasChatLockPin) {
                    val count = lockedChatIds.size
                    if (count == 0) "PIN active • Long-press any chat to lock"
                    else "PIN active • $count ${if (count == 1) "chat" else "chats"} locked"
                } else {
                    "Protect private chats with a 4–6 digit PIN"
                },
                onClick = { showChatLockDialog = true },
                modifier = Modifier.testTag("settings_chat_lock_row"),
            )

            // Read Receipts
            SettingsSwitchRow(
                icon = Icons.Filled.Visibility,
                title = "Read receipts",
                subtitle = "Show checkmarks when messages are read",
                checked = readReceiptsEnabled,
                onCheckedChange = { onUpdateAccountSettings(dataSaverEnabled, it) },
                switchTestTag = "read_receipts_switch",
            )

            // Storage & Data
            SettingsSwitchRow(
                icon = Icons.Filled.DataSaverOn,
                title = "Data saver",
                subtitle = "Use less data when sending photos",
                checked = dataSaverEnabled,
                onCheckedChange = { onUpdateAccountSettings(it, readReceiptsEnabled) },
                switchTestTag = "data_saver_switch",
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )

            // Sign out
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSignOutClick)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("sign_out_button"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.action_sign_out),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = userAccount?.email ?: "Switch Google account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(36.dp))

            // Subtle WhatsApp-style "from Mani$oft" footer (silent 5-tap secret trigger)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        val now = System.currentTimeMillis()
                        tapCount = if (now - lastTapMs <= 1600L) tapCount + 1 else 1
                        lastTapMs = now
                        if (tapCount >= 5) {
                            tapCount = 0
                            openSecretPanel()
                        }
                    }
                    .testTag("manisoft_footer_trigger"),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "from",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Mani\$oft",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }

    if (showEditProfileSheet) {
        var displayName by remember(ownProfile) { mutableStateOf(ownProfile?.displayName ?: "") }
        var handle by remember(ownProfile) { mutableStateOf(ownProfile?.handle ?: "") }
        var statusBio by remember(ownProfile) { mutableStateOf(ownProfile?.statusBio ?: "") }
        var avatarColor by remember(ownProfile) { mutableIntStateOf(ownProfile?.avatarColor?.toInt() ?: 0) }
        var discoverable by remember(ownProfile) { mutableStateOf(ownProfile?.discoverable ?: true) }

        LaunchedEffect(ownProfile?.userId) {
            if (ownProfile != null) {
                displayName = ownProfile.displayName
                handle = ownProfile.handle
                statusBio = ownProfile.statusBio
                avatarColor = ownProfile.avatarColor.toInt().coerceIn(0, AvatarPalette.lastIndex)
                discoverable = ownProfile.discoverable
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showEditProfileSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.titleLarge,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AvatarPalette.forEachIndexed { idx, color ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (avatarColor == idx) Modifier.border(2.5.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable { avatarColor = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (avatarColor == idx) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 60) displayName = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_display_name_input"),
                )

                OutlinedTextField(
                    value = handle,
                    onValueChange = { if (it.length <= 32) handle = it },
                    label = { Text("Username") },
                    prefix = { Text("@") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_handle_input"),
                )

                OutlinedTextField(
                    value = statusBio,
                    onValueChange = { if (it.length <= 140) statusBio = it },
                    label = { Text("About") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_bio_input"),
                )

                Button(
                    onClick = {
                        onSaveProfile(displayName, handle, statusBio, avatarColor, discoverable)
                        showEditProfileSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_profile_button"),
                    shape = RoundedCornerShape(25.dp),
                ) {
                    Text("Save")
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showAppearanceDialog) {
        AlertDialog(
            onDismissRequest = { showAppearanceDialog = false },
            icon = { Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Appearance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppAppearanceMode.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    AppAppearanceStore.setMode(context, option)
                                    showAppearanceDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("appearance_option_${option.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = appearanceMode == option,
                                onClick = {
                                    AppAppearanceStore.setMode(context, option)
                                    showAppearanceDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppearanceDialog = false }) {
                    Text("Close")
                }
            },
        )
    }

    if (showFontSizeDialog) {
        AlertDialog(
            onDismissRequest = { showFontSizeDialog = false },
            icon = { Icon(Icons.Filled.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Chat Text Size") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChatFontSize.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    ChatFontScaleStore.setFontSize(context, option)
                                    showFontSizeDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("font_size_option_${option.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = chatFontSize == option,
                                onClick = {
                                    ChatFontScaleStore.setFontSize(context, option)
                                    showFontSizeDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontSizeDialog = false }) {
                    Text("Close")
                }
            },
        )
    }

    if (showChatLockDialog) {
        ChatLockPinDialog(
            mode = if (hasChatLockPin) ChatLockPinMode.MANAGE_PIN else ChatLockPinMode.SET_PIN,
            onPinSuccess = { showChatLockDialog = false },
            onDismiss = { showChatLockDialog = false },
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTestTag),
        )
    }
}
