package com.example.ui

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ElziEvent
import com.example.data.ElziMessageFormatter
import com.example.data.ElziSticker
import com.example.data.ElziStickerCatalog
import com.example.data.PinnedMessageSummary
import com.example.data.ScheduledMessage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun EncryptedEventCard(
    event: ElziEvent,
    reactions: Map<String, String>,
    currentUserId: String,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onSelectRsvp: (String) -> Unit,
) {
    val context = LocalContext.current
    val rsvps = remember(reactions) { ElziMessageFormatter.extractEventRsvps(reactions) }
    val myChoice = remember(reactions, currentUserId) {
        when (reactions[currentUserId]) {
            ElziMessageFormatter.rsvpReactionToken("yes") -> "yes"
            ElziMessageFormatter.rsvpReactionToken("maybe") -> "maybe"
            ElziMessageFormatter.rsvpReactionToken("no") -> "no"
            else -> null
        }
    }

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
                    imageVector = Icons.Filled.Event,
                    contentDescription = null,
                    tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Event & RSVP",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryTextColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        val calIntent = Intent(Intent.ACTION_INSERT).apply {
                            data = CalendarContract.Events.CONTENT_URI
                            putExtra(CalendarContract.Events.TITLE, event.title)
                            if (event.location.isNotBlank()) {
                                putExtra(CalendarContract.Events.EVENT_LOCATION, event.location)
                            }
                            val desc = buildString {
                                append("Time: ${event.dateTime}")
                                if (event.note.isNotBlank()) append("\n${event.note}")
                            }
                            putExtra(CalendarContract.Events.DESCRIPTION, desc)
                        }
                        runCatching { context.startActivity(calIntent) }
                    }
                    .testTag("event_add_to_calendar_button"),
                shape = RoundedCornerShape(50),
                color = if (isOutgoing) Color.White.copy(alpha = 0.22f)
                else MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = "Add to Calendar",
                        tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Calendar",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Text(
            text = event.title,
            style = MaterialTheme.typography.titleMedium,
            color = primaryTextColor,
            fontWeight = FontWeight.Bold,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.AccessTime,
                contentDescription = null,
                tint = secondaryTextColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = event.dateTime,
                style = MaterialTheme.typography.bodySmall,
                color = primaryTextColor,
                fontWeight = FontWeight.Medium,
            )
        }

        if (event.location.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = secondaryTextColor,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = event.location,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor,
                )
            }
        }

        if (event.note.isNotBlank()) {
            Text(
                text = event.note,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val rsvpOptions = listOf(
                Triple("yes", "Going", rsvps.goingUids.size),
                Triple("maybe", "Maybe", rsvps.maybeUids.size),
                Triple("no", "No", rsvps.cantGoUids.size),
            )
            rsvpOptions.forEach { (choice, label, count) ->
                val active = myChoice == choice
                val pillBg = when {
                    active && isOutgoing -> Color.White
                    active -> MaterialTheme.colorScheme.primary
                    isOutgoing -> Color.White.copy(alpha = 0.2f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val pillText = when {
                    active && isOutgoing -> MaterialTheme.colorScheme.primary
                    active -> Color.White
                    isOutgoing -> Color.White
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectRsvp(ElziMessageFormatter.rsvpReactionToken(choice)) }
                        .testTag("event_rsvp_$choice"),
                    shape = RoundedCornerShape(12.dp),
                    color = pillBg,
                ) {
                    Text(
                        text = if (count > 0) "$label ($count)" else label,
                        style = MaterialTheme.typography.labelSmall,
                        color = pillText,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEventSheet(
    onCreateEvent: (title: String, dateTime: String, location: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var dateTime by remember { mutableStateOf("Tonight, 7:00 PM") }
    var location by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val presets = listOf("Tonight, 7:00 PM", "Tomorrow, 6:00 PM", "Saturday, 2:00 PM", "Sunday Brunch, 11:00 AM")
    val canSend = title.trim().isNotEmpty() && dateTime.trim().isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Create Encrypted Event",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Friends can RSVP right inside the chat or add it to their calendar in one tap.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 140) title = it },
                label = { Text("Event title") },
                placeholder = { Text("e.g. Friday Dinner & Movie") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_title_input"),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = dateTime == preset,
                        onClick = { dateTime = preset },
                        label = { Text(preset) },
                        shape = RoundedCornerShape(20.dp),
                    )
                }
            }

            OutlinedTextField(
                value = dateTime,
                onValueChange = { if (it.length <= 100) dateTime = it },
                label = { Text("Date & time") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("event_datetime_input"),
            )

            OutlinedTextField(
                value = location,
                onValueChange = { if (it.length <= 120) location = it },
                label = { Text("Location (optional)") },
                placeholder = { Text("e.g. Blossom Cafe") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 240) note = it },
                label = { Text("Details (optional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    onCreateEvent(title.trim(), dateTime.trim(), location.trim(), note.trim())
                    onDismiss()
                },
                enabled = canSend,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_event_button"),
            ) {
                Text("Send Event Invite")
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun ElziStickerCard(
    sticker: ElziSticker,
    isOutgoing: Boolean,
) {
    val accent = Color(sticker.accentHex)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(
            1.5.dp,
            if (isOutgoing) Color.White.copy(alpha = 0.45f) else accent.copy(alpha = 0.35f),
        ),
        modifier = Modifier
            .width(154.dp)
            .padding(vertical = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        if (isOutgoing) {
                            listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))
                        } else {
                            listOf(accent.copy(alpha = 0.16f), accent.copy(alpha = 0.05f))
                        }
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = sticker.emoji, fontSize = 50.sp)
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isOutgoing) Color.White else accent,
            ) {
                Text(
                    text = sticker.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isOutgoing) accent else Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private val EmojiCategories: List<Pair<String, List<String>>> = listOf(
    "Smileys" to listOf(
        "😀", "😂", "🥹", "😍", "🥰", "😘", "😎", "🤩",
        "🥳", "😊", "🤭", "🤗", "😌", "🤔", "😮", "😢",
        "😭", "😤", "😴", "🤯", "😇", "🤠", "🥺", "🫶",
    ),
    "Pink & Love" to listOf(
        "💖", "💕", "💗", "💓", "💞", "💘", "❤️", "🩷",
        "🌸", "🌺", "🌷", "🌹", "🎀", "🦋", "✨", "💫",
        "👑", "💎", "💄", "💅", "🧸", "🍓", "🧁", "💌",
    ),
    "Gestures" to listOf(
        "👍", "👎", "👏", "🙌", "🤝", "🙏", "✌️", "🤞",
        "🤟", "🤙", "👋", "👌", "💪", "🫡", "👀", "💯",
    ),
    "Party" to listOf(
        "🎉", "🎊", "🎈", "🎁", "🎂", "🥂", "🔥", "⭐",
        "🌟", "🎶", "🎵", "🎧", "🎬", "📸", "✈️", "🌴",
    ),
    "Food" to listOf(
        "☕", "🧋", "🍕", "🍔", "🍟", "🍣", "🌮", "🍰",
        "🍩", "🍪", "🍫", "🍦", "🍉", "🍑", "🥑", "🍿",
    ),
)

@Composable
fun EmojiAndStickerTray(
    onInsertEmoji: (String) -> Unit,
    onSendSticker: (ElziSticker) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Emojis, 1 = Stickers
    var emojiCategoryIdx by remember { mutableIntStateOf(0) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Mode Tabs (Emojis vs Elzi Stickers)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Emojis") },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("tray_tab_emojis"),
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("Elzi Stickers ✨") },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("tray_tab_stickers"),
                )
            }

            if (activeTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EmojiCategories.forEachIndexed { idx, (label, _) ->
                        val selected = emojiCategoryIdx == idx
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { emojiCategoryIdx = idx },
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                val emojis = EmojiCategories[emojiCategoryIdx].second
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentPadding = PaddingValues(8.dp),
                ) {
                    items(emojis) { emoji ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onInsertEmoji(emoji) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 25.sp)
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(226.dp),
                    contentPadding = PaddingValues(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(ElziStickerCatalog, key = { it.id }) { sticker ->
                        val accent = Color(sticker.accentHex)
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSendSticker(sticker) }
                                .testTag("sticker_item_${sticker.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(text = sticker.emoji, fontSize = 32.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = sticker.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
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
}

@Composable
fun QuickFormattingRow(
    onWrapFormat: (prefix: String, suffix: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val tools = listOf(
            Triple("Bold", "*", "*"),
            Triple("Italic", "_", "_"),
            Triple("Strike", "~", "~"),
            Triple("Code", "`", "`"),
            Triple("Spoiler", "||", "||"),
        )
        tools.forEach { (label, pre, suf) ->
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { onWrapFormat(pre, suf) }
                    .testTag("format_chip_${label.lowercase()}"),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleMessageSheet(
    initialText: String,
    onSchedule: (text: String, sendAtMs: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initialText) }
    val now = remember { System.currentTimeMillis() }
    val tomorrow9Am = remember {
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
    }
    val presets = remember(now) {
        listOf(
            "In 1 min" to (now + 60_000L),
            "In 15 min" to (now + 15 * 60_000L),
            "In 1 hour" to (now + 60 * 60_000L),
            "In 3 hours" to (now + 3 * 60 * 60_000L),
            "Tomorrow 9 AM" to tomorrow9Am,
        )
    }
    var selectedTimeMs by remember { mutableLongStateOf(presets[1].second) }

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
                Icon(Icons.Filled.ScheduleSend, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Schedule Message",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Elzi will encrypt and send this automatically at the scheduled time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 2000) text = it },
                label = { Text("Message") },
                placeholder = { Text("Happy birthday! 🎉") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_message_input"),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (label, ts) ->
                    FilterChip(
                        selected = selectedTimeMs == ts,
                        onClick = { selectedTimeMs = ts },
                        label = { Text(label) },
                        shape = RoundedCornerShape(20.dp),
                    )
                }
            }

            val formattedTarget = remember(selectedTimeMs) {
                SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date(selectedTimeMs))
            }
            Text(
                text = "Scheduled for $formattedTarget",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )

            Button(
                onClick = {
                    onSchedule(text.trim(), selectedTimeMs)
                    onDismiss()
                },
                enabled = text.trim().isNotEmpty(),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_schedule_button"),
            ) {
                Text("Schedule Send")
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun ScheduledMessagesBanner(
    scheduled: List<ScheduledMessage>,
    onSendNow: (ScheduledMessage) -> Unit,
    onCancel: (ScheduledMessage) -> Unit,
) {
    if (scheduled.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.ScheduleSend,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${scheduled.size} scheduled ${if (scheduled.size == 1) "message" else "messages"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    scheduled.forEach { item ->
                        val timeStr = remember(item.sendAtMs) {
                            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(item.sendAtMs))
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Sends $timeStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                IconButton(onClick = { onSendNow(item) }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send now",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(onClick = { onCancel(item) }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Cancel scheduled message",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
fun PinnedMessageBanner(
    pin: PinnedMessageSummary,
    onJumpToMessage: () -> Unit,
    onUnpin: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onJumpToMessage)
                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                    .testTag("pinned_message_banner"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(30.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pinned • ${pin.senderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pin.snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onUnpin) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Unpin message",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
