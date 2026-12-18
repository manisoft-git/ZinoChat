package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ChatDraftStore
import com.example.data.ChatListItem
import com.example.data.ChatLockStore
import com.example.data.UiState
import com.example.ui.theme.LocalElziColors

@Composable
fun ChatsListPane(
    chatsState: UiState<List<ChatListItem>>,
    selectedChatId: String?,
    searchQuery: String,
    starredCount: Int,
    stealthMode: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onSelectChat: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onOpenStarred: () -> Unit,
    onTogglePin: (ChatListItem) -> Unit,
    onToggleMute: (ChatListItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val elziColors = LocalElziColors.current
    val drafts by ChatDraftStore.drafts.collectAsStateWithLifecycle()
    val lockedChatIds by ChatLockStore.lockedChatIds.collectAsStateWithLifecycle()
    val hasLockPin by ChatLockStore.hasPin.collectAsStateWithLifecycle()

    var filterMode by remember { mutableStateOf("all") }
    var optionsTarget by remember { mutableStateOf<ChatListItem?>(null) }
    var pendingUnlockToOpen by remember { mutableStateOf<ChatListItem?>(null) }
    var pendingUnlockToRemoveLock by remember { mutableStateOf<ChatListItem?>(null) }
    var pendingSetPinToLock by remember { mutableStateOf<ChatListItem?>(null) }

    fun handleChatTap(item: ChatListItem) {
        if (item.thread.id in lockedChatIds && hasLockPin) {
            pendingUnlockToOpen = item
        } else {
            onSelectChat(item.thread.id)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean WhatsApp-style Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium.merge(
                        TextStyle(
                            brush = Brush.horizontalGradient(
                                listOf(elziColors.pinkGradientStart, elziColors.pinkGradientEnd)
                            ),
                            fontWeight = FontWeight.ExtraBold,
                        )
                    ),
                )
                IconButton(
                    onClick = onOpenStarred,
                    modifier = Modifier.testTag("open_starred_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Starred messages ($starredCount)",
                        tint = elziColors.goldBadge,
                    )
                }
            }

            // Search Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("chats_search_input"),
                placeholder = {
                    Text(
                        text = stringResource(R.string.hint_search_chats),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                )
            )

            // Filter Pills
            val filterOptions = remember(lockedChatIds.isNotEmpty()) {
                buildList {
                    add("all" to "All")
                    add("direct" to "Chats")
                    add("groups" to "Groups")
                    add("vault" to "You")
                    if (lockedChatIds.isNotEmpty()) {
                        add("locked" to "Locked (${lockedChatIds.size})")
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filterOptions.forEach { (key, label) ->
                    FilterChip(
                        selected = filterMode == key,
                        onClick = { filterMode = key },
                        label = { Text(label) },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("chat_filter_$key"),
                    )
                }
            }

            when (chatsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = chatsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                is UiState.Success -> {
                    val activeNowChats = remember(chatsState.data) {
                        chatsState.data.filter { !it.isVault && !it.isGroup && it.peerOnline }
                    }
                    val filtered = remember(chatsState.data, searchQuery, filterMode, lockedChatIds) {
                        chatsState.data.filter { item ->
                            val isLocked = item.thread.id in lockedChatIds
                            val matchesFilter = when (filterMode) {
                                "vault" -> item.isVault
                                "groups" -> item.isGroup
                                "direct" -> !item.isVault && !item.isGroup
                                "locked" -> isLocked
                                else -> true
                            }
                            val q = searchQuery.trim().lowercase()
                            val matchesQuery = q.isEmpty() ||
                                item.title.lowercase().contains(q) ||
                                (!isLocked && item.decryptedPreview.lowercase().contains(q))
                            matchesFilter && matchesQuery
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = if (filterMode == "locked") "No locked chats" else "No chats yet",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (filterMode == "locked") "Long-press any chat to protect it with your PIN."
                                    else "Tap the button below to start a new chat or group.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 92.dp),
                        ) {
                            if (activeNowChats.isNotEmpty() && searchQuery.isBlank() && filterMode == "all") {
                                item(key = "active_now_strip") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 6.dp),
                                    ) {
                                        Text(
                                            text = "Active now",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 14.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            activeNowChats.forEach { onlineChat ->
                                                Column(
                                                    modifier = Modifier
                                                        .width(64.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable { handleChatTap(onlineChat) }
                                                        .padding(vertical = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                ) {
                                                    MonogramAvatar(
                                                        name = onlineChat.title,
                                                        colorIndex = onlineChat.avatarColorIndex,
                                                        size = 48.dp,
                                                        showOnlineDot = true,
                                                    )
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(
                                                        text = onlineChat.title.substringBefore(" "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            items(filtered, key = { it.thread.id }) { item ->
                                val isLocked = item.thread.id in lockedChatIds && hasLockPin
                                val draftText = drafts[item.thread.id].orEmpty()
                                ChatListRow(
                                    item = item,
                                    selected = item.thread.id == selectedChatId,
                                    stealthMode = stealthMode,
                                    isLocked = isLocked,
                                    draftText = draftText,
                                    onClick = { handleChatTap(item) },
                                    onLongPress = { optionsTarget = item },
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .size(58.dp)
                .shadow(10.dp, RoundedCornerShape(20.dp), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(elziColors.pinkGradientStart, elziColors.pinkGradientEnd)
                    )
                )
                .clickable(onClick = onNewChatClick)
                .testTag("new_chat_fab"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = stringResource(R.string.cd_new_chat),
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }

    val target = optionsTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { optionsTarget = null },
            title = { Text(target.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            onTogglePin(target)
                            optionsTarget = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (target.isPinned) "Unpin from top" else "Pin chat to top",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(
                        onClick = {
                            onToggleMute(target)
                            optionsTarget = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (target.isMuted) "Unmute chat" else "Mute notifications",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    val targetIsLocked = target.thread.id in lockedChatIds && hasLockPin
                    TextButton(
                        onClick = {
                            optionsTarget = null
                            if (targetIsLocked) {
                                pendingUnlockToRemoveLock = target
                            } else if (hasLockPin) {
                                ChatLockStore.setChatLocked(context, target.thread.id, true)
                            } else {
                                pendingSetPinToLock = target
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_chat_lock_option"),
                    ) {
                        Icon(
                            imageVector = if (targetIsLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (targetIsLocked) "Unlock chat" else "Lock chat with PIN",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { optionsTarget = null }) {
                    Text("Close")
                }
            }
        )
    }

    val unlockTarget = pendingUnlockToOpen
    if (unlockTarget != null) {
        ChatLockPinDialog(
            mode = ChatLockPinMode.UNLOCK_CHAT,
            chatTitle = unlockTarget.title,
            onPinSuccess = {
                pendingUnlockToOpen = null
                onSelectChat(unlockTarget.thread.id)
            },
            onDismiss = { pendingUnlockToOpen = null },
        )
    }

    val removeLockTarget = pendingUnlockToRemoveLock
    if (removeLockTarget != null) {
        ChatLockPinDialog(
            mode = ChatLockPinMode.UNLOCK_CHAT,
            chatTitle = removeLockTarget.title,
            onPinSuccess = {
                ChatLockStore.setChatLocked(context, removeLockTarget.thread.id, false)
                pendingUnlockToRemoveLock = null
            },
            onDismiss = { pendingUnlockToRemoveLock = null },
        )
    }

    val setPinTarget = pendingSetPinToLock
    if (setPinTarget != null) {
        ChatLockPinDialog(
            mode = ChatLockPinMode.SET_PIN,
            onPinSuccess = {
                ChatLockStore.setChatLocked(context, setPinTarget.thread.id, true)
                pendingSetPinToLock = null
            },
            onDismiss = { pendingSetPinToLock = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListRow(
    item: ChatListItem,
    selected: Boolean,
    stealthMode: Boolean,
    isLocked: Boolean,
    draftText: String,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress,
            )
            .testTag("chat_item_${item.thread.id}"),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonogramAvatar(
                name = item.title,
                colorIndex = item.avatarColorIndex,
                size = 52.dp,
                isVault = item.isVault,
                isGroup = item.isGroup,
                showOnlineDot = item.peerOnline,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatChatListTime(item.thread.lastMessageAtMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when {
                        isLocked -> {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Locked chat",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Locked chat • Tap to unlock",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        draftText.isNotBlank() && !stealthMode -> {
                            val primaryColor = MaterialTheme.colorScheme.primary
                            val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold)) {
                                        append("Draft: ")
                                    }
                                    withStyle(SpanStyle(color = mutedColor)) {
                                        append(draftText.replace('\n', ' '))
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        item.typingLabel != null -> {
                            Text(
                                text = item.typingLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        else -> {
                            val previewIcon = when (item.thread.lastMessageType) {
                                "image" -> Icons.Filled.Photo
                                "audio" -> Icons.Filled.Mic
                                "file" -> Icons.Filled.InsertDriveFile
                                else -> null
                            }
                            if (previewIcon != null && !stealthMode) {
                                Icon(
                                    imageVector = previewIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = if (stealthMode) "Message" else item.decryptedPreview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (isLocked) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Protected by PIN",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (item.disappearingSeconds > 0L) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Disappearing messages active",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (item.isMuted) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = "Muted",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    if (item.isPinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}
