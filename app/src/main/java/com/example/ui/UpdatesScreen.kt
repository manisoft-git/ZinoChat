package com.example.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.draw.shadow
import com.example.data.DirectoryProfile
import com.example.data.StatusUpdate
import com.example.data.UiState
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.LocalElzinoColors
import kotlinx.coroutines.delay

@Composable
fun UpdatesScreen(
    statusesState: UiState<List<StatusUpdate>>,
    ownProfile: DirectoryProfile?,
    currentUserId: String,
    isUploading: Boolean,
    onPostTextStatus: (text: String, bgColorIndex: Int) -> Unit,
    onPostImageStatus: (uri: Uri, caption: String) -> Unit,
    onMarkStatusViewed: (StatusUpdate) -> Unit,
    onDeleteStatus: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val elzinoColors = LocalElzinoColors.current
    var showTextComposer by remember { mutableStateOf(false) }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var viewingStatus by remember { mutableStateOf<StatusUpdate?>(null) }

    val statusPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingImageUri = uri
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Updates",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            when (statusesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(statusesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }

                is UiState.Success -> {
                    val myStatuses = statusesState.data.filter { it.userId == currentUserId }
                    val contactStatuses = statusesState.data.filter { it.userId != currentUserId }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // My Status Card
                        item(key = "my_status_header") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (myStatuses.isNotEmpty()) {
                                            viewingStatus = myStatuses.first()
                                        } else {
                                            showTextComposer = true
                                        }
                                    }
                                    .testTag("my_status_card"),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .then(
                                                    if (myStatuses.isNotEmpty()) {
                                                        Modifier.border(
                                                            width = 2.8.dp,
                                                            brush = Brush.sweepGradient(
                                                                listOf(
                                                                    elzinoColors.storyRingStart,
                                                                    elzinoColors.storyRingMid,
                                                                    elzinoColors.storyRingEnd,
                                                                    elzinoColors.storyRingStart,
                                                                )
                                                            ),
                                                            shape = CircleShape,
                                                        )
                                                    } else {
                                                        Modifier.border(
                                                            width = 2.dp,
                                                            color = MaterialTheme.colorScheme.outline,
                                                            shape = CircleShape,
                                                        )
                                                    }
                                                )
                                                .padding(3.5.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            MonogramAvatar(
                                                name = ownProfile?.displayName ?: "Elo Zino",
                                                colorIndex = ownProfile?.avatarColor?.toInt() ?: 0,
                                                size = 46.dp,
                                            )
                                        }
                                        if (myStatuses.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .align(Alignment.BottomEnd)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "My Status",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = if (myStatuses.isEmpty()) {
                                                "Tap to share a 24-hour text or photo update"
                                            } else {
                                                "${myStatuses.size} active update(s) • ${myStatuses.first().viewerUids.size} view(s)"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        if (myStatuses.size > 1) {
                            item {
                                Text(
                                    text = "Your Active Updates",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                                )
                            }
                            items(myStatuses, key = { it.id }) { st ->
                                StatusRow(
                                    status = st,
                                    viewed = true,
                                    onClick = { viewingStatus = st },
                                )
                            }
                        }

                        item {
                            Text(
                                text = "Recent Updates",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                            )
                        }

                        if (contactStatuses.isEmpty()) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                ) {
                                    Text(
                                        text = "No recent updates from contacts.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp),
                                    )
                                }
                            }
                        } else {
                            items(contactStatuses, key = { it.id }) { status ->
                                val viewed = currentUserId in status.viewerUids
                                StatusRow(
                                    status = status,
                                    viewed = viewed,
                                    onClick = {
                                        onMarkStatusViewed(status)
                                        viewingStatus = status
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Stacked Status Composer FABs (Text + Photo, just like WhatsApp)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallFloatingActionButton(
                onClick = { showTextComposer = true },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("new_text_status_fab"),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "Post text status")
            }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(10.dp, RoundedCornerShape(20.dp), spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(elzinoColors.pinkGradientStart, elzinoColors.pinkGradientEnd)
                        )
                    )
                    .clickable {
                        statusPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("new_photo_status_fab"),
                contentAlignment = Alignment.Center,
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = "Post photo status", tint = Color.White)
                }
            }
        }
    }

    // Text Status Composer Dialog
    if (showTextComposer) {
        TextStatusComposerDialog(
            onDismiss = { showTextComposer = false },
            onPost = { text, colorIdx ->
                onPostTextStatus(text, colorIdx)
                showTextComposer = false
            }
        )
    }

    // Photo Status Caption Dialog
    val imgUri = pendingImageUri
    if (imgUri != null) {
        var caption by remember(imgUri) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingImageUri = null },
            title = { Text("Share Photo Status") },
            text = {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 400) caption = it },
                    label = { Text("Add a caption (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    onPostImageStatus(imgUri, caption)
                    pendingImageUri = null
                }) {
                    Text("Post Status")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImageUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Full-Screen Story Viewer Dialog
    val activeStory = viewingStatus
    if (activeStory != null) {
        StatusStoryViewerDialog(
            status = activeStory,
            isOwnStatus = activeStory.userId == currentUserId,
            onDelete = {
                onDeleteStatus(activeStory.id)
                viewingStatus = null
            },
            onDismiss = { viewingStatus = null },
        )
    }
}

