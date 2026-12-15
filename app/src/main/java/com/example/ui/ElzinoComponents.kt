package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SignalCellularOff
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalElzinoColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Secret trigger invoked when the user taps the gold Mani$oft badge 5 times rapidly.
 */
val LocalSecretPanelTrigger = compositionLocalOf<() -> Unit> { {} }

@Composable
fun MonogramAvatar(
    name: String,
    colorIndex: Int,
    size: Dp = 48.dp,
    isVault: Boolean = false,
    isGroup: Boolean = false,
    showOnlineDot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val elzinoColors = LocalElzinoColors.current
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "EZ" }
    }
    val bgColor = if (isVault) {
        elzinoColors.goldContainer
    } else {
        AvatarPalette[colorIndex.coerceIn(0, AvatarPalette.lastIndex)]
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(bgColor)
                .then(
                    if (isVault) Modifier.border(1.5.dp, elzinoColors.goldBadge, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isVault -> {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Encrypted Vault",
                        tint = elzinoColors.goldBadge,
                        modifier = Modifier.size(size * 0.46f),
                    )
                }
                isGroup -> {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = "Encrypted Group",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.48f),
                    )
                }
                else -> {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (size.value * 0.36f).sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                    )
                }
            }
        }
        if (showOnlineDot && !isVault && !isGroup) {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
fun ManisoftBadge(modifier: Modifier = Modifier) {
    val elzinoColors = LocalElzinoColors.current
    val openSecretPanel = LocalSecretPanelTrigger.current
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable {
                val now = System.currentTimeMillis()
                tapCount = if (now - lastTapMs <= 1600L) tapCount + 1 else 1
                lastTapMs = now
                if (tapCount >= 5) {
                    tapCount = 0
                    openSecretPanel()
                }
            },
        shape = RoundedCornerShape(50),
        color = elzinoColors.goldContainer,
        border = BorderStroke(1.dp, elzinoColors.goldBadge.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = elzinoColors.goldBadge,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "Mani\$oft",
                style = MaterialTheme.typography.labelSmall,
                color = elzinoColors.goldBadge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun OfflineStatusBanner(modifier: Modifier = Modifier) {
    val elzinoColors = LocalElzinoColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = elzinoColors.offlineAmber.copy(alpha = 0.16f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.CloudOff,
                contentDescription = null,
                tint = elzinoColors.offlineAmber,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.offline_banner_text),
                style = MaterialTheme.typography.labelSmall,
                color = elzinoColors.offlineAmber,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SafetyNumberSheet(
    chatTitle: String,
    safetyNumberGroups: List<String>,
    onDismiss: () -> Unit,
) {
    val elzinoColors = LocalElzinoColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Verify Security Number",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "End-to-end encryption with $chatTitle",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    maxItemsInEachRow = 3,
                ) {
                    safetyNumberGroups.forEach { group ->
                        Text(
                            text = group,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = elzinoColors.goldContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Protocol: ECDH P-256 + SHA-256 KDF + AES-256-GCM",
                        style = MaterialTheme.typography.labelMedium,
                        color = elzinoColors.goldBadge,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Every message, voice note, photo, and file is encrypted locally on your device using hardware-backed Android Keystore keys.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun FullScreenMediaDialog(
    imageBytes: ByteArray,
    caption: String,
    senderName: String,
    onDismiss: () -> Unit,
) {
    val bitmap = remember(imageBytes) {
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = caption.ifBlank { "Decrypted photo" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(12.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "$senderName • Decrypted locally",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_viewer),
                        tint = Color.White,
                    )
                }
            }
            if (caption.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                ) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun OfflineRangeInfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.SignalCellularOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Local Vault & Long-Range Limits",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "How Elzino runs right now (Zero-Firebase Mode):",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "• 100% standalone on-device SQLite vault encrypted with ECDH P-256 + AES-256-GCM.\n• Works completely offline with zero third-party cloud keys. Tap the gold Mani\$oft badge 5 times to open your hidden Secret Panel.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "Why zero-data miles-apart messaging isn't possible on standard phones:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "Bluetooth and Wi-Fi Direct only reach 10–100 meters. Delivering messages across cities or countries without cellular data or Wi-Fi physically requires carrier SMS, satellite messaging hardware, or external LoRa radios.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it")
            }
        }
    )
}

fun formatMessageTime(epochMs: Long): String {
    val date = Date(if (epochMs > 0L) epochMs else System.currentTimeMillis())
    val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    return fmt.format(date)
}

fun formatChatListTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val date = Date(epochMs)
    val diffMs = System.currentTimeMillis() - epochMs
    val pattern = if (diffMs < 86_400_000L) "h:mm a" else "MMM d"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(date)
}
