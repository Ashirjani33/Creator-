package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LocalStudioPrefs
import com.example.model.AiTaskState
import com.example.model.AssistantLanguage
import com.example.model.AutonomyMode
import com.example.model.BrandWorkspace
import com.example.model.CreatorProfile
import com.example.model.SocialAccount
import com.example.model.YouTubeLiveStats
import com.example.ui.components.PlatformBadge
import com.example.ui.components.ScoreBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.CyanSignalContainer
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.theme.TextSecondary
import com.example.util.VideoHelper

import com.example.ui.components.DirectConnectAppsCard

@Composable
fun AccountsScreen(
    profile: CreatorProfile?,
    workspaces: List<BrandWorkspace>,
    accounts: List<SocialAccount>,
    localPrefs: LocalStudioPrefs,
    liveStatsState: AiTaskState<YouTubeLiveStats>,
    youTubeAuthBusy: Boolean,
    youTubeAuthError: String?,
    userEmail: String?,
    onConnectYouTube: () -> Unit,
    onConnectTikTok: () -> Unit,
    onConnectInstagram: () -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onUpdateLanguage: (AssistantLanguage) -> Unit,
    onUpdateAutonomy: (AutonomyMode) -> Unit,
    onToggleMonitor: (Boolean) -> Unit,
    onUpdateStudioDetails: (String, String, Long, Long, Long) -> Unit,
    onCreateWorkspace: (String, String, String, String) -> Unit,
    onSwitchWorkspace: (String) -> Unit,
    onSaveAccount: (SocialAccount) -> Unit,
    onSyncYouTube: (String, String) -> Unit,
    onSaveOAuthUrl: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var geminiKey by remember { mutableStateOf(localPrefs.geminiApiKey) }
    var ytKey by remember { mutableStateOf(localPrefs.youtubeApiKey) }
    var ytHandle by remember { mutableStateOf(localPrefs.youtubeHandleOrId) }
    var oauthUrl by remember { mutableStateOf(localPrefs.oauthServerUrl) }
    var showAdvancedYtKey by remember { mutableStateOf(false) }
    var showWorkspaceDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<SocialAccount?>(null) }

    var channelName by remember(profile?.channelName) { mutableStateOf(profile?.channelName.orEmpty()) }
    var niche by remember(profile?.niche) { mutableStateOf(profile?.niche.orEmpty()) }
    var watchHours by remember(profile?.watchHours) { mutableStateOf((profile?.watchHours ?: 0L).toString()) }
    var shortsViews by remember(profile?.shortsViews90d) { mutableStateOf((profile?.shortsViews90d ?: 0L).toString()) }
    var streakDays by remember(profile?.streakDays) { mutableStateOf((profile?.streakDays ?: 0L).toString()) }

    LaunchedEffect(localPrefs.geminiApiKey, localPrefs.youtubeApiKey, localPrefs.youtubeHandleOrId) {
        if (geminiKey.isBlank() && localPrefs.geminiApiKey.isNotBlank()) geminiKey = localPrefs.geminiApiKey
        if (ytKey.isBlank() && localPrefs.youtubeApiKey.isNotBlank()) ytKey = localPrefs.youtubeApiKey
        if (ytHandle.isBlank() && localPrefs.youtubeHandleOrId.isNotBlank()) ytHandle = localPrefs.youtubeHandleOrId
    }

    val ytAccount = accounts.firstOrNull { it.platform == "YOUTUBE" }
    val currentSubs = ytAccount?.subscribers ?: 0L
    val currentWatch = profile?.watchHours ?: 0L
    val currentShorts = profile?.shortsViews90d ?: 0L

    val lang = AssistantLanguage.fromRaw(profile?.language ?: "HINGLISH")
    val autonomy = AutonomyMode.fromRaw(profile?.autonomyMode ?: "ASK_FIRST")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("accounts_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // AI Autonomy, Language & 24/7 Monitor Controls
        item {
            StudioCard {
                SectionHeader("AI Manager Brain", "Built-in Free Gemini • No Gemini API Key Required")
                Spacer(Modifier.height(10.dp))
                Text("Assistant Language", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = lang == AssistantLanguage.HINGLISH,
                        onClick = { onUpdateLanguage(AssistantLanguage.HINGLISH) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Roman Urdu") }
                    SegmentedButton(
                        selected = lang == AssistantLanguage.ENGLISH,
                        onClick = { onUpdateLanguage(AssistantLanguage.ENGLISH) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("English") }
                }

                Spacer(Modifier.height(12.dp))
                Text("Action Autonomy Mode", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = autonomy == AutonomyMode.ASK_FIRST,
                        onClick = { onUpdateAutonomy(AutonomyMode.ASK_FIRST) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Ask First") }
                    SegmentedButton(
                        selected = autonomy == AutonomyMode.AUTO_PILOT,
                        onClick = { onUpdateAutonomy(AutonomyMode.AUTO_PILOT) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Auto-Pilot") }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("24/7 Proactive Channel Monitor", style = MaterialTheme.typography.titleSmall)
                        Text("Flags missing tags, gaps & weak SEO automatically", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = profile?.monitorEnabled ?: true,
                        onCheckedChange = onToggleMonitor
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Optional Free Gemini API Key", style = MaterialTheme.typography.titleSmall)
                    StatusPill(
                        text = if (localPrefs.geminiApiKey.isNotBlank()) "CUSTOM KEY ON" else "BUILT-IN AI",
                        tint = if (localPrefs.geminiApiKey.isNotBlank()) EmeraldSuccess else CyanSignal,
                        container = if (localPrefs.geminiApiKey.isNotBlank()) EmeraldSuccessContainer else CyanSignalContainer
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Default mode works free with zero key inside AI Studio preview. Paste your free Google AI Studio Gemini API key below to run directly on sideloaded APKs too (stored strictly on-device, never uploaded).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = geminiKey,
                    onValueChange = { geminiKey = it },
                    label = { Text("Free Gemini API Key (Optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSaveGeminiApiKey(geminiKey) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_gemini_key_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
                    ) { Text("Save Key") }
                    if (localPrefs.geminiApiKey.isNotBlank() || geminiKey.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                geminiKey = ""
                                onSaveGeminiApiKey("")
                            },
                            modifier = Modifier.height(48.dp).testTag("clear_gemini_key_button")
                        ) { Text("Use Built-In") }
                    }
                }
            }
        }

        // Direct 1-Tap Connect Apps (YouTube OAuth2, TikTok, Instagram)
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

        // Live Synced YouTube Details Preview (shown whenever synced)
        if (liveStatsState is AiTaskState.Success) {
            val s = liveStatsState.data
            item {
                StudioCard(borderColor = EmeraldSuccess.copy(alpha = 0.45f)) {
                    StatusPill("LIVE SYNCED: ${s.title}", EmeraldSuccess, EmeraldSuccessContainer)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Subs: ${VideoHelper.formatCount(s.subscribers)} • Views: ${VideoHelper.formatCount(s.totalViews)} • Videos: ${s.videoCount}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (s.recentVideos.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Recent Uploads Loaded:", style = MaterialTheme.typography.labelSmall, color = CyanSignal)
                        s.recentVideos.take(6).forEach { v ->
                            Text(
                                "• ${v.title} (${VideoHelper.formatCount(v.viewCount)} views, ${v.tagCount} tags)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Collapsed Advanced Optional Manual YouTube API Key Fallback
        item {
            StudioCard(borderColor = CyanSignal.copy(alpha = 0.25f)) {
                TextButton(
                    onClick = { showAdvancedYtKey = !showAdvancedYtKey },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = CyanSignal, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Advanced: Manual YouTube API Key (Optional)",
                        color = CyanSignal,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showAdvancedYtKey) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = CyanSignal
                    )
                }
                if (showAdvancedYtKey) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.yt_key_privacy_note), style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = ytKey,
                        onValueChange = { ytKey = it },
                        label = { Text("YouTube Data API v3 Key (Optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("yt_api_key_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ytHandle,
                        onValueChange = { ytHandle = it },
                        label = { Text("@handle or Channel ID (UC...)") },
                        modifier = Modifier.fillMaxWidth().testTag("yt_handle_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onSyncYouTube(ytKey, ytHandle) },
                        enabled = liveStatsState !is AiTaskState.Loading,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sync_youtube_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
                    ) {
                        if (liveStatsState is AiTaskState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Syncing Live Stats...")
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sync with Manual Key")
                        }
                    }
                    if (liveStatsState is AiTaskState.Error) {
                        Spacer(Modifier.height(8.dp))
                        Text(liveStatsState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Cross-Platform Hub Editor
        item {
            SectionHeader("Cross-Platform Account Hub", "YouTube, TikTok & Instagram studio planning")
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accounts.forEach { acc ->
                    StudioCard(onClick = { editingAccount = acc }, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlatformBadge(acc.platform)
                            StatusPill(
                                text = if (acc.syncMode == "LIVE_API") "LIVE API" else "PLANNER + SHARE",
                                tint = if (acc.syncMode == "LIVE_API") EmeraldSuccess else CyanSignal,
                                container = if (acc.syncMode == "LIVE_API") EmeraldSuccessContainer else CyanSignalContainer
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(acc.handle.ifBlank { "Tap to add @handle" }, style = MaterialTheme.typography.titleSmall, color = if (acc.handle.isBlank()) AmberGold else MaterialTheme.colorScheme.onSurface)
                        Text("Window: ${acc.bestWindow} • ${acc.bioNote.ifBlank { "No bio note yet" }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        // Multi-Channel Brand Workspaces
        item {
            StudioCard {
                SectionHeader(
                    title = "Brand Workspaces",
                    subtitle = "Switch channels or client niches",
                    trailing = {
                        OutlinedButton(onClick = { showWorkspaceDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    workspaces.forEach { ws ->
                        FilterChip(
                            selected = ws.id == profile?.activeWorkspaceId,
                            onClick = { onSwitchWorkspace(ws.id) },
                            label = { Text(ws.name, maxLines = 1) }
                        )
                    }
                }
            }
        }

        // YouTube Partner Program Monetization Tracker
        item {
            val subsPct = ((currentSubs.toFloat() / 1000f) * 100f).toInt().coerceIn(0, 100)
            val watchPct = ((currentWatch.toFloat() / 4000f) * 100f).toInt().coerceIn(0, 100)
            val shortsPct = ((currentShorts.toFloat() / 10_000_000f) * 100f).toInt().coerceIn(0, 100)
            StudioCard {
                SectionHeader("Monetization Tracker (YPP)", "Track 1K subs + 4K watch hrs or 10M Shorts views")
                Spacer(Modifier.height(10.dp))
                ScoreBar("Subscribers (${VideoHelper.formatCount(currentSubs)} / 1K)", subsPct, ElectricCrimson)
                Spacer(Modifier.height(8.dp))
                ScoreBar("Watch Hours ($currentWatch / 4,000)", watchPct, CyanSignal)
                Spacer(Modifier.height(8.dp))
                ScoreBar("90-Day Shorts Views (${VideoHelper.formatCount(currentShorts)} / 10M)", shortsPct, EmeraldSuccess)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = channelName, onValueChange = { channelName = it }, label = { Text("Studio Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = niche, onValueChange = { niche = it }, label = { Text("Channel Niche") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = watchHours, onValueChange = { watchHours = it }, label = { Text("Watch Hrs") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = streakDays, onValueChange = { streakDays = it }, label = { Text("Streak Days") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = shortsViews, onValueChange = { shortsViews = it }, label = { Text("Shorts Views (90d)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onUpdateStudioDetails(
                            channelName,
                            niche,
                            watchHours.toLongOrNull() ?: 0L,
                            shortsViews.toLongOrNull() ?: 0L,
                            streakDays.toLongOrNull() ?: 0L
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Save Studio & Progress") }
            }
        }

        // Official OAuth2 Backend Ready Slot
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Text("OAuth2 Auto-Upload Backend (Optional)", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Connect a verified YouTube OAuth2 / TikTok Content Posting API / Instagram Graph API server URL later for silent background uploads.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = oauthUrl, onValueChange = { oauthUrl = it }, label = { Text("https://your-oauth-server.example") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onSaveOAuthUrl(oauthUrl) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Save Endpoint Locally") }
            }
        }

        // Sign Out
        item {
            StudioCard {
                Text("Signed in as: ${userEmail ?: "Google Account"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showWorkspaceDialog) {
        var wsName by remember { mutableStateOf("") }
        var wsNiche by remember { mutableStateOf("") }
        var wsVoice by remember { mutableStateOf("Energetic Hinglish pro creator") }
        AlertDialog(
            onDismissRequest = { showWorkspaceDialog = false },
            title = { Text("New Brand Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wsName, onValueChange = { wsName = it }, label = { Text("Channel Name (e.g. Shorts Channel)") })
                    OutlinedTextField(value = wsNiche, onValueChange = { wsNiche = it }, label = { Text("Niche") })
                    OutlinedTextField(value = wsVoice, onValueChange = { wsVoice = it }, label = { Text("Brand Voice Rules") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateWorkspace(wsName, wsNiche, wsVoice, "YOUTUBE")
                    showWorkspaceDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showWorkspaceDialog = false }) { Text("Cancel") } }
        )
    }

    editingAccount?.let { acc ->
        var handle by remember(acc.id) { mutableStateOf(acc.handle) }
        var displayName by remember(acc.id) { mutableStateOf(acc.displayName) }
        var bestWindow by remember(acc.id) { mutableStateOf(acc.bestWindow) }
        var bioNote by remember(acc.id) { mutableStateOf(acc.bioNote) }
        var autoPost by remember(acc.id) { mutableStateOf(acc.autoPostEnabled) }
        AlertDialog(
            onDismissRequest = { editingAccount = null },
            title = { Text("Edit ${acc.platform} Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("@handle") })
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") })
                    OutlinedTextField(value = bestWindow, onValueChange = { bestWindow = it }, label = { Text("Best Posting Window") })
                    OutlinedTextField(value = bioNote, onValueChange = { bioNote = it }, label = { Text("Bio Notes / Hook") }, maxLines = 3)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto-post ready toggle", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = autoPost, onCheckedChange = { autoPost = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveAccount(
                        acc.copy(
                            handle = handle,
                            displayName = displayName,
                            bestWindow = bestWindow,
                            bioNote = bioNote,
                            autoPostEnabled = autoPost
                        )
                    )
                    editingAccount = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingAccount = null }) { Text("Cancel") } }
        )
    }
}