@Composable
private fun StatusRow(
    status: StatusUpdate,
    viewed: Boolean,
    onClick: () -> Unit,
) {
    val elzinoColors = LocalElzinoColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .then(
                        if (!viewed) {
                            Modifier.border(
                                width = 2.8.dp,
                                brush = Brush.sweepGradient(
                                    listOf(
                                        elzinoColors.storyRingStart,
                                        elzinoColors.storyRingMid,
                                        elzinoColors.storyRingEnd,
                                        elzinoColors.storyRingStart,
                                    )
                                ),
                                shape = CircleShape,
                            )
                        } else {
                            Modifier.border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                        }
                    )
                    .padding(3.5.dp),
                contentAlignment = Alignment.Center,
            ) {
                MonogramAvatar(
                    name = status.authorName,
                    colorIndex = status.authorColor.toInt(),
                    size = 46.dp,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = status.authorName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (status.statusType == "image") {
                        "Photo story • ${formatMessageTime(status.createdAtMs)}"
                    } else {
                        "${status.text.take(40)} • ${formatMessageTime(status.createdAtMs)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TextStatusComposerDialog(
    onDismiss: () -> Unit,
    onPost: (String, Int) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
    val bgColor = AvatarPalette[colorIndex.coerceIn(0, AvatarPalette.lastIndex)]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Status Update") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(bgColor, bgColor.copy(alpha = 0.65f))
                            )
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text.ifBlank { "Type your 24h status…" },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AvatarPalette.forEachIndexed { idx, col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(col)
                                .then(
                                    if (idx == colorIndex) Modifier.border(2.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorIndex = idx }
                        )
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 400) text = it },
                    placeholder = { Text("What's on your mind?") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_text_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onPost(text, colorIndex) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("post_status_button"),
            ) {
                Text("Post")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun StatusStoryViewerDialog(
    status: StatusUpdate,
    isOwnStatus: Boolean,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var progress by remember(status.id) { mutableStateOf(0f) }
    LaunchedEffect(status.id) {
        val steps = 60
        for (i in 1..steps) {
            delay(100L)
            progress = i.toFloat() / steps
        }
        onDismiss()
    }

    val bgColor = AvatarPalette[status.bgColorIndex.toInt().coerceIn(0, AvatarPalette.lastIndex)]
    val decodedBitmap = remember(status.imageBase64) {
        val raw = status.imageBase64
        if (!raw.isNullOrBlank()) {
            try {
                val bytes = Base64.decode(raw, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } catch (_: Exception) {
                null
            }
        } else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (decodedBitmap != null) Color.Black
                    else bgColor
                )
        ) {
            if (decodedBitmap != null) {
                Image(
                    bitmap = decodedBitmap.asImageBitmap(),
                    contentDescription = status.text.ifBlank { "Status photo" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    text = status.text,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp)
                    .align(Alignment.TopCenter),
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonogramAvatar(
                        name = status.authorName,
                        colorIndex = status.authorColor.toInt(),
                        size = 40.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = status.authorName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = formatMessageTime(status.createdAtMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                    if (isOwnStatus) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete status", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close status", tint = Color.White)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (decodedBitmap != null && status.text.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 12.dp),
                    ) {
                        Text(
                            text = status.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.RemoveRedEye,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${status.viewerUids.size} viewer(s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}
