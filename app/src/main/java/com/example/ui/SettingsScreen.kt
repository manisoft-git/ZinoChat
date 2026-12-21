package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DensitySmall
import androidx.compose.material.icons.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.BuildConfig
import com.example.R
import com.example.data.AppAppearanceMode
import com.example.data.AppAppearanceStore
import com.example.data.AppColorTheme
import com.example.data.AppPersonalizationStore
import com.example.data.BubbleShapeStyle
import com.example.data.ChatFontScaleStore
import com.example.data.ChatFontSize
import com.example.data.ChatLockStore
import com.example.data.DirectoryProfile
import com.example.data.ElziNotificationManager
import com.example.data.GhostPrivacyStore
import com.example.data.NotificationPrefStore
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
    onSavePhoneAndPrivacy: (phoneNumber: String, isPrivateAccount: Boolean) -> Unit = { _, _ -> },
    onUpdateAccountSettings: (dataSaverEnabled: Boolean, readReceiptsEnabled: Boolean) -> Unit,
    onGhostPresenceChanged: (appearOffline: Boolean) -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    knownProfiles: List<DirectoryProfile> = emptyList(),
    enforceAntiSpamShieldGlobal: Boolean = false,
    onUnblockUser: (uid: String, name: String) -> Unit = { _, _ -> },
    onToggleSilenceUnknownCallers: (Boolean) -> Unit = {},
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val openSecretPanel = LocalSecretPanelTrigger.current
    val appearanceMode by AppAppearanceStore.mode.collectAsStateWithLifecycle()
    val personalization by AppPersonalizationStore.prefs.collectAsStateWithLifecycle()
    val chatFontSize by ChatFontScaleStore.fontSize.collectAsStateWithLifecycle()
    val hasChatLockPin by ChatLockStore.hasPin.collectAsStateWithLifecycle()
    val lockedChatIds by ChatLockStore.lockedChatIds.collectAsStateWithLifecycle()
    val ghostPrivacy by GhostPrivacyStore.settings.collectAsStateWithLifecycle()
    val notifPrefs by NotificationPrefStore.prefs.collectAsStateWithLifecycle()
    val notificationManager = remember(context) { ElziNotificationManager(context) }
    var notificationsAllowed by remember { mutableStateOf(notificationManager.canPostNotifications()) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted || notificationManager.canPostNotifications()
    }

    var showEditProfileSheet by remember { mutableStateOf(false) }
    var showPhonePrivacyDialog by remember { mutableStateOf(false) }
    var showContactCardDialog by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showBubbleStyleDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showChatLockDialog by remember { mutableStateOf(false) }
    var showBlockedContactsSheet by remember { mutableStateOf(false) }
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val dataSaverEnabled = userAccount?.dataSaverEnabled ?: false
    val readReceiptsEnabled = userAccount?.readReceiptsEnabled ?: true
    val blockedUids = userAccount?.blockedUids.orEmpty()
    val silenceUnknownCallers = (userAccount?.silenceUnknownCallers == true) || enforceAntiSpamShieldGlobal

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
                IconButton(
                    onClick = { showContactCardDialog = true },
                    modifier = Modifier.testTag("settings_qr_card_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCode2,
                        contentDescription = "My Elzi Card",
                        tint = MaterialTheme.colorScheme.primary,
                    )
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

            // Phone Number & Public/Private Account Visibility
            val isAccountPublic = ownProfile?.discoverable ?: true
            val maskedPhone = com.example.data.PhoneContactsManager.maskPhoneForDisplay(userAccount?.phoneNumber)
            SettingsActionRow(
                icon = if (isAccountPublic) Icons.Filled.Public else Icons.Filled.Lock,
                title = "Phone & account privacy",
                subtitle = "${if (isAccountPublic) "Public (visible to all)" else "Private (contacts only)"} • $maskedPhone",
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = { showPhonePrivacyDialog = true },
                modifier = Modifier.testTag("settings_phone_privacy_row"),
            )

            // Invite & Share Elzi App with Friends
            SettingsActionRow(
                icon = Icons.Filled.Share,
                title = "Invite a friend (with App)",
                subtitle = "Share the Elzi app & invite link so friends can join immediately",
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

            // App Accent Color Palette (6 handcrafted palettes — not everyone likes pink!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("settings_color_theme_section"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App color theme",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${personalization.colorTheme.label} • Applies across the entire app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppColorTheme.entries.forEach { palette ->
                        val isSelected = personalization.colorTheme == palette
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { AppPersonalizationStore.setColorTheme(context, palette) }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("color_theme_option_${palette.id}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(palette.swatchHex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                        }
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected theme ${palette.label}",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Text(
                                text = palette.label.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Message Bubble Shape
            SettingsActionRow(
                icon = Icons.Filled.ChatBubbleOutline,
                title = "Message bubble style",
                subtitle = personalization.bubbleStyle.label,
                onClick = { showBubbleStyleDialog = true },
                modifier = Modifier.testTag("settings_bubble_style_row"),
            )

            // Chat Text Size
            SettingsActionRow(
                icon = Icons.Filled.FormatSize,
                title = "Chat text size",
                subtitle = chatFontSize.label,
                onClick = { showFontSizeDialog = true },
                modifier = Modifier.testTag("settings_font_size_row"),
            )

            // Enter Key Sends Message
            SettingsSwitchRow(
                icon = Icons.Filled.KeyboardReturn,
                title = "Enter key sends",
                subtitle = "Pressing Enter on your keyboard sends the message immediately",
                checked = personalization.enterKeySends,
                onCheckedChange = { AppPersonalizationStore.setEnterKeySends(context, it) },
                switchTestTag = "enter_key_sends_switch",
            )

            // Compact Chat List Density
            SettingsSwitchRow(
                icon = Icons.Filled.DensitySmall,
                title = "Compact chat list",
                subtitle = "Show more conversations on screen with tighter spacing",
                checked = personalization.compactChatList,
                onCheckedChange = { AppPersonalizationStore.setCompactChatList(context, it) },
                switchTestTag = "compact_chat_list_switch",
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

            // Stranger Call Shield (Silence Unknown Callers)
            SettingsSwitchRow(
                icon = Icons.Filled.Shield,
                title = "Silence unknown callers",
                subtitle = if (enforceAntiSpamShieldGlobal) {
                    "Active globally via Mani\$oft Anti-Spam Shield • Unknown callers silenced"
                } else {
                    "Silence incoming calls from people not in your chats or synced contacts"
                },
                checked = silenceUnknownCallers,
                onCheckedChange = { enabled ->
                    if (!enforceAntiSpamShieldGlobal) {
                        onToggleSilenceUnknownCallers(enabled)
                    }
                },
                switchTestTag = "silence_unknown_callers_switch",
            )

            // Blocked Contacts Manager
            SettingsActionRow(
                icon = Icons.Filled.Block,
                title = "Blocked contacts",
                subtitle = if (blockedUids.isEmpty()) {
                    "None • Blocked contacts cannot call or notify you"
                } else {
                    "${blockedUids.size} blocked • Tap to view & unblock"
                },
                iconTint = if (blockedUids.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                onClick = { showBlockedContactsSheet = true },
                modifier = Modifier.testTag("settings_blocked_contacts_row"),
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )

            // WhatsApp-style Notifications Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (notificationsAllowed) "• ENABLED" else "• PERMISSION NEEDED",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (notificationsAllowed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            if (!notificationsAllowed) {
                SettingsActionRow(
                    icon = Icons.Filled.Notifications,
                    title = "Enable push alerts",
                    subtitle = "Allow heads-up banners for messages and incoming calls",
                    iconTint = MaterialTheme.colorScheme.error,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }.onFailure {
                                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(fallback)
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_enable_notifications_row"),
                )
            }

            SettingsSwitchRow(
                icon = Icons.Filled.Notifications,
                title = "Message notifications",
                subtitle = "Show heads-up alerts for incoming chats & groups",
                checked = notifPrefs.messagesEnabled,
                onCheckedChange = { NotificationPrefStore.setMessagesEnabled(context, it) },
                switchTestTag = "notif_messages_switch",
            )

            SettingsSwitchRow(
                icon = Icons.Filled.Call,
                title = "Incoming call alerts",
                subtitle = "Ring with high-priority banners for voice & video calls",
                checked = notifPrefs.callsEnabled,
                onCheckedChange = { NotificationPrefStore.setCallsEnabled(context, it) },
                switchTestTag = "notif_calls_switch",
            )

            SettingsSwitchRow(
                icon = Icons.Filled.Visibility,
                title = "Message previews",
                subtitle = if (userAccount?.stealthMode == true) {
                    "Hidden automatically while Stealth Mode is active"
                } else {
                    "Show sender & message text in notification banners"
                },
                checked = notifPrefs.showPreviews && userAccount?.stealthMode != true,
                onCheckedChange = { NotificationPrefStore.setShowPreviews(context, it) },
                switchTestTag = "notif_previews_switch",
            )

            SettingsSwitchRow(
                icon = Icons.Filled.Vibration,
                title = "Vibrate on alert",
                subtitle = "Gentle haptic pulse when new messages arrive",
                checked = notifPrefs.vibrateEnabled,
                onCheckedChange = { NotificationPrefStore.setVibrateEnabled(context, it) },
                switchTestTag = "notif_vibrate_switch",
            )

            SettingsActionRow(
                icon = Icons.Filled.NotificationsActive,
                title = "Send test notification",
                subtitle = "Preview a live Elzi heads-up notification right now",
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = {
                    notificationsAllowed = notificationManager.canPostNotifications()
                    if (!notificationsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSendTestNotification()
                    }
                },
                modifier = Modifier.testTag("settings_test_notification_row"),
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )

            // Ghost Privacy Mode Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Ghost Privacy Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                if (ghostPrivacy.isAnyActive) {
                    Text(
                        text = "• ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            SettingsSwitchRow(
                icon = Icons.Filled.EditOff,
                title = "Hide typing indicator",
                subtitle = "Compose messages silently without showing \"typing…\"",
                checked = ghostPrivacy.hideTypingIndicator,
                onCheckedChange = { GhostPrivacyStore.setHideTyping(context, it) },
                switchTestTag = "ghost_hide_typing_switch",
            )

            SettingsSwitchRow(
                icon = Icons.Filled.VisibilityOff,
                title = "Ghost read mode",
                subtitle = "Read incoming messages without sending blue checkmarks",
                checked = ghostPrivacy.ghostReadMode,
                onCheckedChange = { GhostPrivacyStore.setGhostRead(context, it) },
                switchTestTag = "ghost_read_mode_switch",
            )

            SettingsSwitchRow(
                icon = Icons.Filled.CloudOff,
                title = "Appear offline",
                subtitle = "Hide your live Online presence dot from contacts",
                checked = ghostPrivacy.appearOffline,
                onCheckedChange = { enabled ->
                    GhostPrivacyStore.setAppearOffline(context, enabled)
                    onGhostPresenceChanged(enabled)
                },
                switchTestTag = "ghost_appear_offline_switch",
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp),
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
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Elzi v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                )
            }
        }
    }

    if (showBlockedContactsSheet) {
        val profilesByUid = remember(knownProfiles) { knownProfiles.associateBy { it.userId } }
        ModalBottomSheet(
            onDismissRequest = { showBlockedContactsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .testTag("blocked_contacts_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = "Blocked Contacts (${blockedUids.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = "Blocked users cannot ring you with calls, their stories are hidden, and their chat alerts are silenced.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (blockedUids.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "No blocked contacts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "You can block any contact from the ⋮ menu inside a chat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(blockedUids, key = { it }) { uid ->
                            val profile = profilesByUid[uid]
                            val resolvedName = profile?.displayName?.ifBlank { null } ?: "Elzi User (${uid.take(6)})"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MonogramAvatar(
                                    name = resolvedName,
                                    colorIndex = profile?.avatarColor?.toInt() ?: (kotlin.math.abs(uid.hashCode()) % 8),
                                    size = 42.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = resolvedName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val handleText = profile?.handle?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "Blocked contact"
                                    Text(
                                        text = handleText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(
                                    onClick = { onUnblockUser(uid, resolvedName) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("unblock_user_$uid"),
                                ) {
                                    Text("Unblock", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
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

    if (showBubbleStyleDialog) {
        AlertDialog(
            onDismissRequest = { showBubbleStyleDialog = false },
            icon = { Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Message Bubble Style") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BubbleShapeStyle.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    AppPersonalizationStore.setBubbleStyle(context, option)
                                    showBubbleStyleDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("bubble_style_option_${option.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = personalization.bubbleStyle == option,
                                onClick = {
                                    AppPersonalizationStore.setBubbleStyle(context, option)
                                    showBubbleStyleDialog = false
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
                TextButton(onClick = { showBubbleStyleDialog = false }) {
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

    if (showContactCardDialog) {
        ElziContactCardDialog(
            profile = ownProfile,
            onShareInvite = onInviteFriends,
            onDismiss = { showContactCardDialog = false },
        )
    }

    if (showPhonePrivacyDialog) {
        PhoneAndPrivacyOnboardingDialog(
            initialPhone = userAccount?.phoneNumber.orEmpty(),
            initialIsPrivate = !(ownProfile?.discoverable ?: true),
            isFirstTimeOnboarding = false,
            onSave = { phone, isPrivate ->
                onSavePhoneAndPrivacy(phone, isPrivate)
                showPhonePrivacyDialog = false
            },
            onKeepPublicDefault = { showPhonePrivacyDialog = false },
            onDismiss = { showPhonePrivacyDialog = false },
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
