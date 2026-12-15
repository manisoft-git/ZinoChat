package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DirectoryProfile
import com.example.data.RawCipherRecord
import com.example.data.UserAccount
import com.example.data.VaultStats
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalElzinoColors

@Composable
fun SecretPinGateDialog(
    expectedPin: String,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit,
) {
    val elzinoColors = LocalElzinoColors.current
    var enteredPin by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.AdminPanelSettings,
                contentDescription = null,
                tint = elzinoColors.goldBadge,
                modifier = Modifier.size(28.dp),
            )
        },
        title = { Text("Mani\$oft Secret Panel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your Secret Vault PIN to open the hidden Mani\$oft control console.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = enteredPin,
                    onValueChange = { next ->
                        val digits = next.filter { it.isDigit() }
                        if (digits.length <= 6) {
                            enteredPin = digits
                            wrongPin = false
                        }
                    },
                    label = { Text("Secret PIN") },
                    isError = wrongPin,
                    supportingText = {
                        if (wrongPin) Text("Incorrect PIN. Try again.", color = ErrorRed)
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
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
                modifier = Modifier.testTag("secret_pin_unlock_button"),
            ) {
                Text("Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun ManisoftSecretPanelDialog(
    userAccount: UserAccount?,
    keyFingerprint: String,
    vaultStats: VaultStats,
    contacts: List<DirectoryProfile>,
    rawCipherRecords: List<RawCipherRecord>,
    onAddContact: (name: String, handle: String, bio: String, color: Int) -> Unit,
    onToggleContactOnline: (peerUid: String) -> Unit,
    onSendTestMessageFromPeer: (DirectoryProfile, String) -> Unit,
    onTriggerIncomingCall: (DirectoryProfile, String) -> Unit,
    onSaveSecretSettings: (newPin: String, stealthMode: Boolean) -> Unit,
    onPurgeVault: () -> Unit,
    onDismiss: () -> Unit,
) {
    val elzinoColors = LocalElzinoColors.current
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Console, 1 = Ciphertext, 2 = Security
    var newContactName by remember { mutableStateOf("") }
    var newContactHandle by remember { mutableStateOf("") }
    var testMsgTarget by remember { mutableStateOf<DirectoryProfile?>(null) }
    var testMsgDraft by remember { mutableStateOf("Hey Elo Zino! Encrypted from Mani\$oft Vault.") }
    var newPin by remember(userAccount?.secretPin) { mutableStateOf(userAccount?.secretPin ?: "2025") }
    var stealthMode by remember(userAccount?.stealthMode) { mutableStateOf(userAccount?.stealthMode ?: false) }
    var confirmPurge by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, elzinoColors.goldBadge.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = elzinoColors.goldBadge,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mani\$oft Secret Panel",
                            style = MaterialTheme.typography.titleLarge,
                            color = elzinoColors.goldBadge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Local E2EE Vault Console • Zero Cloud",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Secret Panel")
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                listOf("Console", "Ciphertext", "Security").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedSection == idx,
                        onClick = { selectedSection = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedSection) {
                    0 -> {
                        // Vault Telemetry Grid
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text("Local SQLite Vault Telemetry", style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        StatPill("Chats", vaultStats.totalChats.toString())
                                        StatPill("Messages", vaultStats.totalMessages.toString())
                                        StatPill("Contacts", vaultStats.totalContacts.toString())
                                        StatPill("Calls", vaultStats.totalCalls.toString())
                                    }
                                    Text(
                                        text = "Key Fingerprint: $keyFingerprint",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }

                        // Quick Provision Local E2EE Contact
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Provision E2EE Contact", style = MaterialTheme.typography.titleMedium)
                                    }
                                    OutlinedTextField(
                                        value = newContactName,
                                        onValueChange = { if (it.length <= 60) newContactName = it },
                                        label = { Text("Contact Name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    OutlinedTextField(
                                        value = newContactHandle,
                                        onValueChange = { if (it.length <= 32) newContactHandle = it },
                                        label = { Text("Handle (optional)") },
                                        prefix = { Text("@") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    Button(
                                        onClick = {
                                            val colorIdx = (contacts.size + 1) % 8
                                            onAddContact(newContactName, newContactHandle, "Verified Mani\$oft Contact", colorIdx)
                                            newContactName = ""
                                            newContactHandle = ""
                                        },
                                        enabled = newContactName.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text("Generate ECDH Keys & Add Contact")
                                    }
                                }
                            }
                        }

                        // Active Contacts Interactive Controls
                        if (contacts.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Contact Controls (Test Incoming E2EE & Calls)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            items(contacts, key = { it.userId }) { peer ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MonogramAvatar(
                                            name = peer.displayName,
                                            colorIndex = peer.avatarColor.toInt(),
                                            size = 40.dp,
                                            showOnlineDot = peer.online,
                                            modifier = Modifier.clickable { onToggleContactOnline(peer.userId) },
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(peer.displayName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "@${peer.handle} • ${if (peer.online) "Online" else "Offline"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { testMsgTarget = peer }) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Receive test encrypted message",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        IconButton(onClick = {
                                            onTriggerIncomingCall(peer, "voice")
                                            onDismiss()
                                        }) {
                                            Icon(
                                                Icons.Filled.Call,
                                                contentDescription = "Trigger incoming call",
                                                tint = elzinoColors.goldBadge,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Live AES-256-GCM Ciphertext Inspector
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = elzinoColors.goldContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = elzinoColors.goldBadge)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Live view of raw AES-256-GCM ciphertexts stored inside Room SQLite. No plaintext is written to disk.",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        if (rawCipherRecords.isEmpty()) {
                            item {
                                Text(
                                    text = "No encrypted records yet. Send a message in any chat to inspect its live AES-256-GCM ciphertext here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        } else {
                            items(rawCipherRecords, key = { it.messageId }) { rec ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text = formatMessageTime(rec.createdAtMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "CT: ${rec.ciphertextPreview}",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "IV: ${rec.ivPreview}" + if (rec.hasEncryptedMedia) "  •  [+AES MEDIA]" else "",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = elzinoColors.goldBadge,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Vault Security & Stealth Controls
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Security, contentDescription = null, tint = elzinoColors.goldBadge)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Secret Panel PIN & Stealth Mode", style = MaterialTheme.typography.titleMedium)
                                    }

                                    OutlinedTextField(
                                        value = newPin,
                                        onValueChange = { next ->
                                            val digits = next.filter { it.isDigit() }
                                            if (digits.length <= 6) newPin = digits
                                        },
                                        label = { Text("Secret Panel PIN (4–6 digits)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Stealth Preview Mode", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "Mask message previews on the Chats list screen for shoulder-surfing privacy",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(checked = stealthMode, onCheckedChange = { stealthMode = it })
                                    }

                                    Button(
                                        onClick = { onSaveSecretSettings(newPin, stealthMode) },
                                        enabled = newPin.length >= 4,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Save Security Settings")
                                    }
                                }
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = { confirmPurge = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                            ) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Emergency Purge Local Vault")
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    val peerForMsg = testMsgTarget
    if (peerForMsg != null) {
        AlertDialog(
            onDismissRequest = { testMsgTarget = null },
            title = { Text("Receive E2EE Message from ${peerForMsg.displayName}") },
            text = {
                OutlinedTextField(
                    value = testMsgDraft,
                    onValueChange = { testMsgDraft = it },
                    label = { Text("Message encrypted with peer's ECDH key") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendTestMessageFromPeer(peerForMsg, testMsgDraft)
                        testMsgTarget = null
                    },
                    enabled = testMsgDraft.isNotBlank(),
                ) {
                    Text("Deliver Encrypted")
                }
            },
            dismissButton = {
                TextButton(onClick = { testMsgTarget = null }) { Text("Cancel") }
            },
        )
    }

    if (confirmPurge) {
        AlertDialog(
            onDismissRequest = { confirmPurge = false },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = ErrorRed) },
            title = { Text("Purge all local Elzino data?") },
            text = { Text("This permanently deletes all local chats, encrypted messages, voice notes, statuses, and calls on this device.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmPurge = false
                    onPurgeVault()
                    onDismiss()
                }) {
                    Text("Purge Now", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmPurge = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
