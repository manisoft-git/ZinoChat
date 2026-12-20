package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DirectoryProfile
import com.example.data.ElziBillSplit
import com.example.data.ElziMessageFormatter
import com.example.data.ElziTicTacToe
import com.example.ui.theme.LocalElziColors
import java.security.MessageDigest
import java.util.Locale

@Composable
fun EncryptedTicTacToeCard(
    game: ElziTicTacToe,
    reactions: Map<String, String>,
    currentUserId: String,
    isVault: Boolean,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onPlayMove: (cellIndex: Int, symbol: String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val state = remember(reactions) { ElziMessageFormatter.evaluateTicTacToe(reactions) }
    val isCreator = currentUserId == game.creatorUid
    val myTurn = !state.isDraw && state.winnerSymbol == null && (
        isVault ||
            (state.nextSymbol == "X" && isCreator) ||
            (state.nextSymbol == "O" && !isCreator)
        )

    val statusText = when {
        state.winnerSymbol != null -> "${state.winnerSymbol} wins! 🏆"
        state.isDraw -> "It's a draw! 🤝"
        isVault -> "Your turn (${state.nextSymbol})"
        myTurn -> "Your turn (${state.nextSymbol})"
        else -> "Waiting for ${state.nextSymbol}…"
    }

    Column(
        modifier = Modifier
            .width(236.dp)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = null,
                    tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Tic-Tac-Toe",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isOutgoing) Color.White.copy(alpha = 0.22f)
                else MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        // 3x3 Live Game Board
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in 0..2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (col in 0..2) {
                        val idx = row * 3 + col
                        val cellValue = state.board[idx]
                        val isWinCell = idx in state.winningCells
                        val canTap = myTurn && cellValue.isEmpty()

                        val cellBg = when {
                            isWinCell -> Color(0xFFFFD54F)
                            isOutgoing -> Color.White.copy(alpha = if (cellValue.isNotEmpty()) 0.28f else 0.16f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (cellValue.isNotEmpty()) 1f else 0.65f)
                        }
                        val symbolColor = when {
                            isWinCell -> Color(0xFF2B0E1D)
                            isOutgoing -> Color.White
                            cellValue == "X" -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.tertiary
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = canTap) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPlayMove(idx, state.nextSymbol)
                                }
                                .testTag("ttt_cell_$idx"),
                            shape = RoundedCornerShape(12.dp),
                            color = cellBg,
                            border = if (canTap) BorderStroke(
                                1.dp,
                                if (isOutgoing) Color.White.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            ) else null,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = cellValue,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = symbolColor,
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "${game.creatorName} (X) vs Friend (O)",
            style = MaterialTheme.typography.labelSmall,
            color = secondaryTextColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun EncryptedBillSplitCard(
    split: ElziBillSplit,
    reactions: Map<String, String>,
    currentUserId: String,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onTogglePaid: () -> Unit,
) {
    val paidUids = remember(reactions) { ElziMessageFormatter.extractPaidUids(reactions) }
    val iPaid = currentUserId in paidUids
    val paidCount = paidUids.size.coerceAtMost(split.splitCount)
    val progress by animateFloatAsState(
        targetValue = paidCount.toFloat() / split.splitCount.coerceAtLeast(1).toFloat(),
        label = "bill_split_progress",
    )
    val perPersonStr = "${split.currency}${String.format(Locale.US, "%.2f", split.perPerson)}"
    val totalStr = "${split.currency}${String.format(Locale.US, "%.2f", split.totalAmount)}"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Payments,
                    contentDescription = null,
                    tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Bill Split",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "$paidCount/${split.splitCount} paid",
                style = MaterialTheme.typography.labelSmall,
                color = if (paidCount >= split.splitCount) {
                    if (isOutgoing) Color(0xFFFFF59D) else MaterialTheme.colorScheme.primary
                } else secondaryTextColor,
                fontWeight = FontWeight.Bold,
            )
        }

        Text(
            text = split.title,
            style = MaterialTheme.typography.titleSmall,
            color = primaryTextColor,
            fontWeight = FontWeight.Bold,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$perPersonStr / person",
                style = MaterialTheme.typography.titleMedium,
                color = primaryTextColor,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Total $totalStr",
                style = MaterialTheme.typography.labelSmall,
                color = secondaryTextColor,
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
            trackColor = if (isOutgoing) Color.White.copy(alpha = 0.22f)
            else MaterialTheme.colorScheme.surfaceVariant,
        )

        Spacer(Modifier.height(2.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onTogglePaid)
                .testTag("bill_split_toggle_paid"),
            shape = RoundedCornerShape(12.dp),
            color = when {
                iPaid && isOutgoing -> Color.White
                iPaid -> MaterialTheme.colorScheme.primary
                isOutgoing -> Color.White.copy(alpha = 0.22f)
                else -> MaterialTheme.colorScheme.primaryContainer
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (iPaid) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = if (isOutgoing) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = if (iPaid) "Marked as Paid" else "Mark My Share Paid",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        iPaid && isOutgoing -> MaterialTheme.colorScheme.primary
                        iPaid -> Color.White
                        isOutgoing -> Color.White
                        else -> MaterialTheme.colorScheme.primary
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBillSplitSheet(
    onCreateBillSplit: (title: String, currency: String, totalAmount: Double, splitCount: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("$") }
    var splitCount by remember { mutableIntStateOf(2) }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val canSend = title.trim().isNotEmpty() && parsedAmount > 0.0
    val perPerson = if (parsedAmount > 0.0) parsedAmount / splitCount else 0.0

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Split a Bill",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Calculate everyone's share instantly and track who has paid right in the chat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("What's the bill for?") },
                placeholder = { Text("e.g. Friday Pizza Night") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bill_split_title_input"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("$", "₦", "€", "£").forEach { cur ->
                    FilterChip(
                        selected = currency == cur,
                        onClick = { currency = cur },
                        label = { Text(cur, fontWeight = FontWeight.Bold) },
                        shape = RoundedCornerShape(20.dp),
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { next ->
                    if (next.length <= 12 && next.all { it.isDigit() || it == '.' }) {
                        amountText = next
                    }
                },
                label = { Text("Total amount ($currency)") },
                placeholder = { Text("0.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bill_split_amount_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Split between",
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (splitCount > 2) splitCount-- },
                        enabled = splitCount > 2,
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease people")
                    }
                    Text(
                        text = "$splitCount people",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    IconButton(
                        onClick = { if (splitCount < 12) splitCount++ },
                        enabled = splitCount < 12,
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase people")
                    }
                }
            }

            if (parsedAmount > 0.0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Each person pays $currency${String.format(Locale.US, "%.2f", perPerson)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
            }

            Button(
                onClick = {
                    onCreateBillSplit(title.trim(), currency, parsedAmount, splitCount)
                    onDismiss()
                },
                enabled = canSend,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_bill_split_button"),
            ) {
                Text("Send Bill Split")
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun ElziContactCardDialog(
    profile: DirectoryProfile?,
    onShareInvite: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val elziColors = LocalElziColors.current
    val name = profile?.displayName?.ifBlank { "Elzi User" } ?: "Elzi User"
    val handle = profile?.handle?.ifBlank { "elzi_user" } ?: "elzi_user"
    val bio = profile?.statusBio?.ifBlank { "Hey there! I am using Elzi." } ?: "Hey there! I am using Elzi."
    val seed = "${profile?.userId.orEmpty()}|$handle"

    val matrix = remember(seed) {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        val size = 11
        Array(size) { r ->
            BooleanArray(size) { c ->
                val isTopLeft = r < 3 && c < 3
                val isTopRight = r < 3 && c >= size - 3
                val isBottomLeft = r >= size - 3 && c < 3
                if (isTopLeft || isTopRight || isBottomLeft) {
                    true
                } else {
                    val symCol = minOf(c, size - 1 - c)
                    val bitIdx = (r * 6 + symCol) % (digest.size * 8)
                    val byteVal = digest[bitIdx / 8].toInt()
                    ((byteVal ushr (bitIdx % 8)) and 1) == 1
                }
            }
        }
    }

    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = null,
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(elziColors.pinkGradientStart, elziColors.pinkGradientEnd)
                            )
                        )
                        .padding(vertical = 18.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MonogramAvatar(
                            name = name,
                            colorIndex = profile?.avatarColor?.toInt() ?: 0,
                            size = 64.dp,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "@$handle",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.9f),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(14.dp))

                        // Deterministic Elzi Identity Matrix Badge
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            modifier = Modifier.size(144.dp),
                        ) {
                            val primaryColor = MaterialTheme.colorScheme.primary
                            Canvas(
                                modifier = Modifier
                                    .size(144.dp)
                                    .padding(14.dp),
                            ) {
                                val count = matrix.size
                                val cellSize = size.width / count
                                val gap = cellSize * 0.16f
                                for (r in 0 until count) {
                                    for (c in 0 until count) {
                                        if (matrix[r][c]) {
                                            drawRoundRect(
                                                color = primaryColor,
                                                topLeft = Offset(c * cellSize + gap / 2f, r * cellSize + gap / 2f),
                                                size = Size(cellSize - gap, cellSize - gap),
                                                cornerRadius = CornerRadius(cellSize * 0.25f, cellSize * 0.25f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Elzi Handle", "@$handle"))
                            copied = true
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_elzi_handle_button"),
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (copied) "Copied!" else "Copy @")
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onShareInvite()
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_elzi_card_button"),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}
