package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LooksOne
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChatListItem
import com.example.data.ChatNicknameNote
import com.example.data.ChatThreadInsights
import com.example.data.ElziBurnMessage
import com.example.data.ElziCountdown
import com.example.data.ElziMessageFormatter
import com.example.data.ElziQuiz
import com.example.data.MessageReminder
import com.example.data.OFFICIAL_ADMIN_SENDER
import com.example.data.PlatformConfig
import com.example.data.QuickReplySnippet
import com.example.ui.theme.LocalElziColors
import kotlinx.coroutines.delay

@Composable
fun EncryptedCountdownCard(
    countdown: ElziCountdown,
    reactions: Map<String, String>,
    currentUserId: String,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onToggleHype: () -> Unit,
) {
    var nowMs by remember(countdown.targetEpochMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(countdown.targetEpochMs) {
        while (nowMs < countdown.targetEpochMs) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val isDone = nowMs >= countdown.targetEpochMs
    val parts = ElziMessageFormatter.formatCountdownParts(countdown.targetEpochMs, nowMs)
    val hypeUids = remember(reactions) { ElziMessageFormatter.extractHypeUids(reactions) }
    val iHyped = currentUserId in hypeUids

    Column(
        modifier = Modifier
            .fillMaxWidth()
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
                    imageVector = Icons.Filled.HourglassTop,
                    contentDescription = null,
                    tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isDone) "Countdown Complete!" else "Live Countdown",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (hypeUids.isNotEmpty()) {
                Text(
                    text = "🔥 ${hypeUids.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            text = countdown.title,
            style = MaterialTheme.typography.titleSmall,
            color = primaryTextColor,
            fontWeight = FontWeight.Bold,
        )

        if (isDone) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isOutgoing) Color.White.copy(alpha = 0.22f)
                else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "🎉 It's time! 🎉",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                parts.forEach { (value, unit) ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isOutgoing) Color.White.copy(alpha = 0.20f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleMedium,
                                color = primaryTextColor,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = unit,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = secondaryTextColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleHype)
                .testTag("countdown_hype_button"),
            shape = RoundedCornerShape(12.dp),
            color = when {
                iHyped && isOutgoing -> Color.White
                iHyped -> MaterialTheme.colorScheme.primary
                isOutgoing -> Color.White.copy(alpha = 0.22f)
                else -> MaterialTheme.colorScheme.primaryContainer
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    tint = when {
                        iHyped && isOutgoing -> MaterialTheme.colorScheme.primary
                        iHyped -> Color.White
                        isOutgoing -> Color.White
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (iHyped) "Hyped! (${hypeUids.size})" else "Hype It Up!",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        iHyped && isOutgoing -> MaterialTheme.colorScheme.primary
                        iHyped -> Color.White
                        isOutgoing -> Color.White
                        else -> MaterialTheme.colorScheme.primary
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateCountdownSheet(
    onCreateCountdown: (title: String, targetEpochMs: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var selectedPresetIdx by remember { mutableIntStateOf(1) }
    val presets = remember {
        listOf(
            "10 mins" to 10L * 60_000L,
            "1 hour" to 60L * 60_000L,
            "6 hours" to 6L * 3_600_000L,
            "24 hours" to 24L * 3_600_000L,
            "3 days" to 3L * 86_400_000L,
            "7 days" to 7L * 86_400_000L,
            "30 days" to 30L * 86_400_000L,
        )
    }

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
                Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Live Countdown",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Start a live ticking countdown right inside the chat for trips, hangouts, or launches.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("What are you counting down to?") },
                placeholder = { Text("e.g. Weekend Road Trip 🚗") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("countdown_title_input"),
            )

            Text(
                text = "Duration from now",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEachIndexed { idx, (label, _) ->
                    FilterChip(
                        selected = selectedPresetIdx == idx,
                        onClick = { selectedPresetIdx = idx },
                        label = { Text(label) },
                        shape = RoundedCornerShape(20.dp),
                    )
                }
            }

            Button(
                onClick = {
                    val targetMs = System.currentTimeMillis() + presets[selectedPresetIdx].second
                    onCreateCountdown(title.trim(), targetMs)
                    onDismiss()
                },
                enabled = title.trim().isNotEmpty(),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_countdown_button"),
            ) {
                Text("Start Live Countdown")
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun EncryptedQuizCard(
    quiz: ElziQuiz,
    reactions: Map<String, String>,
    currentUserId: String,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onSelectAnswer: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val answers = remember(reactions, quiz.options.size) {
        ElziMessageFormatter.extractQuizAnswers(reactions, quiz.options.size)
    }
    val myChoice = answers[currentUserId]
    val revealed = myChoice != null || isOutgoing
    val correctCount = answers.values.count { it == quiz.correctIndex }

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
                    imageVector = Icons.Filled.Quiz,
                    contentDescription = null,
                    tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Trivia Quiz",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (answers.isNotEmpty()) {
                Text(
                    text = "$correctCount/${answers.size} right",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            text = quiz.question,
            style = MaterialTheme.typography.titleSmall,
            color = primaryTextColor,
            fontWeight = FontWeight.Bold,
        )

        quiz.options.forEachIndexed { idx, opt ->
            val isCorrectOpt = idx == quiz.correctIndex
            val isMyOpt = myChoice == idx
            val votesForOpt = answers.values.count { it == idx }

            val bg = when {
                revealed && isCorrectOpt -> Color(0xFF2E7D32)
                revealed && isMyOpt && !isCorrectOpt -> Color(0xFFC62828)
                isOutgoing -> Color.White.copy(alpha = 0.18f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
            }
            val textCol = when {
                revealed && (isCorrectOpt || isMyOpt) -> Color.White
                else -> primaryTextColor
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = myChoice == null && !isOutgoing) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelectAnswer(idx)
                    }
                    .testTag("quiz_option_$idx"),
                shape = RoundedCornerShape(12.dp),
                color = bg,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = when {
                        revealed && isCorrectOpt -> Icons.Filled.CheckCircle
                        revealed && isMyOpt && !isCorrectOpt -> Icons.Filled.Close
                        else -> Icons.Filled.RadioButtonUnchecked
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = textCol,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textCol,
                        fontWeight = if (revealed && isCorrectOpt) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    if (revealed && votesForOpt > 0) {
                        Text(
                            text = "$votesForOpt",
                            style = MaterialTheme.typography.labelSmall,
                            color = textCol.copy(alpha = 0.9f),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        val footerText = when {
            isOutgoing -> "You created this quiz • Tap options visible to friends"
            myChoice == null -> "Tap an option to lock in your answer"
            myChoice == quiz.correctIndex -> "Nice! You nailed it 🎉"
            else -> "Good try! Correct answer highlighted in green"
        }
        Text(
            text = footerText,
            style = MaterialTheme.typography.labelSmall,
            color = secondaryTextColor,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateQuizSheet(
    onCreateQuiz: (question: String, options: List<String>, correctIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "", "") }
    var correctIndex by remember { mutableIntStateOf(0) }

    val cleanOpts = options.map { it.trim() }.filter { it.isNotEmpty() }
    val canSend = question.trim().isNotEmpty() &&
        cleanOpts.size >= 2 &&
        options.getOrNull(correctIndex)?.trim()?.isNotEmpty() == true

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Create Trivia Quiz",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Tap the check icon next to the correct answer. Friends won't see it until they guess!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = question,
                onValueChange = { if (it.length <= 200) question = it },
                label = { Text("Quiz question") },
                placeholder = { Text("e.g. Where did we first meet?") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quiz_question_input"),
            )

            options.forEachIndexed { idx, value ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { correctIndex = idx },
                        modifier = Modifier.testTag("quiz_correct_$idx"),
                    ) {
                        Icon(
                            imageVector = if (correctIndex == idx) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = "Mark option ${idx + 1} as correct",
                            tint = if (correctIndex == idx) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedTextField(
                        value = value,
                        onValueChange = { if (it.length <= 100) options[idx] = it },
                        label = { Text("Option ${idx + 1}" + if (correctIndex == idx) " (Correct)" else "") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (options.size < 4) {
                TextButton(onClick = { options.add("") }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add 4th option")
                }
            }

            Button(
                onClick = {
                    val mapped = options.mapIndexedNotNull { i, s ->
                        val t = s.trim()
                        if (t.isNotEmpty()) i to t else null
                    }
                    val mappedCorrect = mapped.indexOfFirst { it.first == correctIndex }.coerceAtLeast(0)
                    onCreateQuiz(question.trim(), mapped.map { it.second }, mappedCorrect)
                    onDismiss()
                },
                enabled = canSend,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_quiz_button"),
            ) {
                Text("Send Encrypted Quiz")
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun ViewOncePhotoCard(
    caption: String,
    alreadyOpened: Boolean,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onOpenOnce: () -> Unit,
) {
    val elziColors = LocalElziColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !alreadyOpened, onClick = onOpenOnce)
            .testTag("view_once_photo_card"),
        shape = RoundedCornerShape(14.dp),
        color = when {
            alreadyOpened && isOutgoing -> Color.White.copy(alpha = 0.14f)
            alreadyOpened -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            isOutgoing -> Color.White.copy(alpha = 0.24f)
            else -> elziColors.goldContainer
        },
        border = if (!alreadyOpened) BorderStroke(
            1.dp,
            if (isOutgoing) Color.White.copy(alpha = 0.55f) else elziColors.goldBadge,
        ) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = when {
                    alreadyOpened -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    isOutgoing -> Color.White
                    else -> elziColors.goldBadge
                },
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (alreadyOpened) Icons.Filled.VisibilityOff else Icons.Filled.LooksOne,
                        contentDescription = null,
                        tint = when {
                            alreadyOpened -> secondaryTextColor
                            isOutgoing -> MaterialTheme.colorScheme.primary
                            else -> Color.White
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (alreadyOpened) "Opened • Photo expired" else "View-Once Photo",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (alreadyOpened) secondaryTextColor else primaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = when {
                        alreadyOpened -> "Self-destructed after viewing"
                        caption.isNotBlank() -> "Tap to view once • $caption"
                        else -> "Tap to open once — vanishes after closing"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ChatNicknameNoteDialog(
    originalTitle: String,
    existing: ChatNicknameNote?,
    onSave: (nickname: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var nickname by remember(existing) { mutableStateOf(existing?.nickname.orEmpty()) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Nickname & Private Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Only visible on your device. Customize how $originalTitle appears and keep private reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { if (it.length <= 48) nickname = it },
                    label = { Text("Custom Nickname") },
                    placeholder = { Text(originalTitle) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_nickname_input"),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 240) note = it },
                    label = { Text("Private Note / Memo") },
                    placeholder = { Text("e.g. Birthday Oct 14, loves iced oat latte") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_note_input"),
                )
            }
        },
        dismissButton = {
            if (!existing?.nickname.isNullOrBlank() || !existing?.note.isNullOrBlank()) {
                TextButton(
                    onClick = {
                        onSave("", "")
                        onDismiss()
                    },
                ) {
                    Text("Clear")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(nickname, note)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_nickname_note_button"),
            ) {
                Text("Save")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroadcastMessageSheet(
    chats: List<ChatListItem>,
    nicknames: Map<String, ChatNicknameNote>,
    onSendBroadcast: (targets: List<ChatListItem>, message: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val eligibleChats = remember(chats) { chats.filter { !it.isVault } }
    val selectedIds = remember { mutableStateListOf<String>() }
    var messageText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Encrypted Broadcast",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Send one message privately to multiple chats at once — each person gets an individual end-to-end encrypted message.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = messageText,
                onValueChange = { if (it.length <= 1500) messageText = it },
                label = { Text("Broadcast message") },
                placeholder = { Text("Type your announcement…") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("broadcast_message_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recipients (${selectedIds.size}/${eligibleChats.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (eligibleChats.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            if (selectedIds.size == eligibleChats.size) {
                                selectedIds.clear()
                            } else {
                                selectedIds.clear()
                                selectedIds.addAll(eligibleChats.map { it.thread.id })
                            }
                        },
                    ) {
                        Text(if (selectedIds.size == eligibleChats.size) "Clear all" else "Select all")
                    }
                }
            }

            if (eligibleChats.isEmpty()) {
                Text(
                    text = "Start a chat with a friend first to send a broadcast.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(eligibleChats, key = { it.thread.id }) { chat ->
                        val isChecked = chat.thread.id in selectedIds
                        val displayName = nicknames[chat.thread.id]?.nickname?.takeIf { it.isNotBlank() } ?: chat.title
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (isChecked) selectedIds.remove(chat.thread.id) else selectedIds.add(chat.thread.id)
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (chat.thread.id !in selectedIds) selectedIds.add(chat.thread.id)
                                        } else {
                                            selectedIds.remove(chat.thread.id)
                                        }
                                    },
                                )
                                MonogramAvatar(
                                    name = displayName,
                                    colorIndex = chat.avatarColorIndex,
                                    size = 34.dp,
                                    isVault = chat.isVault,
                                    isGroup = chat.isGroup,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val targets = eligibleChats.filter { it.thread.id in selectedIds }
                        onSendBroadcast(targets, messageText.trim())
                        onDismiss()
                    },
                    enabled = messageText.trim().isNotEmpty() && selectedIds.isNotEmpty(),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("send_broadcast_button"),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send (${selectedIds.size})")
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun BurnAfterReadingCard(
    messageId: String,
    burn: ElziBurnMessage,
    isOutgoing: Boolean,
    expireAtMs: Long?,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onReveal: () -> Unit,
    onBurnNow: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var nowMs by remember(messageId, expireAtMs) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(messageId, expireAtMs) {
        if (expireAtMs != null && expireAtMs > 0L) {
            while (nowMs < expireAtMs) {
                delay(250L)
                nowMs = System.currentTimeMillis()
            }
        }
    }

    val isBurned = expireAtMs != null && (expireAtMs <= 0L || nowMs >= expireAtMs)
    val isRevealedAndLive = expireAtMs != null && expireAtMs > 0L && nowMs < expireAtMs
    val emberAccent = Color(0xFFFF6D00)
    val emberDark = Color(0xFFD84315)

    when {
        isBurned -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isOutgoing) Color.White.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("burn_incinerated_$messageId"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = secondaryTextColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Message burned",
                            style = MaterialTheme.typography.titleSmall,
                            color = secondaryTextColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Self-destructed permanently on this device",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryTextColor.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }

        isRevealedAndLive -> {
            val totalMs = (burn.durationSec.coerceAtLeast(1) * 1000L).toFloat()
            val remainingMs = (expireAtMs!! - nowMs).coerceAtLeast(0L)
            val remainingSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            val progress = (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isOutgoing) Color.White.copy(alpha = 0.22f)
                else emberAccent.copy(alpha = 0.10f),
                border = BorderStroke(
                    1.2.dp,
                    if (isOutgoing) Color.White.copy(alpha = 0.75f) else emberAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("burn_revealed_$messageId"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (isOutgoing) Color(0xFFFFE082) else emberDark,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Burning in ${remainingSec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isOutgoing) Color(0xFFFFE082) else emberDark,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isOutgoing) Color.White.copy(alpha = 0.24f) else emberDark,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onBurnNow()
                                }
                                .testTag("burn_now_$messageId"),
                        ) {
                            Text(
                                text = "Burn Now",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (isOutgoing) Color(0xFFFFE082) else emberAccent,
                        trackColor = if (isOutgoing) Color.White.copy(alpha = 0.22f)
                        else emberAccent.copy(alpha = 0.22f),
                    )

                    Text(
                        text = burn.secretText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = primaryTextColor,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        else -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onReveal()
                    }
                    .testTag("burn_reveal_$messageId"),
                shape = RoundedCornerShape(14.dp),
                color = if (isOutgoing) Color.White.copy(alpha = 0.20f)
                else emberAccent.copy(alpha = 0.12f),
                border = BorderStroke(
                    1.2.dp,
                    if (isOutgoing) Color.White.copy(alpha = 0.65f) else emberAccent.copy(alpha = 0.8f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isOutgoing) Color.White else emberDark,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (isOutgoing) emberDark else Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Burn After Reading • ${burn.durationSec}s",
                            style = MaterialTheme.typography.titleSmall,
                            color = primaryTextColor,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Tap to reveal & start ${burn.durationSec}s self-destruct timer",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryTextColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalPlatformBanner(
    platformConfig: PlatformConfig,
    isUserSuspended: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isAlert = isUserSuspended || platformConfig.maintenanceMode || platformConfig.bannerSeverity.equals("alert", ignoreCase = true)
    val bgColor = if (isAlert) Color(0xFFB71C1C) else Color(0xFF0D47A1)
    val displayText = when {
        isUserSuspended ->
            "Your account is suspended by $OFFICIAL_ADMIN_SENDER — sending messages, stories, and calls is paused"
        platformConfig.maintenanceMode && platformConfig.bannerText.isNotBlank() ->
            "Maintenance Mode • ${platformConfig.bannerText}"
        platformConfig.maintenanceMode ->
            "Elzi is in Maintenance Mode — sending is temporarily paused"
        else -> platformConfig.bannerText
    }
    if (displayText.isBlank()) return

    Surface(
        color = bgColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("global_platform_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = Color(0xFF90CAF9),
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = OFFICIAL_ADMIN_SENDER,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFBBDEFB),
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleReminderSheet(
    senderName: String,
    previewSnippet: String,
    onSchedule: (note: String, triggerAtMs: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedPresetIdx by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    val presets = remember {
        listOf(
            "In 15 mins" to 15L * 60_000L,
            "In 1 hour" to 60L * 60_000L,
            "In 3 hours" to 3L * 3_600_000L,
            "Tomorrow" to 24L * 3_600_000L,
        )
    }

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
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Remind Me About Message",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = previewSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEachIndexed { idx, (label, _) ->
                    FilterChip(
                        selected = selectedPresetIdx == idx,
                        onClick = { selectedPresetIdx = idx },
                        label = { Text(label) },
                        shape = RoundedCornerShape(20.dp),
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 120) note = it },
                label = { Text("Optional reminder note") },
                placeholder = { Text("e.g. Reply with flight confirmation") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reminder_note_input"),
            )

            Button(
                onClick = {
                    val triggerAt = System.currentTimeMillis() + presets[selectedPresetIdx].second
                    onSchedule(note.trim(), triggerAt)
                    onDismiss()
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_reminder_button"),
            ) {
                Text("Set Reminder (${presets[selectedPresetIdx].first})")
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun RemindersInboxStrip(
    reminders: List<MessageReminder>,
    onJumpToReminder: (MessageReminder) -> Unit,
    onCompleteReminder: (String) -> Unit,
    onSnoozeReminder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (reminders.isEmpty()) return
    var expanded by remember { mutableStateOf(true) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(reminders.size) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val dueCount = reminders.count { it.triggerAtMs <= nowMs }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (dueCount > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (dueCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("reminders_inbox_strip"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (dueCount > 0) {
                        "$dueCount Reminder${if (dueCount == 1) "" else "s"} Due (${reminders.size} total)"
                    } else {
                        "Message Reminders (${reminders.size})"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse reminders" else "Expand reminders",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expanded) {
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reminders.take(4).forEach { rem ->
                        val isDue = rem.triggerAtMs <= nowMs
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onJumpToReminder(rem) }
                                .testTag("reminder_card_${rem.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = rem.chatTitle.ifBlank { rem.senderName },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (isDue) "• DUE NOW" else "• ${ElziMessageFormatter.formatMessageTime(rem.triggerAtMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDue) Color(0xFFD84315) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (isDue) FontWeight.ExtraBold else FontWeight.Medium,
                                        )
                                    }
                                    Text(
                                        text = if (rem.note.isNotBlank()) "${rem.note} — \"${rem.snippet}\"" else rem.snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onSnoozeReminder(rem.id) },
                                    modifier = Modifier.testTag("snooze_reminder_${rem.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Snooze,
                                        contentDescription = "Snooze 30 minutes",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onCompleteReminder(rem.id) },
                                    modifier = Modifier.testTag("complete_reminder_${rem.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Mark reminder done",
                                        tint = Color(0xFF2E7D32),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SlashSnippetsPopupBar(
    matches: List<QuickReplySnippet>,
    onSelect: (QuickReplySnippet) -> Unit,
    onManageClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("slash_snippets_popup"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Quick Snippets",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                TextButton(
                    onClick = onManageClick,
                    modifier = Modifier.testTag("manage_snippets_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Manage")
                }
            }

            if (matches.isEmpty()) {
                Text(
                    text = "No matching shortcut. Tap Manage to create one.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    matches.forEach { snippet ->
                        Surface(
                            onClick = { onSelect(snippet) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("slash_snippet_${snippet.trigger.removePrefix("/")}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "/${snippet.trigger}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = snippet.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(150.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageQuickSnippetsSheet(
    snippets: List<QuickReplySnippet>,
    onUpsert: (trigger: String, text: String) -> Unit,
    onDelete: (trigger: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var triggerInput by remember { mutableStateOf("") }
    var textInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Quick-Reply /Slash Snippets",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Type a /shortcut in any chat composer to expand frequent replies in one tap.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                OutlinedTextField(
                    value = triggerInput,
                    onValueChange = { if (it.length <= 24) triggerInput = it },
                    label = { Text("/trigger") },
                    placeholder = { Text("/addr") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("snippet_trigger_input"),
                )
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { if (it.length <= 600) textInput = it },
                    label = { Text("Expanded message") },
                    placeholder = { Text("My office address is…") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.6f)
                        .testTag("snippet_text_input"),
                )
            }

            Button(
                onClick = {
                    if (triggerInput.isNotBlank() && textInput.isNotBlank()) {
                        onUpsert(triggerInput, textInput)
                        triggerInput = ""
                        textInput = ""
                    }
                },
                enabled = triggerInput.isNotBlank() && textInput.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_snippet_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Quick Snippet")
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(snippets, key = { it.trigger }) { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "/${item.trigger}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onDelete(item.trigger) },
                                modifier = Modifier.testTag("delete_snippet_${item.trigger}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete snippet /${item.trigger}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatInsightsSheet(
    chatTitle: String,
    insights: ChatThreadInsights,
    onDismiss: () -> Unit,
) {
    val myShare = if (insights.totalMessages > 0) {
        (insights.sentByMe.toFloat() / insights.totalMessages.toFloat()).coerceIn(0f, 1f)
    } else 0.5f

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
                .testTag("chat_insights_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Chat Insights • $chatTitle",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "100% on-device zero-knowledge analytics — nothing sent to servers",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (insights.totalMessages == 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Exchange a few encrypted messages to see live conversation analytics here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InsightMetricCard("Messages", insights.totalMessages.toString(), Modifier.weight(1f))
                    InsightMetricCard("Words", insights.totalWords.toString(), Modifier.weight(1f))
                    InsightMetricCard("Peak Hour", insights.peakHourLabel, Modifier.weight(1f))
                }

                // Conversation Balance Bar
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "You (${insights.sentByMe})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "$chatTitle (${insights.receivedFromPeer})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { myShare },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }

                // Media & Rich Content Breakdown
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InsightBreakdownChip("📷 Photos: ${insights.photoCount}")
                    InsightBreakdownChip("🎙️ Voice: ${insights.voiceCount}")
                    InsightBreakdownChip("📎 Files: ${insights.fileCount}")
                    InsightBreakdownChip("✨ Interactive: ${insights.interactiveCount}")
                }

                // Top Emoji Reactions
                if (insights.topEmojis.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Top Reactions",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            insights.topEmojis.forEach { (emoji, count) ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                ) {
                                    Text(
                                        text = "$emoji $count",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Done")
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun InsightMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InsightBreakdownChip(label: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun ThreadReplyPill(
    replyCount: Int,
    latestReplier: String,
    isOutgoing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .padding(top = 4.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Forum,
                contentDescription = "Open encrypted thread",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = if (replyCount == 1) "1 reply" else "$replyCount replies",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            if (latestReplier.isNotBlank()) {
                Text(
                    text = "• $latestReplier",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageThreadSheet(
    rootMessage: com.example.data.DecryptedMessage,
    replies: List<com.example.data.DecryptedMessage>,
    currentUserId: String,
    remainingSlowModeSec: Int,
    onSendThreadReply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var threadDraft by remember(rootMessage.id) { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .testTag("message_thread_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Forum,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Encrypted Thread",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (replies.isEmpty()) "Start a focused sub-conversation"
                        else "${replies.size} ${if (replies.size == 1) "reply" else "replies"} linked to this message",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close thread")
                }
            }

            // Root Message Context Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                            text = rootMessage.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = ElziMessageFormatter.formatMessageTime(rootMessage.createdAtMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = ElziMessageFormatter.formatChatListPreview(
                            rootMessage.plaintext.ifBlank { rootMessage.mediaFileName.ifBlank { rootMessage.messageType } }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Sub-Replies List
            if (replies.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No replies in this thread yet. Send the first reply below — it stays synced end-to-end across all devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(replies, key = { it.id }) { reply ->
                        val mine = reply.senderUid == currentUserId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (mine) "You" else reply.senderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = ElziMessageFormatter.formatMessageTime(reply.createdAtMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = ElziMessageFormatter.formatChatListPreview(
                                        reply.plaintext.ifBlank { reply.mediaFileName.ifBlank { reply.messageType } }
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            if (remainingSlowModeSec > 0) {
                Text(
                    text = "Slow mode active • Wait ${remainingSlowModeSec}s before sending",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Inline Thread Reply Composer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = threadDraft,
                    onValueChange = { if (it.length <= 2000) threadDraft = it },
                    placeholder = { Text("Reply in thread…") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("thread_reply_input"),
                )
                val canSendThread = threadDraft.isNotBlank() && remainingSlowModeSec <= 0
                Surface(
                    shape = CircleShape,
                    color = if (canSendThread) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canSendThread) {
                            val text = threadDraft.trim()
                            if (text.isNotEmpty()) {
                                onSendThreadReply(text)
                                threadDraft = ""
                            }
                        }
                        .testTag("thread_reply_send_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send thread reply",
                            tint = if (canSendThread) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}




