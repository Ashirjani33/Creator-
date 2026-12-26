package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AuditItem
import com.example.model.BrandWorkspace
import com.example.model.CreatorProfile
import com.example.model.ScheduledPost
import com.example.model.SocialAccount
import com.example.ui.components.KpiTile
import com.example.ui.components.PlatformBadge
import com.example.ui.components.PulsingLiveDot
import com.example.ui.components.SectionHeader
import com.example.ui.components.SeverityPill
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
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextSecondary
import com.example.util.VideoHelper

import com.example.model.AiTaskState
import com.example.model.YouTubeLiveStats
import com.example.ui.components.DirectConnectAppsCard

@Composable
fun HomeScreen(
    profile: CreatorProfile?,
    workspaces: List<BrandWorkspace>,
    accounts: List<SocialAccount>,
    posts: List<ScheduledPost>,
    audits: List<AuditItem>,
    isMonitoring: Boolean,
    youTubeAuthBusy: Boolean,
    youTubeAuthError: String?,
    liveStatsState: AiTaskState<YouTubeLiveStats>,
    hasCustomGeminiKey: Boolean,
    onConnectYouTube: () -> Unit,
    onConnectTikTok: () -> Unit,
    onConnectInstagram: () -> Unit,
    onScanNow: () -> Unit,
    onSwitchWorkspace: (String) -> Unit,
    onNavigateToChat: (Boolean) -> Unit, // openAuditTab
    onNavigateToStudio: () -> Unit,
    onNavigateToQueue: () -> Unit,
    onNavigateToAccounts: () -> Unit
) {
    val context = LocalContext.current
    val totalSubs = accounts.sumOf { it.subscribers }
    val totalViews = accounts.sumOf { it.totalViews }
    val pendingAudits = audits.filter { it.status == "PENDING" }
    val upcomingPosts = posts.filter { it.status == "SCHEDULED" || it.status == "DRAFT" }.take(3)
    val monitorOn = profile?.monitorEnabled ?: true

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header & Live Monitor Console Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.channelName ?: "CreatorPilot Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasCustomGeminiKey)
                            "${profile?.niche ?: "Creator Growth"} • Free Gemini API Key Active"
                        else
                            "${profile?.niche ?: "Creator Growth"} • Built-in Free Gemini AI",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanSignal
                    )
                }
                IconButton(
                    onClick = onScanNow,
                    enabled = !isMonitoring,
                    modifier = Modifier.testTag("home_scan_now_button")
                ) {
                    if (isMonitoring) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = CyanSignal)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Scan channels now", tint = CyanSignal)
                    }
                }
            }
        }

        // Live 24/7 Watch Banner
        item {
            Surface(
                onClick = onScanNow,
                shape = RoundedCornerShape(16.dp),
                color = if (monitorOn) EmeraldSuccessContainer.copy(alpha = 0.7f) else AmberGoldContainer.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, (if (monitorOn) EmeraldSuccess else AmberGold).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PulsingLiveDot(if (monitorOn) EmeraldSuccess else AmberGold, 9.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (monitorOn) "24/7 Channel Monitor Watching" else "Monitor Paused",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (monitorOn) EmeraldSuccess else AmberGold
                        )
                        Text(
                            text = if (pendingAudits.isEmpty())
                                "All clear Sir! Tap to run a fresh check anytime."
                            else
                                "${pendingAudits.size} issue(s) spotted — tap to scan or open Audit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                    }
                    StatusPill(
                        text = if (isMonitoring) "SCANNING" else "SCAN NOW",
                        tint = if (monitorOn) EmeraldSuccess else AmberGold,
                        container = Color.Black.copy(alpha = 0.28f)
                    )
                }
            }
        }

        // Direct 1-Tap Connect Cards for YouTube, TikTok & Instagram (front & center on open!)
        item {
            DirectConnectAppsCard(
                accounts = accounts,
                youTubeBusy = youTubeAuthBusy,
                youTubeError = youTubeAuthError,
                onConnectYouTube = onConnectYouTube,
                onConnectTikTok = onConnectTikTok,
                onConnectInstagram = onConnectInstagram
            )
        }

        // Real Recent YouTube Uploads Preview (shown immediately after connecting YouTube)
        val liveYt = (liveStatsState as? AiTaskState.Success)?.data
        if (liveYt != null && liveYt.recentVideos.isNotEmpty()) {
            item {
                StudioCard(borderColor = EmeraldSuccess.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader("Recent YouTube Uploads", "${liveYt.title} • ${liveYt.videoCount} total videos")
                        StatusPill("LIVE", EmeraldSuccess, EmeraldSuccessContainer)
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        liveYt.recentVideos.take(5).forEach { v ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SlateElevated,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = v.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "${VideoHelper.formatCount(v.viewCount)} views • ${VideoHelper.formatCount(v.likeCount)} likes • ${v.tagCount} tags",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (v.tagCount < 5) AmberGold else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Brand Workspace Switcher
        if (workspaces.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    workspaces.forEach { ws ->
                        val active = ws.id == profile?.activeWorkspaceId
                        FilterChip(
                            selected = active,
                            onClick = { onSwitchWorkspace(ws.id) },
                            label = { Text(ws.name, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCrimsonContainer,
                                selectedLabelColor = ElectricCrimson
                            )
                        )
                    }
                }
            }
        }

        // KPI Strip (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile("Audience", VideoHelper.formatCount(totalSubs), ElectricCrimson, Icons.Rounded.Group, Modifier.weight(1f))
                    KpiTile("Total Views", VideoHelper.formatCount(totalViews), CyanSignal, Icons.Rounded.Visibility, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile("Streak", "${profile?.streakDays ?: 0}d", AmberGold, Icons.Rounded.LocalFireDepartment, Modifier.weight(1f))
                    KpiTile("Queued", posts.count { it.status == "SCHEDULED" }.toString(), EmeraldSuccess, Icons.Rounded.CalendarMonth, Modifier.weight(1f))
                }
            }
        }

        // Pending AI Fixes Alert Card
        if (pendingAudits.isNotEmpty()) {
            val top = pendingAudits.first()
            item {
                StudioCard(
                    containerColor = ElectricCrimsonContainer.copy(alpha = 0.45f),
                    borderColor = ElectricCrimson.copy(alpha = 0.45f),
                    onClick = { onNavigateToChat(true) },
                    modifier = Modifier.testTag("pending_fixes_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = "Pending fix", tint = AmberGold, modifier = Modifier.size(20.dp))
                            Text("${pendingAudits.size} AI Fix Alert(s)", style = MaterialTheme.typography.titleSmall, color = AmberGold)
                        }
                        SeverityPill(top.severity)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(top.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(3.dp))
                    Text(top.issueMessage, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Review & Apply Fix", style = MaterialTheme.typography.labelLarge, color = ElectricCrimson)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = ElectricCrimson, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            SectionHeader("Quick Studio Actions")
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onNavigateToChat(false) },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_ask_ai_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ask AI Manager", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onNavigateToStudio,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_studio_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SlateElevated),
                    border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = CyanSignal, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Studio", color = CyanSignal, maxLines = 1)
                }
            }
        }

        // Connected Platforms Strip
        item {
            SectionHeader(
                title = "Connected Platforms",
                subtitle = "Real-time API & Sharesheet studio hubs",
                trailing = {
                    TextButton(onClick = onNavigateToAccounts) {
                        Text("Manage", color = CyanSignal)
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accounts.forEach { acc ->
                    StudioCard(onClick = onNavigateToAccounts, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                PlatformBadge(acc.platform)
                                Column {
                                    Text(
                                        text = acc.handle.ifBlank { "Add @handle" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (acc.handle.isBlank()) AmberGold else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Peak: ${acc.bestWindow}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${VideoHelper.formatCount(acc.subscribers)} subs",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StatusPill(
                                    text = if (acc.syncMode == "LIVE_API") "LIVE API" else "PLANNER",
                                    tint = if (acc.syncMode == "LIVE_API") EmeraldSuccess else CyanSignal,
                                    container = if (acc.syncMode == "LIVE_API") EmeraldSuccessContainer else CyanSignalContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Best-Time-to-Post Weekly Heatmap
        item {
            StudioCard {
                SectionHeader("Best-Time-to-Post Heatmap", "Peak audience velocity by day & evening slot")
                Spacer(Modifier.height(12.dp))
                val days = listOf("M", "T", "W", "T", "F", "S", "S")
                val slots = listOf("12PM", "4PM", "7PM", "10PM")
                // Deterministic engagement pattern peaking Fri–Sun 7–10PM
                val heat = listOf(
                    listOf(0.35f, 0.45f, 0.72f, 0.68f),
                    listOf(0.30f, 0.42f, 0.68f, 0.74f),
                    listOf(0.40f, 0.55f, 0.80f, 0.82f),
                    listOf(0.38f, 0.50f, 0.76f, 0.78f),
                    listOf(0.48f, 0.64f, 0.92f, 0.96f),
                    listOf(0.62f, 0.74f, 0.98f, 0.90f),
                    listOf(0.58f, 0.70f, 0.94f, 0.88f)
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                ) {
                    val cols = days.size
                    val rows = slots.size
                    val gap = 6.dp.toPx()
                    val cellW = (size.width - gap * (cols - 1)) / cols
                    val cellH = (size.height - gap * (rows - 1)) / rows
                    for (c in 0 until cols) {
                        for (r in 0 until rows) {
                            val intensity = heat[c][r]
                            val color = when {
                                intensity >= 0.9f -> ElectricCrimson
                                intensity >= 0.75f -> CyanSignal.copy(alpha = 0.85f)
                                intensity >= 0.5f -> CyanSignal.copy(alpha = 0.42f)
                                else -> Color(0xFF1F2536)
                            }
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(c * (cellW + gap), r * (cellH + gap)),
                                size = Size(cellW, cellH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    days.forEach { d ->
                        Text(d, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Peak Slot: Fri–Sun 7:00 PM – 10:00 PM (Crimson = Highest CTR velocity)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Upcoming Queue Preview
        item {
            SectionHeader(
                title = "Upcoming Upload Queue",
                trailing = {
                    TextButton(onClick = onNavigateToQueue) {
                        Text("See All", color = CyanSignal)
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            if (upcomingPosts.isEmpty()) {
                StudioCard {
                    Text("No videos scheduled yet", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Send a video directly in AI Manager chat or generate an SEO Launch Pack in Studio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    upcomingPosts.forEach { post ->
                        StudioCard(onClick = onNavigateToQueue, contentPadding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlatformBadge(post.platform)
                                StatusPill(
                                    text = post.scheduledLabel.ifBlank { post.status },
                                    tint = if (post.status == "SCHEDULED") CyanSignal else AmberGold,
                                    container = if (post.status == "SCHEDULED") CyanSignalContainer else AmberGoldContainer
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(post.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (post.tags.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${post.tags.size} SEO tags • Checklist ${post.checklistScore}/100",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
