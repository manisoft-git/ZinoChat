package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BroadcastChannel
import com.example.data.OFFICIAL_ADMIN_SENDER

@Composable
fun ManisoftChannelsTab(
    channels: List<BroadcastChannel>,
    isOwnerAdmin: Boolean,
    onCreateOfficialChannel: () -> Unit,
    onOpenChannelFeed: (BroadcastChannel) -> Unit,
    onToggleVerified: (BroadcastChannel, Boolean) -> Unit,
    onToggleSuspended: (BroadcastChannel, Boolean) -> Unit,
    onDeleteChannel: (BroadcastChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("all") } // all, verified, official, suspended
    var deleteTarget by remember { mutableStateOf<BroadcastChannel?>(null) }

    val totalFollowers = remember(channels) { channels.sumOf { it.followerCount } }
    val verifiedCount = remember(channels) { channels.count { it.verified } }
    val suspendedCount = remember(channels) { channels.count { it.suspended } }

    val filtered = remember(channels, searchQuery, filterMode) {
        val q = searchQuery.trim().lowercase()
        channels.filter { ch ->
            val matchFilter = when (filterMode) {
                "verified" -> ch.verified
                "official" -> ch.official
                "suspended" -> ch.suspended
                else -> true
            }
            val matchSearch = q.isEmpty() ||
                ch.name.lowercase().contains(q) ||
                ch.handle.lowercase().contains(q) ||
                ch.ownerName.lowercase().contains(q) ||
                ch.category.lowercase().contains(q)
            matchFilter && matchSearch
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // KPI Telemetry Strip
        item(key = "channels_kpi_strip") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChannelKpiCard(
                    label = "Channels",
                    value = channels.size.toString(),
                    accent = ManisoftBluePalette.SkyCyan,
                    modifier = Modifier.weight(1f),
                )
                ChannelKpiCard(
                    label = "Verified",
                    value = verifiedCount.toString(),
                    accent = ManisoftBluePalette.OnlineGreen,
                    modifier = Modifier.weight(1f),
                )
                ChannelKpiCard(
                    label = "Followers",
                    value = formatCompactCount(totalFollowers),
                    accent = ManisoftBluePalette.RoyalBlue,
                    modifier = Modifier.weight(1f),
                )
                ChannelKpiCard(
                    label = "Paused",
                    value = suspendedCount.toString(),
                    accent = if (suspendedCount > 0) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Launch Official Channel CTA
        item(key = "launch_official_channel_cta") {
            Button(
                onClick = onCreateOfficialChannel,
                enabled = isOwnerAdmin,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ManisoftBluePalette.RoyalBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_launch_official_channel_btn"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Launch Official $OFFICIAL_ADMIN_SENDER Channel",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Search & Filter Chips
        item(key = "channels_search_filter") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Search channels, @handles, creators…",
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = ManisoftBluePalette.SkyCyan,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = manisoftBlueTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_channels_search_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "all" to "All (${channels.size})",
                        "verified" to "Verified ($verifiedCount)",
                        "official" to "Official (${channels.count { it.official }})",
                        "suspended" to "Suspended ($suspendedCount)",
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = filterMode == key,
                            onClick = { filterMode = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ManisoftBluePalette.RoyalBlue,
                                selectedLabelColor = Color.White,
                                containerColor = ManisoftBluePalette.CardNavy,
                                labelColor = ManisoftBluePalette.TextSecondary,
                            ),
                            modifier = Modifier.testTag("admin_channels_filter_$key"),
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "channels_empty") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = ManisoftBluePalette.SkyCyan.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No channels match this filter",
                            style = MaterialTheme.typography.titleSmall,
                            color = ManisoftBluePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Tap above to launch an Official Verified Channel or clear your search.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ManisoftBluePalette.TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { ch ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ManisoftBluePalette.CardNavy,
                    border = BorderStroke(
                        1.dp,
                        when {
                            ch.suspended -> ManisoftBluePalette.AlertCrimson.copy(alpha = 0.65f)
                            ch.official -> ManisoftBluePalette.SkyCyan.copy(alpha = 0.7f)
                            else -> ManisoftBluePalette.BorderBlue
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_channel_card_${ch.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(ManisoftBluePalette.RoyalBlue, ManisoftBluePalette.SkyCyan)
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ManisoftBluePalette.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (ch.verified || ch.official) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = "Verified",
                                            tint = ManisoftBluePalette.SkyCyan,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${ch.formattedHandle} • ${ch.category} • By ${ch.ownerName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ManisoftBluePalette.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${ch.followerCount} followers • ${ch.postCount} posts" +
                                        (if (ch.suspended) " • SUSPENDED" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ch.suspended) ManisoftBluePalette.AlertCrimson else ManisoftBluePalette.SkyCyan,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onToggleVerified(ch, !ch.verified) },
                                enabled = isOwnerAdmin,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ManisoftBluePalette.SkyCyan.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_channel_verify_${ch.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = null,
                                    tint = ManisoftBluePalette.SkyCyan,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (ch.verified) "Unverify" else "Verify",
                                    color = ManisoftBluePalette.TextPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }

                            OutlinedButton(
                                onClick = { onToggleSuspended(ch, !ch.suspended) },
                                enabled = isOwnerAdmin,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (ch.suspended) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.WarningAmber,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_channel_suspend_${ch.id}"),
                            ) {
                                Icon(
                                    imageVector = if (ch.suspended) Icons.Filled.CheckCircle else Icons.Filled.Block,
                                    contentDescription = null,
                                    tint = if (ch.suspended) ManisoftBluePalette.OnlineGreen else ManisoftBluePalette.WarningAmber,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (ch.suspended) "Restore" else "Pause",
                                    color = ManisoftBluePalette.TextPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                )
                            }

                            OutlinedButton(
                                onClick = { onOpenChannelFeed(ch) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("admin_channel_open_${ch.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = "Open channel",
                                    tint = ManisoftBluePalette.SkyCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                            }

                            OutlinedButton(
                                onClick = { deleteTarget = ch },
                                enabled = isOwnerAdmin,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ManisoftBluePalette.AlertCrimson.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("admin_channel_delete_${ch.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete channel",
                                    tint = ManisoftBluePalette.AlertCrimson,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val target = deleteTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = ManisoftBluePalette.CardNavy,
            titleContentColor = ManisoftBluePalette.TextPrimary,
            textContentColor = ManisoftBluePalette.TextSecondary,
            title = { Text("Delete Channel Permanently?") },
            text = {
                Text("Remove \"${target.name}\" (${target.formattedHandle}) with ${target.followerCount} followers? This is logged in the Mani\$oft audit trail.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteChannel(target)
                        deleteTarget = null
                    }
                ) {
                    Text("Delete", color = ManisoftBluePalette.AlertCrimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = ManisoftBluePalette.SkyCyan)
                }
            },
        )
    }
}

@Composable
private fun ChannelKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ManisoftBluePalette.CardNavy,
        border = BorderStroke(1.dp, ManisoftBluePalette.BorderBlue),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ManisoftBluePalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
