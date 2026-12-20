package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMoodTheme
import com.example.data.ElziMessageFormatter
import com.example.data.ElziPoll
import com.example.ui.theme.LocalElziColors

@Composable
fun DateDividerPill(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 1.dp,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun ChatSearchBar(
    query: String,
    matchCount: Int,
    activeMatchIndex: Int,
    activeFilter: String = "all",
    onFilterChange: (String) -> Unit = {},
    onQueryChange: (String) -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("in_chat_search_input"),
                    placeholder = { Text("Search messages…", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        if (query.isNotBlank() || activeFilter != "all") {
                            Text(
                                text = if (matchCount == 0) "0/0" else "${activeMatchIndex + 1}/$matchCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    ),
                )
                IconButton(
                    onClick = onPrevMatch,
                    enabled = matchCount > 0,
                    modifier = Modifier.testTag("in_chat_search_prev"),
                ) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Previous match")
                }
                IconButton(
                    onClick = onNextMatch,
                    enabled = matchCount > 0,
                    modifier = Modifier.testTag("in_chat_search_next"),
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next match")
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("in_chat_search_close"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close search")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "all" to "All",
                    "photos" to "Photos",
                    "voice" to "Voice",
                    "files" to "Files",
                    "links" to "Links",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = activeFilter == key,
                        onClick = { onFilterChange(key) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("in_chat_search_filter_$key"),
                    )
                }
            }
        }
    }
}

@Composable
fun EncryptedPollCard(
    poll: ElziPoll,
    reactions: Map<String, String>,
    currentUserId: String,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onVoteOption: (Int) -> Unit,
) {
    val votesByOption = remember(reactions, poll.options.size) {
        ElziMessageFormatter.extractPollVotes(reactions, poll.options.size)
    }
    val totalVotes = votesByOption.sumOf { it.size }
    val myVoteToken = reactions[currentUserId]

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Poll,
                contentDescription = null,
                tint = if (isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "ENCRYPTED POLL",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = secondaryTextColor,
            )
        }

        Text(
            text = poll.question,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = primaryTextColor,
        )

        poll.options.forEachIndexed { index, option ->
            val optionVoters = votesByOption[index]
            val count = optionVoters.size
            val ratio = if (totalVotes > 0) count.toFloat() / totalVotes.toFloat() else 0f
            val animatedRatio by animateFloatAsState(
                targetValue = ratio,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "poll_bar_$index",
            )
            val isSelected = myVoteToken == ElziMessageFormatter.pollVoteToken(index)
            val pct = (ratio * 100f).toInt()

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onVoteOption(index) }
                    .testTag("poll_option_$index"),
                shape = RoundedCornerShape(12.dp),
                color = if (isOutgoing) Color.White.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 0.75.dp,
                    color = when {
                        isSelected && isOutgoing -> Color.White
                        isSelected -> MaterialTheme.colorScheme.primary
                        isOutgoing -> Color.White.copy(alpha = 0.25f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                ),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Animated progress bar fill
                    if (animatedRatio > 0.01f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .fillMaxWidth(animatedRatio)
                                .background(
                                    if (isOutgoing) Color.White.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                )
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.Poll,
                            contentDescription = null,
                            tint = when {
                                isSelected && isOutgoing -> Color.White
                                isSelected -> MaterialTheme.colorScheme.primary
                                else -> secondaryTextColor
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = primaryTextColor,
                            modifier = Modifier.weight(1f),
                        )
                        if (totalVotes > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "$pct% ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = secondaryTextColor,
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = when (totalVotes) {
                0 -> "Tap an option to vote"
                1 -> "1 vote • Tap again to change"
                else -> "$totalVotes votes • Tap to change"
            },
            style = MaterialTheme.typography.labelSmall,
            color = secondaryTextColor,
        )
    }
}

@Composable
fun WhisperMessageCard(
    secretText: String,
    messageId: String,
    isOutgoing: Boolean,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    searchQuery: String,
) {
    val elziColors = LocalElziColors.current
    var revealed by remember(messageId) { mutableStateOf(false) }

    AnimatedContent(
        targetState = revealed,
        label = "whisper_reveal_$messageId",
    ) { isShown ->
        if (!isShown) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { revealed = true }
                    .testTag("whisper_reveal_$messageId"),
                shape = RoundedCornerShape(14.dp),
                color = if (isOutgoing) Color.White.copy(alpha = 0.20f)
                else elziColors.goldContainer.copy(alpha = 0.85f),
                border = BorderStroke(
                    1.dp,
                    if (isOutgoing) Color.White.copy(alpha = 0.35f)
                    else elziColors.goldBadge.copy(alpha = 0.45f),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.VisibilityOff,
                        contentDescription = "Reveal secret whisper",
                        tint = if (isOutgoing) Color.White else elziColors.goldBadge,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Secret Whisper",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Tap to peek • stays hidden until tapped",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOutgoing) Color.White.copy(alpha = 0.82f)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { revealed = false },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Whisper • tap to hide again",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryTextColor,
                    )
                }
                val styled = ElziMessageFormatter.formatRichMessageText(
                    rawText = secretText,
                    linkColor = if (isOutgoing) Color(0xFFFFF59D) else MaterialTheme.colorScheme.primary,
                    codeBackground = if (isOutgoing) Color.Black.copy(alpha = 0.22f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    searchQuery = searchQuery,
                )
                Text(
                    text = styled,
                    style = MaterialTheme.typography.bodyLarge,
                    color = primaryTextColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePollSheet(
    onCreatePoll: (question: String, options: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    val validOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val canSubmit = question.trim().isNotEmpty() && validOptions.size >= 2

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Poll,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Create Encrypted Poll",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "End-to-end encrypted with live vote bars",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = { if (it.length <= 200) question = it },
                label = { Text("Ask a question") },
                placeholder = { Text("Where should we eat tonight?") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("poll_question_input"),
                shape = RoundedCornerShape(16.dp),
                maxLines = 3,
            )

            Text(
                text = "Options (${options.size}/6)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )

            options.forEachIndexed { idx, value ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { next ->
                            if (next.length <= 100) options[idx] = next
                        },
                        label = { Text("Option ${idx + 1}") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("poll_option_input_$idx"),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                    )
                    if (options.size > 2) {
                        IconButton(onClick = { options.removeAt(idx) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove option")
                        }
                    }
                }
            }

            if (options.size < 6) {
                OutlinedButton(
                    onClick = { options.add("") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_add_option_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add another option")
                }
            }

            Button(
                onClick = {
                    if (canSubmit) {
                        onCreatePoll(question.trim(), validOptions)
                        onDismiss()
                    }
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("poll_send_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Send Encrypted Poll", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThemePickerSheet(
    currentTheme: ChatMoodTheme,
    onSelectTheme: (ChatMoodTheme) -> Unit,
    onDismiss: () -> Unit,
) {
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
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Chat Mood & Theme",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Customize this chat's wallpaper and bubble gradient",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ChatMoodTheme.entries, key = { it.id }) { theme ->
                    val selected = theme == currentTheme
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                onSelectTheme(theme)
                                onDismiss()
                            }
                            .testTag("chat_theme_${theme.id}"),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(theme.backdropLightTop, theme.backdropLightBottom)
                                        )
                                    )
                                    .padding(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .width(56.dp)
                                        .height(20.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(theme.outgoingStart, theme.outgoingEnd)
                                            )
                                        )
                                )
                                if (selected) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .size(20.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = theme.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = theme.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
