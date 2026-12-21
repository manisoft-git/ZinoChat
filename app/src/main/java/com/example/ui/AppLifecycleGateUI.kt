package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.AppLifecycleGateState
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.PlatformConfig

fun openSafeHttpsUrl(context: Context, url: String?) {
    val clean = url?.trim().orEmpty()
    if (!clean.startsWith("https://", ignoreCase = true)) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

/**
 * Non-blocking amber/sapphire warning banner shown when a user is running an outdated build
 * below PlatformConfig.latestVersionCode.
 */
@Composable
fun OutdatedVersionWarningBanner(
    platformConfig: PlatformConfig,
    onOpenUpdateUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val customMsg = platformConfig.updateWarningMessage.ifBlank {
        "Elzi Build #${platformConfig.latestVersionCode} is ready. Install directly over your current app — do NOT uninstall (your chats & E2EE keys stay intact)."
    }
    val updateUrl = platformConfig.safeHttpsUpdateUrl
    Surface(
        color = ManisoftBluePalette.WarningAmber.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, ManisoftBluePalette.WarningAmber.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("outdated_version_warning_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = ManisoftBluePalette.WarningAmber,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "In-Place Update Ready • v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE} → #${platformConfig.latestVersionCode})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = customMsg,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (updateUrl != null) {
                Button(
                    onClick = { onOpenUpdateUrl(updateUrl) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("outdated_banner_update_button"),
                ) {
                    Text("Update", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Shown exclusively to the verified Mani$oft owner when a global kill-switch or version gate
 * is active for regular users so the owner always has full visibility & 1-tap restore access.
 */
@Composable
fun OwnerLifecycleOverrideBanner(
    platformConfig: PlatformConfig,
    onOpenCommandCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isKilled = platformConfig.appKillSwitch
    val accent = if (isKilled) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.RoyalBlue
    Surface(
        color = accent.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenCommandCenter)
            .testTag("owner_lifecycle_override_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (isKilled) Icons.Filled.PowerSettingsNew else Icons.Filled.AdminPanelSettings,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isKilled) {
                        "OWNER OVERRIDE • REMOTE KILL-SWITCH ACTIVE"
                    } else {
                        "OWNER OVERRIDE • Version Gate (Block < #${platformConfig.minRequiredVersionCode}, Warn < #${platformConfig.latestVersionCode})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Regular users are currently restricted • Tap to open Mani\$oft Controls",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Full-screen lockout gate displayed when the Mani$oft owner engages the Remote Kill-Switch
 * OR retires an outdated app build below PlatformConfig.minRequiredVersionCode.
 */
@Composable
fun AppBlockedOrKilledScreen(
    gateState: AppLifecycleGateState,
    platformConfig: PlatformConfig,
    onOpenUpdateUrl: (String) -> Unit,
    onSignOutClick: () -> Unit,
    onOwnerSecretTrigger: () -> Unit,
) {
    val isKilled = gateState == AppLifecycleGateState.KILL_SWITCHED
    val accent = if (isKilled) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.RoyalBlue
    val updateUrl = platformConfig.safeHttpsUpdateUrl
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val headline = if (isKilled) {
        "Elzi Has Been Deactivated"
    } else {
        "Update Required"
    }

    val bodyMessage = if (isKilled) {
        platformConfig.killSwitchMessage.ifBlank {
            "Access to this version of Elzi has been stopped by $OFFICIAL_ADMIN_SENDER. Messaging, calls, and stories are currently disabled."
        }
    } else {
        platformConfig.updateWarningMessage.ifBlank {
            "Your installed build (v${BuildConfig.VERSION_NAME} • Build #${BuildConfig.VERSION_CODE}) needs an in-place update to Build #${platformConfig.minRequiredVersionCode}+. Do NOT uninstall Elzi — installing over the current app keeps all chats, E2EE keys, and login intact."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF061124),
                        Color(0xFF0B1C38),
                        Color(0xFF061124),
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag(if (isKilled) "app_kill_switch_screen" else "app_version_blocked_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ManisoftBluePalette.CardNavy,
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isKilled) Icons.Filled.Block else Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(36.dp),
                        )
                    }

                    Text(
                        text = OFFICIAL_ADMIN_SENDER,
                        style = MaterialTheme.typography.labelMedium,
                        color = ManisoftBluePalette.SkyCyan,
                        fontWeight = FontWeight.Bold,
                    )

                    Text(
                        text = headline,
                        style = MaterialTheme.typography.headlineSmall,
                        color = ManisoftBluePalette.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = bodyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ManisoftBluePalette.TextSecondary,
                        textAlign = TextAlign.Center,
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ManisoftBluePalette.ElevatedNavy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (isKilled) {
                                "Installed Build: v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE}) • Status: Stopped"
                            } else {
                                "Installed: Build #${BuildConfig.VERSION_CODE} • Required: Build #${platformConfig.minRequiredVersionCode}+"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.SkyCyan,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }

                    if (updateUrl != null) {
                        Button(
                            onClick = { onOpenUpdateUrl(updateUrl) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ManisoftBluePalette.RoyalBlue,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("blocked_screen_update_button"),
                        ) {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Update In-Place (Keep Data)", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOutClick,
                        border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("blocked_screen_sign_out_button"),
                    ) {
                        Text("Switch Account / Sign Out", color = ManisoftBluePalette.TextSecondary)
                    }
                }
            }

            // Emergency 5-tap Mani$oft footer so owner can always recover console access
            Column(
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        val now = System.currentTimeMillis()
                        tapCount = if (now - lastTapMs <= 1600L) tapCount + 1 else 1
                        lastTapMs = now
                        if (tapCount >= 5) {
                            tapCount = 0
                            onOwnerSecretTrigger()
                        }
                    }
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "from",
                    style = MaterialTheme.typography.labelSmall,
                    color = ManisoftBluePalette.TextSecondary,
                )
                Text(
                    text = "Mani\$oft",
                    style = MaterialTheme.typography.titleSmall,
                    color = ManisoftBluePalette.SkyCyan,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }
}

/**
 * Sapphire-Blue Mani$oft Executive Command Center module for Version Governance
 * (outdated version warnings, minimum required version enforcement) and Remote App Kill-Switch.
 */
@Composable
fun ManisoftVersionAndKillSwitchCard(
    config: PlatformConfig,
    isOwnerAdmin: Boolean,
    onSaveConfig: (PlatformConfig) -> Unit,
) {
    var latestVersion by remember(config.latestVersionCode) { mutableLongStateOf(config.latestVersionCode.coerceAtLeast(1L)) }
    var minRequiredVersion by remember(config.minRequiredVersionCode) { mutableLongStateOf(config.minRequiredVersionCode.coerceAtLeast(1L)) }
    var updateWarningMsg by remember(config.updateWarningMessage) { mutableStateOf(config.updateWarningMessage) }
    var updateUrl by remember(config.updateUrl) { mutableStateOf(config.updateUrl) }
    var killSwitchMsg by remember(config.killSwitchMessage) { mutableStateOf(config.killSwitchMessage) }
    var showKillSwitchConfirm by remember { mutableStateOf(false) }

    val urlInvalid = updateUrl.trim().isNotEmpty() && !updateUrl.trim().startsWith("https://", ignoreCase = true)

    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = ManisoftBluePalette.TextPrimary,
        unfocusedTextColor = ManisoftBluePalette.TextPrimary,
        focusedBorderColor = ManisoftBluePalette.SkyCyan,
        unfocusedBorderColor = ManisoftBluePalette.BorderBlue,
        focusedContainerColor = ManisoftBluePalette.ElevatedNavy,
        unfocusedContainerColor = ManisoftBluePalette.ElevatedNavy,
        focusedLabelColor = ManisoftBluePalette.SkyCyan,
        unfocusedLabelColor = ManisoftBluePalette.TextSecondary,
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Outdated Version Warning & Minimum Build Gate Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ManisoftBluePalette.CardNavy,
            border = BorderStroke(
                1.dp,
                if (minRequiredVersion > BuildConfig.VERSION_CODE || latestVersion > BuildConfig.VERSION_CODE) {
                    ManisoftBluePalette.WarningAmber.copy(alpha = 0.75f)
                } else {
                    ManisoftBluePalette.SkyCyan.copy(alpha = 0.45f)
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_version_governance_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = ManisoftBluePalette.SkyCyan,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Version Warnings & Enforcement",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Current Installed Build: v${BuildConfig.VERSION_NAME} (Build #${BuildConfig.VERSION_CODE}) • In-Place Upgrade Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = ManisoftBluePalette.SkyCyan,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ManisoftBluePalette.OnlineGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ManisoftBluePalette.OnlineGreen.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Zero-Uninstall Updates Enabled: Package ID (com.aistudio.elzino.mxqrvk) and keystore stay locked while Build # increments each release, so Android shows 'Update' without deleting chats or E2EE keys.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ManisoftBluePalette.TextPrimary,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                // Soft Warning Stepper
                VersionStepperRow(
                    title = "Warn Outdated Below Build #",
                    subtitle = if (latestVersion <= 1L) "No outdated warning active"
                    else "Builds < #$latestVersion see a live update warning banner",
                    value = latestVersion,
                    enabled = isOwnerAdmin,
                    onDecrement = { latestVersion = (latestVersion - 1L).coerceAtLeast(1L) },
                    onIncrement = { latestVersion = (latestVersion + 1L).coerceAtMost(999_999L) },
                    decTag = "admin_warn_version_dec",
                    incTag = "admin_warn_version_inc",
                )

                // Hard Block Stepper
                VersionStepperRow(
                    title = "Stop App Below Build #",
                    subtitle = if (minRequiredVersion <= 1L) "All builds allowed to run"
                    else "Builds < #$minRequiredVersion are BLOCKED from working",
                    value = minRequiredVersion,
                    enabled = isOwnerAdmin,
                    onDecrement = { minRequiredVersion = (minRequiredVersion - 1L).coerceAtLeast(1L) },
                    onIncrement = {
                        minRequiredVersion = (minRequiredVersion + 1L).coerceAtMost(999_999L)
                        if (latestVersion < minRequiredVersion) latestVersion = minRequiredVersion
                    },
                    decTag = "admin_min_version_dec",
                    incTag = "admin_min_version_inc",
                )

                OutlinedTextField(
                    value = updateWarningMsg,
                    onValueChange = { if (it.length <= 280) updateWarningMsg = it },
                    label = { Text("Custom outdated version warning message") },
                    placeholder = { Text("Please install the newest Elzi update for security & features.") },
                    minLines = 2,
                    maxLines = 3,
                    colors = tfColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_update_warning_input"),
                )

                OutlinedTextField(
                    value = updateUrl,
                    onValueChange = { if (it.length <= 300) updateUrl = it },
                    label = { Text("Update download link (https://... optional)") },
                    singleLine = true,
                    isError = urlInvalid,
                    supportingText = {
                        if (urlInvalid) {
                            Text("Link must start with https://", color = ManisoftBluePalette.AlertCrimson)
                        }
                    },
                    colors = tfColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_update_url_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            onSaveConfig(
                                config.copy(
                                    latestVersionCode = latestVersion,
                                    minRequiredVersionCode = minRequiredVersion,
                                    updateWarningMessage = updateWarningMsg.trim(),
                                    updateUrl = if (urlInvalid) "" else updateUrl.trim(),
                                )
                            )
                        },
                        enabled = isOwnerAdmin && !urlInvalid,
                        colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_save_version_rules_button"),
                    ) {
                        Text("Apply Version Rules", fontWeight = FontWeight.Bold)
                    }
                    if (config.latestVersionCode > 1L || config.minRequiredVersionCode > 1L) {
                        OutlinedButton(
                            onClick = {
                                latestVersion = 1L
                                minRequiredVersion = 1L
                                updateWarningMsg = ""
                                onSaveConfig(
                                    config.copy(
                                        latestVersionCode = 1L,
                                        minRequiredVersionCode = 1L,
                                        updateWarningMessage = "",
                                    )
                                )
                            },
                            enabled = isOwnerAdmin,
                            border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Reset", color = ManisoftBluePalette.TextSecondary)
                        }
                    }
                }
            }
        }

        // 2. Master Remote App Kill-Switch Card (Stop App From Working Globally)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (config.appKillSwitch) ManisoftBluePalette.AlertCrimson.copy(alpha = 0.22f)
            else ManisoftBluePalette.CardNavy,
            border = BorderStroke(
                1.5.dp,
                if (config.appKillSwitch) ManisoftBluePalette.AlertCrimson
                else ManisoftBluePalette.AlertCrimson.copy(alpha = 0.55f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_kill_switch_card"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = null,
                        tint = ManisoftBluePalette.AlertCrimson,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Remote App Kill-Switch",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = if (config.appKillSwitch) {
                                "ENGAGED — App is stopped for all non-owner users right now"
                            } else {
                                "Immediately stop Elzi from working on all user devices (owner stays unlocked)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (config.appKillSwitch) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.TextSecondary,
                            fontWeight = if (config.appKillSwitch) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }

                OutlinedTextField(
                    value = killSwitchMsg,
                    onValueChange = { if (it.length <= 280) killSwitchMsg = it },
                    label = { Text("Deactivation message shown to blocked users") },
                    placeholder = { Text("This build of Elzi has been retired by Mani\$oft.") },
                    minLines = 2,
                    maxLines = 3,
                    colors = tfColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_kill_switch_message_input"),
                )

                Button(
                    onClick = {
                        if (config.appKillSwitch) {
                            onSaveConfig(
                                config.copy(
                                    appKillSwitch = false,
                                    killSwitchMessage = killSwitchMsg.trim(),
                                )
                            )
                        } else {
                            showKillSwitchConfirm = true
                        }
                    },
                    enabled = isOwnerAdmin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (config.appKillSwitch) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.AlertCrimson,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_kill_switch_toggle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (config.appKillSwitch) "RESTORE APP ACCESS NOW" else "STOP APP GLOBALLY (KILL-SWITCH)",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }

    if (showKillSwitchConfirm) {
        AlertDialog(
            onDismissRequest = { showKillSwitchConfirm = false },
            containerColor = ManisoftBluePalette.CardNavy,
            titleContentColor = ManisoftBluePalette.TextPrimary,
            textContentColor = ManisoftBluePalette.TextSecondary,
            icon = {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = ManisoftBluePalette.AlertCrimson)
            },
            title = { Text("Activate Remote App Kill-Switch?") },
            text = {
                Text(
                    "This immediately stops Elzi from working for ALL regular users in real time and displays your deactivation screen. Your verified Mani\$oft owner account will remain unlocked so you can restore access anytime."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showKillSwitchConfirm = false
                        onSaveConfig(
                            config.copy(
                                appKillSwitch = true,
                                killSwitchMessage = killSwitchMsg.trim(),
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.AlertCrimson),
                ) {
                    Text("Stop App Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showKillSwitchConfirm = false }) {
                    Text("Cancel", color = ManisoftBluePalette.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun VersionStepperRow(
    title: String,
    subtitle: String,
    value: Long,
    enabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decTag: String,
    incTag: String,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ManisoftBluePalette.ElevatedNavy,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = ManisoftBluePalette.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = ManisoftBluePalette.TextSecondary,
                )
            }
            IconButton(
                onClick = onDecrement,
                enabled = enabled && value > 1L,
                modifier = Modifier.testTag(decTag),
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease build number", tint = ManisoftBluePalette.SkyCyan)
            }
            Text(
                text = "#$value",
                style = MaterialTheme.typography.titleMedium,
                color = ManisoftBluePalette.TextPrimary,
                fontWeight = FontWeight.ExtraBold,
            )
            IconButton(
                onClick = onIncrement,
                enabled = enabled,
                modifier = Modifier.testTag(incTag),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Increase build number", tint = ManisoftBluePalette.SkyCyan)
            }
        }
    }
}
