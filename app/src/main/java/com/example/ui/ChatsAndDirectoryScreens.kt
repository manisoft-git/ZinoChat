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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GroupAdd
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
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import com.example.data.ChatFolder
import com.example.data.ChatFolderStore
import com.example.data.ChatListItem
import com.example.data.ChatLockStore
import com.example.data.ChatNicknameNote
import com.example.data.ChatNicknameStore
import com.example.data.ChatReadCursorStore
import com.example.data.ElziMessageFormatter
import com.example.data.GhostPrivacyStore
import com.example.data.GlobalSearchMatch
import com.example.data.MessageReminderStore
import com.example.data.UiState
import com.example.ui.theme.LocalElziColors

@Composable
fun ChatsListPane(
    chatsState: UiState<List<ChatListItem>>,
    currentUserId: String,
    selectedChatId: String?,
    searchQuery: String,
    starredCount: Int,
    stealthMode: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onSelectChat: (String) -> Unit,
    onNewChatClick: () -> Unit,
    onOpenStarred: () -> Unit,
    onBroadcastMessage: (List<ChatListItem>, String) -> Unit,
    onTogglePin: (ChatListItem) -> Unit,
    onToggleMute: (ChatListItem) -> Unit,
    globalSearchResults: List<GlobalSearchMatch> = emptyList(),
    isSearchingGlobal: Boolean = false,
    onJumpToMessage: (chatId: String, messageId: String) -> Unit = { chatId, _ -> onSelectChat(chatId) },
    onOpenJoinGroup: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val elziColors = LocalElziColors.current
    val drafts by ChatDraftStore.drafts.collectAsStateWithLifecycle()
    val lockedChatIds by ChatLockStore.lockedChatIds.collectAsStateWithLifecycle()
    val hasLockPin by ChatLockStore.hasPin.collectAsStateWithLifecycle()
    val chatFolders by ChatFolderStore.folders.collectAsStateWithLifecycle()
    val archivedChatIds by ChatFolderStore.archivedIds.collectAsStateWithLifecycle()
    val nicknames by ChatNicknameStore.entries.collectAsStateWithLifecycle()
    val readCursors by ChatReadCursorStore.cursors.collectAsStateWithLifecycle()
    val reminders by MessageReminderStore.reminders.collectAsStateWithLifecycle()
    val ghostPrivacy by GhostPrivacyStore.settings.collectAsStateWithLifecycle()

    var filterMode by remember { mutableStateOf("all") }
    var optionsTarget by remember { mutableStateOf<ChatListItem?>(null) }
    var nicknameTarget by remember { mutableStateOf<ChatListItem?>(null) }
    var showBroadcastSheet by remember { mutableStateOf(false) }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    if (ghostPrivacy.isAnyActive) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.testTag("chats_ghost_badge"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VisibilityOff,
                                    contentDescription = "Ghost privacy active",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Ghost",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                val unreadChatsNow = remember(chatsState, readCursors, currentUserId) {
                    val list = (chatsState as? UiState.Success)?.data.orEmpty()
                    list.filter { chat ->
                        ChatReadCursorStore.hasUnread(
                            chatId = chat.thread.id,
                            lastSenderUid = chat.thread.lastSenderUid,
                            lastMessageAtMs = chat.thread.lastMessageAtMs,
                            currentUserId = currentUserId,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (unreadChatsNow.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val nowTs = System.currentTimeMillis()
                                unreadChatsNow.forEach { chat ->
                                    ChatReadCursorStore.markRead(
                                        context,
                                        chat.thread.id,
                                        maxOf(nowTs, chat.thread.lastMessageAtMs),
                                    )
                                }
                            },
                            modifier = Modifier.testTag("mark_all_read_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = "Mark all ${unreadChatsNow.size} unread chats as read",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (onOpenJoinGroup != null) {
                        IconButton(
                            onClick = onOpenJoinGroup,
                            modifier = Modifier.testTag("open_join_group_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GroupAdd,
                                contentDescription = "Join group with invite pass",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(
                        onClick = { showBroadcastSheet = true },
                        modifier = Modifier.testTag("open_broadcast_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = "Broadcast message to multiple chats",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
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
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("clear_chats_search"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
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

            // Filter Pills (Smart tabs + Unread + Official + Custom Folders + Locked + Archived)
            val allChatsData = (chatsState as? UiState.Success)?.data.orEmpty()
            val unreadPillCount = remember(allChatsData, readCursors, archivedChatIds, currentUserId) {
                allChatsData.count { item ->
                    item.thread.id !in archivedChatIds &&
                        ChatReadCursorStore.hasUnread(
                            chatId = item.thread.id,
                            lastSenderUid = item.thread.lastSenderUid,
                            lastMessageAtMs = item.thread.lastMessageAtMs,
                            currentUserId = currentUserId,
                        )
                }
            }
            val officialPillCount = remember(allChatsData, archivedChatIds) {
                allChatsData.count { it.isOfficialAdmin && it.thread.id !in archivedChatIds }
            }
            val filterOptions = remember(lockedChatIds, chatFolders, archivedChatIds, unreadPillCount, officialPillCount) {
                buildList {
                    add("all" to "All")
                    add("unread" to if (unreadPillCount > 0) "Unread ($unreadPillCount)" else "Unread")
                    add("direct" to "Chats")
                    add("groups" to "Groups")
                    add("vault" to "You")
                    if (officialPillCount > 0) {
                        add("official" to "Official ($officialPillCount)")
                    }
                    ChatFolder.entries.forEach { folder ->
                        val count = chatFolders.values.count { it == folder }
                        if (count > 0) {
                            add("folder_${folder.id}" to "${folder.label} ($count)")
                        }
                    }
                    if (lockedChatIds.isNotEmpty()) {
                        add("locked" to "Locked (${lockedChatIds.size})")
                    }
                    if (archivedChatIds.isNotEmpty()) {
                        add("archived" to "Archived (${archivedChatIds.size})")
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
                    val activeNowChats = remember(chatsState.data, archivedChatIds) {
                        chatsState.data.filter {
                            !it.isVault && !it.isGroup && it.peerOnline && it.thread.id !in archivedChatIds
                        }
                    }
                    val archivedCountInList = remember(chatsState.data, archivedChatIds) {
                        chatsState.data.count { it.thread.id in archivedChatIds }
                    }
                    val filtered = remember(chatsState.data, searchQuery, filterMode, lockedChatIds, chatFolders, archivedChatIds, nicknames, readCursors) {
                        chatsState.data.filter { item ->
                            val isLocked = item.thread.id in lockedChatIds
                            val isArchived = item.thread.id in archivedChatIds
                            val assignedFolder = chatFolders[item.thread.id]
                            val nickEntry = nicknames[item.thread.id]
                            val isUnread = ChatReadCursorStore.hasUnread(
                                chatId = item.thread.id,
                                lastSenderUid = item.thread.lastSenderUid,
                                lastMessageAtMs = item.thread.lastMessageAtMs,
                                currentUserId = currentUserId,
                            )
                            val matchesFilter = when {
                                filterMode == "archived" -> isArchived
                                filterMode == "locked" -> isLocked
                                filterMode == "unread" -> !isArchived && isUnread
                                filterMode == "official" -> !isArchived && item.isOfficialAdmin
                                filterMode.startsWith("folder_") -> {
                                    val folderId = filterMode.removePrefix("folder_")
                                    !isArchived && assignedFolder?.id == folderId
                                }
                                filterMode == "vault" -> !isArchived && item.isVault
                                filterMode == "groups" -> !isArchived && item.isGroup
                                filterMode == "direct" -> !isArchived && !item.isVault && !item.isGroup
                                else -> !isArchived
                            }
                            val q = searchQuery.trim().lowercase()
                            val matchesQuery = q.isEmpty() ||
                                item.title.lowercase().contains(q) ||
                                nickEntry?.nickname?.lowercase()?.contains(q) == true ||
                                nickEntry?.note?.lowercase()?.contains(q) == true ||
                                (!isLocked && item.decryptedPreview.lowercase().contains(q))
                            matchesFilter && matchesQuery
                        }
                    }

                    val hasGlobalSearchSection = searchQuery.trim().length >= 2 && (isSearchingGlobal || globalSearchResults.isNotEmpty())
                    if (filtered.isEmpty() && !hasGlobalSearchSection && !(filterMode == "all" && archivedCountInList > 0)) {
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
                                    text = when (filterMode) {
                                        "unread" -> "All caught up!"
                                        "official" -> "No official notices yet"
                                        "locked" -> "No locked chats"
                                        "archived" -> "No archived chats"
                                        else -> "No chats yet"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = when (filterMode) {
                                        "unread" -> "Every conversation in your inbox has been read."
                                        "official" -> "Verified updates from ELZI| • |MANI\$OFT will appear here."
                                        "locked" -> "Long-press any chat to protect it with your PIN."
                                        "archived" -> "Long-press any chat to archive it out of your inbox."
                                        else -> "Tap the button below to start a new chat or group."
                                    },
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
                            if (reminders.isNotEmpty() && searchQuery.isBlank() && filterMode == "all") {
                                item(key = "reminders_inbox_strip") {
                                    RemindersInboxStrip(
                                        reminders = reminders,
                                        onJumpToReminder = { rem ->
                                            val matchingChat = chatsState.data.firstOrNull { it.thread.id == rem.chatId }
                                            if (matchingChat != null && matchingChat.thread.id in lockedChatIds && hasLockPin) {
                                                pendingUnlockToOpen = matchingChat
                                            } else {
                                                onJumpToMessage(rem.chatId, rem.messageId)
                                            }
                                        },
                                        onCompleteReminder = { remId -> MessageReminderStore.complete(context, remId) },
                                        onSnoozeReminder = { remId -> MessageReminderStore.snooze(context, remId) },
                                    )
                                }
                            }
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
                                                val activeDisplayName = nicknames[onlineChat.thread.id]?.nickname
                                                    ?.takeIf { it.isNotBlank() } ?: onlineChat.title
                                                Column(
                                                    modifier = Modifier
                                                        .width(64.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable { handleChatTap(onlineChat) }
                                                        .padding(vertical = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                ) {
                                                    MonogramAvatar(
                                                        name = activeDisplayName,
                                                        colorIndex = onlineChat.avatarColorIndex,
                                                        size = 48.dp,
                                                        showOnlineDot = true,
                                                    )
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(
                                                        text = activeDisplayName.substringBefore(" "),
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
                            if (archivedCountInList > 0 && filterMode == "all" && searchQuery.isBlank()) {
                                item(key = "archived_banner_row") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { filterMode = "archived" }
                                            .padding(horizontal = 20.dp, vertical = 12.dp)
                                            .testTag("archived_chats_banner"),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Archive,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Text(
                                            text = "Archived",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "$archivedCountInList",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                            items(filtered, key = { it.thread.id }) { item ->
                                val isLocked = item.thread.id in lockedChatIds && hasLockPin
                                val draftText = drafts[item.thread.id].orEmpty()
                                val nickNote = nicknames[item.thread.id]
                                val hasUnread = ChatReadCursorStore.hasUnread(
                                    chatId = item.thread.id,
                                    lastSenderUid = item.thread.lastSenderUid,
                                    lastMessageAtMs = item.thread.lastMessageAtMs,
                                    currentUserId = currentUserId,
                                    cursorsSnapshot = readCursors,
                                )
                                ChatListRow(
                                    item = item,
                                    displayTitle = nickNote?.nickname?.takeIf { it.isNotBlank() } ?: item.title,
                                    hasNote = !nickNote?.note.isNullOrBlank(),
                                    hasUnread = hasUnread,
                                    selected = item.thread.id == selectedChatId,
                                    stealthMode = stealthMode,
                                    isLocked = isLocked,
                                    draftText = draftText,
                                    folder = chatFolders[item.thread.id],
                                    onClick = { handleChatTap(item) },
                                    onLongPress = { optionsTarget = item },
                                )
                            }

                            if (searchQuery.trim().length >= 2) {
                                item(key = "global_search_header") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = if (isSearchingGlobal) "Searching encrypted messages…"
                                            else "Messages (${globalSearchResults.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (isSearchingGlobal) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                                items(
                                    globalSearchResults,
                                    key = { "gsearch_${it.chatId}_${it.messageId}" },
                                ) { match ->
                                    val resolvedTitle = nicknames[match.chatId]?.nickname?.takeIf { it.isNotBlank() }
                                        ?: match.chatTitle
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onJumpToMessage(match.chatId, match.messageId) }
                                            .testTag("global_search_match_${match.messageId}"),
                                        color = MaterialTheme.colorScheme.background,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MonogramAvatar(
                                                name = resolvedTitle,
                                                colorIndex = match.avatarColorIndex,
                                                size = 42.dp,
                                                isVault = match.isVault,
                                                isGroup = match.isGroup,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = resolvedTitle,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = ElziMessageFormatter.formatMessageTime(match.createdAtMs),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                val highlighted = ElziMessageFormatter.formatRichMessageText(
                                                    rawText = "${match.senderName}: ${match.snippet}",
                                                    linkColor = MaterialTheme.colorScheme.primary,
                                                    codeBackground = MaterialTheme.colorScheme.surfaceVariant,
                                                    searchQuery = searchQuery,
                                                )
                                                Text(
                                                    text = highlighted,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(start = 70.dp),
                                    )
                                }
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
                    val targetIsArchived = target.thread.id in archivedChatIds
                    TextButton(
                        onClick = {
                            ChatFolderStore.setArchived(context, target.thread.id, !targetIsArchived)
                            optionsTarget = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_chat_archive_option"),
                    ) {
                        Icon(
                            imageVector = if (targetIsArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (targetIsArchived) "Unarchive chat" else "Archive chat",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(
                        onClick = {
                            nicknameTarget = target
                            optionsTarget = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_chat_nickname_option"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Nickname & Private Note",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Chat Folder",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    val currentFolder = chatFolders[target.thread.id]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = currentFolder == null,
                            onClick = {
                                ChatFolderStore.assignFolder(context, target.thread.id, null)
                                optionsTarget = null
                            },
                            label = { Text("None") },
                            shape = RoundedCornerShape(20.dp),
                        )
                        ChatFolder.entries.forEach { folderOption ->
                            FilterChip(
                                selected = currentFolder == folderOption,
                                onClick = {
                                    ChatFolderStore.assignFolder(context, target.thread.id, folderOption)
                                    optionsTarget = null
                                },
                                label = { Text(folderOption.label) },
                                shape = RoundedCornerShape(20.dp),
                            )
                        }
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

    val editNickTarget = nicknameTarget
    if (editNickTarget != null) {
        ChatNicknameNoteDialog(
            originalTitle = editNickTarget.title,
            existing = nicknames[editNickTarget.thread.id],
            onSave = { nick, note ->
                ChatNicknameStore.save(context, editNickTarget.thread.id, nick, note)
            },
            onDismiss = { nicknameTarget = null },
        )
    }

    if (showBroadcastSheet) {
        val currentChats = (chatsState as? UiState.Success)?.data.orEmpty()
        BroadcastMessageSheet(
            chats = currentChats,
            nicknames = nicknames,
            onSendBroadcast = onBroadcastMessage,
            onDismiss = { showBroadcastSheet = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListRow(
    item: ChatListItem,
    displayTitle: String,
    hasNote: Boolean,
    hasUnread: Boolean,
    selected: Boolean,
    stealthMode: Boolean,
    isLocked: Boolean,
    draftText: String,
    folder: ChatFolder?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val uiPrefs by com.example.data.AppPersonalizationStore.prefs.collectAsStateWithLifecycle()
    val compact = uiPrefs.compactChatList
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
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = if (compact) 7.dp else 12.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonogramAvatar(
                name = displayTitle,
                colorIndex = item.avatarColorIndex,
                size = if (compact) 42.dp else 52.dp,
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
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (hasUnread) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (item.isOfficialAdmin) ManisoftBluePalette.RoyalBlue else MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (item.isOfficialAdmin) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified Official Elzi Account",
                                tint = ManisoftBluePalette.RoyalBlue,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        if (hasNote) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = "Has private note",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (item.isBlocked) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = "Blocked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                        .testTag("chat_blocked_badge_${item.thread.id}"),
                                )
                            }
                        }
                        if (folder != null) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = folder.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatChatListTime(item.thread.lastMessageAtMs),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal,
                        color = if (hasUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    if (hasUnread) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(
                                    if (item.isOfficialAdmin) ManisoftBluePalette.RoyalBlue
                                    else MaterialTheme.colorScheme.primary
                                )
                                .testTag("chat_unread_dot_${item.thread.id}")
                        )
                    }
                }
            }
        }
    }
}
