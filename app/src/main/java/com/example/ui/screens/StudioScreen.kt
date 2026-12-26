package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AbComparisonResult
import com.example.model.AiTaskState
import com.example.model.NicheIdea
import com.example.model.ScheduledPost
import com.example.model.SelectedVideo
import com.example.model.SeoLaunchPack
import com.example.model.VideoScorecard
import com.example.model.ViralScript
import com.example.ui.components.PlatformBadge
import com.example.ui.components.ScoreBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShimmerBox
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.CyanSignalContainer
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.ElectricCrimsonContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextSecondary
import com.example.util.ShareHelper
import com.example.util.VideoHelper

@Composable
fun StudioScreen(
    studioVideo: SelectedVideo?,
    scorecardState: AiTaskState<VideoScorecard>,
    seoPackState: AiTaskState<SeoLaunchPack>,
    thumbnailState: AiTaskState<Bitmap>,
    scriptState: AiTaskState<ViralScript>,
    abState: AiTaskState<AbComparisonResult>,
    commentRepliesState: AiTaskState<List<String>>,
    ideasState: AiTaskState<List<NicheIdea>>,
    onPickVideo: (android.net.Uri) -> Unit,
    onAnalyzeVideo: (String) -> Unit,
    onGenerateSeoPack: (String) -> Unit,
    onGenerateThumbnail: (String) -> Unit,
    onGenerateScript: (String, Boolean) -> Unit,
    onCompareAb: (String, String) -> Unit,
    onGenerateReplies: (String) -> Unit,
    onLoadIdeas: () -> Unit,
    onScheduleFromPack: (ScheduledPost) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Launch Pack", "Video Score", "Thumbnail", "Script", "Growth Lab")

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickVideo(uri) }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_studio_banner)
    } else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("studio_screen")
    ) {
        // Studio Hero Strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(18.dp))
        ) {
            AsyncImage(
                model = R.drawable.img_studio_banner,
                contentDescription = "AI Studio banner",
                placeholder = previewPainter,
                error = previewPainter,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(ObsidianVoid.copy(alpha = 0.9f), ObsidianVoid.copy(alpha = 0.35f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 16.dp)
            ) {
                Text("AI Production Studio", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text("SEO Packs • 16:9 Thumbnails • Scripts • A/B Lab", style = MaterialTheme.typography.bodySmall, color = CyanSignal)
            }
        }

        ScrollableTabRow(
            selectedTabIndex = activeTab,
            edgePadding = 16.dp,
            containerColor = ObsidianVoid,
            contentColor = ElectricCrimson
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    text = { Text(label, maxLines = 1) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (activeTab) {
                0 -> item {
                    LaunchPackTab(
                        state = seoPackState,
                        onGenerate = onGenerateSeoPack,
                        onCopy = { l, t -> ShareHelper.copyToClipboard(context, l, t) },
                        onSchedule = onScheduleFromPack,
                        onSendToThumbnail = { prompt ->
                            onGenerateThumbnail(prompt)
                            activeTab = 2
                        }
                    )
                }

                1 -> item {
                    VideoScorecardTab(
                        video = studioVideo,
                        state = scorecardState,
                        onPickVideo = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onAnalyze = onAnalyzeVideo,
                        onSchedule = onScheduleFromPack
                    )
                }

                2 -> item {
                    ThumbnailGeneratorTab(
                        state = thumbnailState,
                        onGenerate = onGenerateThumbnail
                    )
                }

                3 -> item {
                    ScriptWriterTab(
                        state = scriptState,
                        onGenerate = onGenerateScript,
                        onCopy = { l, t -> ShareHelper.copyToClipboard(context, l, t) }
                    )
                }

                4 -> item {
                    GrowthLabTab(
                        abState = abState,
                        commentRepliesState = commentRepliesState,
                        ideasState = ideasState,
                        onCompareAb = onCompareAb,
                        onGenerateReplies = onGenerateReplies,
                        onLoadIdeas = onLoadIdeas,
                        onCopy = { l, t -> ShareHelper.copyToClipboard(context, l, t) }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LaunchPackTab(
    state: AiTaskState<SeoLaunchPack>,
    onGenerate: (String) -> Unit,
    onCopy: (String, String) -> Unit,
    onSchedule: (ScheduledPost) -> Unit,
    onSendToThumbnail: (String) -> Unit
) {
    var topic by remember { mutableStateOf("") }
    var selectedTitleIdx by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard {
            SectionHeader("Cross-Platform SEO Launch Pack", "Titles, description, 15 tags, TikTok & IG captions")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("Video topic (e.g. Budget Gaming Phone Test)") },
                modifier = Modifier.fillMaxWidth().testTag("seo_topic_input"),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onGenerate(topic) },
                enabled = state !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_seo_pack_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate Launch Pack")
            }
        }

        when (state) {
            is AiTaskState.Loading -> ShimmerBox(Modifier.fillMaxWidth().height(180.dp))
            is AiTaskState.Error -> ErrorCard(state.message)
            is AiTaskState.Success -> {
                val pack = state.data
                StudioCard {
                    Text("Select High-CTR YouTube Title", style = MaterialTheme.typography.titleSmall, color = CyanSignal)
                    Spacer(Modifier.height(8.dp))
                    pack.titles.forEachIndexed { idx, title ->
                        Surface(
                            onClick = { selectedTitleIdx = idx },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selectedTitleIdx == idx) ElectricCrimsonContainer else SlateElevated,
                            border = BorderStroke(1.dp, if (selectedTitleIdx == idx) ElectricCrimson else SlateBorder),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                if (selectedTitleIdx == idx) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = ElectricCrimson, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("SEO Description", style = MaterialTheme.typography.titleSmall, color = CyanSignal)
                    Spacer(Modifier.height(4.dp))
                    Text(pack.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text("Tags (${pack.tags.size})", style = MaterialTheme.typography.titleSmall, color = CyanSignal)
                    Spacer(Modifier.height(4.dp))
                    Text(pack.tags.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = TextSecondary)

                    Spacer(Modifier.height(10.dp))
                    Text("TikTok Caption", style = MaterialTheme.typography.titleSmall, color = CyanSignal)
                    Text(pack.tiktokCaption, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text("Instagram Reels Caption", style = MaterialTheme.typography.titleSmall, color = CyanSignal)
                    Text(pack.instagramCaption, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    StatusPill("Best Window: ${pack.bestWindow}", EmeraldSuccess, EmeraldSuccessContainer)

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val chosen = pack.titles.getOrElse(selectedTitleIdx) { pack.titles.firstOrNull().orEmpty() }
                                onCopy("SEO Pack", "$chosen\n\n${pack.description}\n\n${pack.tags.joinToString(", ")}")
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = {
                                val chosen = pack.titles.getOrElse(selectedTitleIdx) { "Scheduled Video" }
                                val (ms, lbl) = VideoHelper.parseScheduleTime(pack.bestWindow)
                                onSchedule(
                                    ScheduledPost(
                                        platform = "ALL",
                                        title = chosen,
                                        description = pack.description,
                                        tags = pack.tags,
                                        tiktokCaption = pack.tiktokCaption,
                                        instagramCaption = pack.instagramCaption,
                                        thumbnailPrompt = pack.thumbnailPrompt,
                                        status = "SCHEDULED",
                                        scheduledAtEpochMs = ms,
                                        scheduledLabel = lbl,
                                        reminderEnabled = true
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color(0xFF002112))
                        ) {
                            Icon(Icons.Rounded.ScheduleSend, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Schedule", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (pack.thumbnailPrompt.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onSendToThumbnail(pack.thumbnailPrompt) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate 16:9 Thumbnail From Prompt")
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun VideoScorecardTab(
    video: SelectedVideo?,
    state: AiTaskState<VideoScorecard>,
    onPickVideo: () -> Unit,
    onAnalyze: (String) -> Unit,
    onSchedule: (ScheduledPost) -> Unit
) {
    var notes by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard {
            SectionHeader("Multimodal Video Scorecard", "Frame + duration + hook + SEO scoring (0–100)")
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onPickVideo,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("studio_pick_video_button")
            ) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = ElectricCrimson)
                Spacer(Modifier.width(8.dp))
                Text(video?.displayName ?: "Pick Video (Zero-Permission)")
            }
            if (video != null) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (video.thumbnailBitmap != null) {
                        Image(
                            bitmap = video.thumbnailBitmap.asImageBitmap(),
                            contentDescription = "Selected video preview frame",
                            modifier = Modifier.size(width = 110.dp, height = 64.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Column {
                        Text(video.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text("Duration: ${VideoHelper.formatDuration(video.durationMs)}", style = MaterialTheme.typography.bodySmall, color = CyanSignal)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Extra context (optional)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onAnalyze(notes) },
                enabled = state !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("analyze_video_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
            ) {
                Text("Analyze Video Now")
            }
        }

        when (state) {
            is AiTaskState.Loading -> ShimmerBox(Modifier.fillMaxWidth().height(200.dp))
            is AiTaskState.Error -> ErrorCard(state.message)
            is AiTaskState.Success -> {
                val c = state.data
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Overall Viral Score", style = MaterialTheme.typography.titleMedium)
                        StatusPill("${c.overallScore}/100", EmeraldSuccess, EmeraldSuccessContainer)
                    }
                    Spacer(Modifier.height(10.dp))
                    ScoreBar("Hook Power", c.hookPower, ElectricCrimson)
                    Spacer(Modifier.height(8.dp))
                    ScoreBar("Visual Framing", c.visualFraming, CyanSignal)
                    Spacer(Modifier.height(8.dp))
                    ScoreBar("SEO Potential", c.seoPotential, EmeraldSuccess)
                    Spacer(Modifier.height(10.dp))
                    StatusPill("Best Fit: ${c.bestPlatformFit}", CyanSignal, CyanSignalContainer)
                    Spacer(Modifier.height(10.dp))
                    Text("3 Strengths", style = MaterialTheme.typography.titleSmall, color = EmeraldSuccess)
                    c.strengths.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
                    Spacer(Modifier.height(8.dp))
                    Text("3 Improvements", style = MaterialTheme.typography.titleSmall, color = AmberGold)
                    c.improvements.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val (ms, lbl) = VideoHelper.parseScheduleTime("Tonight 9:00 PM")
                            onSchedule(
                                ScheduledPost(
                                    platform = "YOUTUBE",
                                    title = c.recommendedTitle.ifBlank { video?.displayName ?: "Scored Video" },
                                    description = c.recommendedDescription,
                                    tags = c.recommendedTags,
                                    tiktokCaption = c.tiktokCaption,
                                    instagramCaption = c.instagramCaption,
                                    thumbnailPrompt = c.thumbnailPrompt,
                                    status = "SCHEDULED",
                                    scheduledAtEpochMs = ms,
                                    scheduledLabel = lbl,
                                    videoUri = video?.uriString.orEmpty(),
                                    videoDurationMs = video?.durationMs ?: 0L,
                                    reminderEnabled = true
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color(0xFF002112))
                    ) {
                        Text("Save & Schedule With This SEO", fontWeight = FontWeight.Bold)
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun ThumbnailGeneratorTab(
    state: AiTaskState<Bitmap>,
    onGenerate: (String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard {
            SectionHeader("16:9 AI Thumbnail Generator", "Powered by Gemini Nano Banana 2.1 (up to 60s)")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe your thumbnail scene & lighting") },
                modifier = Modifier.fillMaxWidth().testTag("thumbnail_prompt_input"),
                minLines = 2,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onGenerate(prompt) },
                enabled = state !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_thumbnail_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate 16:9 Thumbnail")
            }
        }

        when (state) {
            is AiTaskState.Loading -> {
                StudioCard {
                    ShimmerBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyanSignal)
                        Text("Synthesizing 16:9 thumbnail (30–60s)...", style = MaterialTheme.typography.bodySmall, color = CyanSignal)
                    }
                }
            }
            is AiTaskState.Success -> {
                StudioCard {
                    Image(
                        bitmap = state.data.asImageBitmap(),
                        contentDescription = "Generated 16:9 YouTube Thumbnail",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.height(8.dp))
                    StatusPill("16:9 Ready • Real Gemini Output", EmeraldSuccess, EmeraldSuccessContainer)
                }
            }
            is AiTaskState.Error -> ErrorCard(state.message)
            else -> {
                StudioCard {
                    Text(
                        "Enter a vivid visual description (subject, emotion, lighting, contrast) and tap Generate. Real errors are surfaced transparently if quota/billing is unavailable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ScriptWriterTab(
    state: AiTaskState<ViralScript>,
    onGenerate: (String, Boolean) -> Unit,
    onCopy: (String, String) -> Unit
) {
    var topic by remember { mutableStateOf("") }
    var shortForm by remember { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudioCard {
            SectionHeader("AI Viral Script & Hook Writer", "3-second scroll-stoppers + B-roll cues")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("Video topic") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (shortForm) "60s Shorts / Reels / TikTok" else "Long-Form YouTube Outline", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = shortForm, onCheckedChange = { shortForm = it })
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onGenerate(topic, shortForm) },
                enabled = state !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
            ) {
                Text("Generate Viral Script")
            }
        }

        when (state) {
            is AiTaskState.Loading -> ShimmerBox(Modifier.fillMaxWidth().height(180.dp))
            is AiTaskState.Error -> ErrorCard(state.message)
            is AiTaskState.Success -> {
                val s = state.data
                StudioCard {
                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                    StatusPill(s.format, CyanSignal, CyanSignalContainer, Modifier.padding(vertical = 6.dp))
                    Text("3-Second Hook", style = MaterialTheme.typography.titleSmall, color = ElectricCrimson)
                    Text(s.hook3s, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Script Beats", style = MaterialTheme.typography.titleSmall, color = CyanSignal)
                    s.sections.forEachIndexed { idx, line ->
                        Text("${idx + 1}. $line", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Visual B-Roll Cues", style = MaterialTheme.typography.titleSmall, color = AmberGold)
                    s.bRollCues.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
                    Spacer(Modifier.height(8.dp))
                    Text("Closing CTA: ${s.ctaLine}", style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            onCopy("Viral Script", "${s.title}\nHOOK: ${s.hook3s}\n\n${s.sections.joinToString("\n")}\n\nCTA: ${s.ctaLine}")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Copy Full Script") }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun GrowthLabTab(
    abState: AiTaskState<AbComparisonResult>,
    commentRepliesState: AiTaskState<List<String>>,
    ideasState: AiTaskState<List<NicheIdea>>,
    onCompareAb: (String, String) -> Unit,
    onGenerateReplies: (String) -> Unit,
    onLoadIdeas: () -> Unit,
    onCopy: (String, String) -> Unit
) {
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var viewerComment by remember { mutableStateOf("") }
    var checkTitle by remember { mutableStateOf("") }
    var checkTags by remember { mutableStateOf("") }
    var aiDisclosure by remember { mutableStateOf(false) }
    var endScreenCta by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. A/B Title Comparator
        StudioCard {
            SectionHeader("A/B Title & Thumbnail Comparator", "Predict higher CTR before publishing")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A title/concept") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B title/concept") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onCompareAb(optA, optB) },
                enabled = abState !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanSignal, contentColor = Color(0xFF001F27))
            ) { Text("Compare CTR Winner", fontWeight = FontWeight.Bold) }
            when (abState) {
                is AiTaskState.Loading -> ShimmerBox(Modifier.padding(top = 8.dp).fillMaxWidth().height(72.dp))
                is AiTaskState.Error -> ErrorCard(abState.message)
                is AiTaskState.Success -> {
                    val r = abState.data
                    Spacer(Modifier.height(8.dp))
                    Text("Winner: Option ${r.winner} (A: ${r.scoreA} vs B: ${r.scoreB})", style = MaterialTheme.typography.titleSmall, color = EmeraldSuccess)
                    Text(r.reasoning, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Upgraded Idea: ${r.improvedTitle}", style = MaterialTheme.typography.bodySmall, color = CyanSignal)
                }
                else -> Unit
            }
        }

        // 2. Smart Comment Reply Assistant
        StudioCard {
            SectionHeader("Smart Comment Reply Assistant", "Boost engagement with Hinglish/English replies")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = viewerComment, onValueChange = { viewerComment = it }, label = { Text("Paste viewer comment") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onGenerateReplies(viewerComment) },
                enabled = commentRepliesState !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Draft 3 Replies") }
            when (commentRepliesState) {
                is AiTaskState.Loading -> ShimmerBox(Modifier.padding(top = 8.dp).fillMaxWidth().height(64.dp))
                is AiTaskState.Error -> ErrorCard(commentRepliesState.message)
                is AiTaskState.Success -> {
                    Spacer(Modifier.height(8.dp))
                    commentRepliesState.data.forEach { reply ->
                        Surface(
                            onClick = { onCopy("Reply", reply) },
                            shape = RoundedCornerShape(10.dp),
                            color = SlateElevated,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            Text("$reply  (tap to copy)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
                else -> Unit
            }
        }

        // 3. Trending Niche Idea Radar
        StudioCard {
            SectionHeader("Trending Niche Idea Radar", "Daily AI-generated high-virality concepts")
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onLoadIdeas,
                enabled = ideasState !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
            ) { Text("Scan Trending Ideas") }
            when (ideasState) {
                is AiTaskState.Loading -> ShimmerBox(Modifier.padding(top = 8.dp).fillMaxWidth().height(100.dp))
                is AiTaskState.Error -> ErrorCard(ideasState.message)
                is AiTaskState.Success -> {
                    Spacer(Modifier.height(8.dp))
                    ideasState.data.forEach { idea ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PlatformBadge(idea.platform)
                                    StatusPill("Viral ${idea.viralityScore}", EmeraldSuccess, EmeraldSuccessContainer)
                                    StatusPill(idea.difficulty, AmberGold, Color(0xFF382800))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(idea.title, style = MaterialTheme.typography.titleSmall)
                                Text(idea.angle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        // 4. Hashtag Safety & Copyright Pre-Upload Checklist
        val liveCheck = remember(checkTitle, checkTags, aiDisclosure, endScreenCta) {
            VideoHelper.evaluatePreUploadChecklist(
                title = checkTitle,
                description = "Preview check description for safety audit with clear viewer CTA.",
                tags = checkTags.split(",").map { it.trim() }.filter { it.isNotBlank() },
                hasAiDisclosure = aiDisclosure,
                hasEndScreenCta = endScreenCta
            )
        }
        StudioCard {
            SectionHeader("Hashtag Safety & Copyright Checklist", "Score: ${liveCheck.score}/100")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = checkTitle, onValueChange = { checkTitle = it }, label = { Text("Draft title") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = checkTags, onValueChange = { checkTags = it }, label = { Text("Comma-separated hashtags/tags") }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = aiDisclosure, onCheckedChange = { aiDisclosure = it })
                Text("AI / Sponsor disclosure checked", style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = endScreenCta, onCheckedChange = { endScreenCta = it })
                Text("End-screen / pinned comment CTA ready", style = MaterialTheme.typography.bodySmall)
            }
            liveCheck.warnings.forEach { w ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                    Text(w, style = MaterialTheme.typography.bodySmall, color = AmberGold)
                }
            }
            liveCheck.passed.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(15.dp))
                    Text(p, style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess)
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp)
        )
    }
}
