package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiTaskState
import com.example.model.ScheduledPost
import com.example.ui.components.PlatformBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShimmerBox
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.CyanSignalContainer
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.ElectricCrimsonContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextSecondary
import com.example.util.ShareHelper
import com.example.util.VideoHelper

@Composable
fun ScheduleScreen(
    posts: List<ScheduledPost>,
    digestState: AiTaskState<String>,
    onSavePost: (ScheduledPost) -> Unit,
    onDeletePost: (String) -> Unit,
    onSharePost: (ScheduledPost) -> Unit,
    onGenerateDigest: () -> Unit
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf("ALL") }
    var editingPost by remember { mutableStateOf<ScheduledPost?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = remember(posts, filter) {
        if (filter == "ALL") posts
        else posts.filter { it.platform == filter || it.platform == "ALL" }
    }

    Scaffold(
        containerColor = ObsidianVoid,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingPost = null
                    showCreateDialog = true
                },
                containerColor = ElectricCrimson,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_schedule_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add scheduled post")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("schedule_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader("Publishing Queue & Calendar", "Exact-time reminders + native Sharesheet launch")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ALL", "YOUTUBE", "TIKTOK", "INSTAGRAM").forEach { plat ->
                        FilterChip(
                            selected = filter == plat,
                            onClick = { filter = plat },
                            label = { Text(plat.lowercase().replaceFirstChar { it.uppercase() }) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCrimsonContainer,
                                selectedLabelColor = ElectricCrimson
                            )
                        )
                    }
                }
            }

            // Export & Weekly Digest Controls
            item {
                StudioCard {
                    Text("Export & Weekly AI Digest", style = MaterialTheme.typography.titleSmall, color = CyanSignal)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                ShareHelper.shareText(context, "CreatorPilot Calendar CSV", VideoHelper.exportPostsAsCsv(posts))
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                ShareHelper.shareText(context, "CreatorPilot Calendar JSON", VideoHelper.exportPostsAsJson(posts))
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("JSON")
                        }
                        Button(
                            onClick = onGenerateDigest,
                            enabled = digestState !is AiTaskState.Loading,
                            modifier = Modifier.weight(1.2f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Digest")
                        }
                    }
                    when (digestState) {
                        is AiTaskState.Loading -> ShimmerBox(Modifier.padding(top = 10.dp).fillMaxWidth().height(80.dp))
                        is AiTaskState.Error -> Text(digestState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                        is AiTaskState.Success -> {
                            Spacer(Modifier.height(10.dp))
                            Text(digestState.data, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            TextButton(
                                onClick = { ShareHelper.shareText(context, "Weekly Growth Digest", digestState.data) }
                            ) { Text("Share Digest Card", color = CyanSignal) }
                        }
                        else -> Unit
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    StudioCard {
                        Text("No posts in this queue", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tap + below, generate an SEO Launch Pack in Studio, or send a video in AI Chat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id.ifBlank { it.hashCode().toString() } }) { post ->
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PlatformBadge(post.platform)
                                when (post.status) {
                                    "PUBLISHED" -> StatusPill("PUBLISHED", EmeraldSuccess, EmeraldSuccessContainer)
                                    "SCHEDULED" -> StatusPill(post.scheduledLabel.ifBlank { "SCHEDULED" }, CyanSignal, CyanSignalContainer)
                                    else -> StatusPill("DRAFT", AmberGold, AmberGoldContainer)
                                }
                            }
                            if (post.reminderEnabled && post.status == "SCHEDULED") {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = "Reminder active", tint = AmberGold, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(post.title, style = MaterialTheme.typography.titleMedium)
                        if (post.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(post.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("${post.tags.size} tags • Checklist ${post.checklistScore}/100", style = MaterialTheme.typography.labelSmall, color = CyanSignal)

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onSharePost(post) },
                                modifier = Modifier.height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Upload / Share")
                            }
                            Row {
                                if (post.status != "PUBLISHED") {
                                    IconButton(onClick = { onSavePost(post.copy(status = "PUBLISHED", reminderEnabled = false)) }) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark published", tint = EmeraldSuccess)
                                    }
                                }
                                IconButton(onClick = {
                                    ShareHelper.copyToClipboard(context, "Caption & Tags", ShareHelper.buildFullCaption(post))
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy caption", tint = CyanSignal)
                                }
                                IconButton(onClick = {
                                    editingPost = post
                                    showCreateDialog = true
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit post", tint = TextSecondary)
                                }
                                IconButton(onClick = { onDeletePost(post.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete post", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Text(
                            stringResource(R.string.share_video_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PostEditorDialog(
            initial = editingPost,
            onDismiss = { showCreateDialog = false },
            onSave = { saved ->
                onSavePost(saved)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun PostEditorDialog(
    initial: ScheduledPost?,
    onDismiss: () -> Unit,
    onSave: (ScheduledPost) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var tagsRaw by remember { mutableStateOf(initial?.tags?.joinToString(", ").orEmpty()) }
    var timePhrase by remember { mutableStateOf(initial?.scheduledLabel.orEmpty().ifBlank { "Today, 10:00 PM" }) }
    var platform by remember { mutableStateOf(initial?.platform ?: "YOUTUBE") }
    var reminderOn by remember { mutableStateOf(initial?.reminderEnabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Schedule New Post" else "Edit Post") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("YOUTUBE", "TIKTOK", "INSTAGRAM", "ALL").forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = { platform = p },
                            label = { Text(p.take(2), maxLines = 1) }
                        )
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description / Caption") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                OutlinedTextField(value = tagsRaw, onValueChange = { tagsRaw = it }, label = { Text("Tags (comma separated)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timePhrase, onValueChange = { timePhrase = it }, label = { Text("Time (e.g. Raat 10 bajy / Tomorrow 8PM)") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Exact upload reminder", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = reminderOn, onCheckedChange = { reminderOn = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val (ms, label) = VideoHelper.parseScheduleTime(timePhrase)
                    val base = initial ?: ScheduledPost()
                    onSave(
                        base.copy(
                            platform = platform,
                            title = title.ifBlank { "Untitled Video" },
                            description = description,
                            tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            scheduledAtEpochMs = ms,
                            scheduledLabel = label,
                            status = if (initial?.status == "PUBLISHED") "PUBLISHED" else "SCHEDULED",
                            reminderEnabled = reminderOn
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
