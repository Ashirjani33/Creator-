package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AssistantLanguage
import com.example.model.AuditItem
import com.example.model.AutonomyMode
import com.example.model.ChatMessage
import com.example.model.CreatorProfile
import com.example.model.SelectedVideo
import com.example.ui.components.PlatformBadge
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
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextSecondary
import com.example.util.VideoHelper
import org.json.JSONObject

@Composable
fun AdvisorChatScreen(
    initialTab: Int,
    profile: CreatorProfile?,
    messages: List<ChatMessage>,
    audits: List<AuditItem>,
    chatBusy: Boolean,
    chatError: String?,
    attachedVideo: SelectedVideo?,
    auditBusy: Boolean,
    onAttachVideo: (android.net.Uri) -> Unit,
    onClearVideo: () -> Unit,
    onSendMessage: (String) -> Unit,
    onApproveAction: (ChatMessage) -> Unit,
    onCancelAction: (ChatMessage) -> Unit,
    onClearChat: () -> Unit,
    onRunAiAudit: () -> Unit,
    onScanLiveMonitor: () -> Unit,
    onApplyAuditFix: (AuditItem) -> Unit,
    onDismissAuditFix: (AuditItem) -> Unit,
    onShareFromAction: (String, String, String, String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var draftMessage by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachVideo(uri)
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                draftMessage = if (draftMessage.isBlank()) spoken else "$draftMessage $spoken"
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Sir, boliye apna command...")
                }
                speechLauncher.launch(intent)
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && selectedTab == 0) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val autonomy = AutonomyMode.fromRaw(profile?.autonomyMode ?: "ASK_FIRST")
    val lang = AssistantLanguage.fromRaw(profile?.language ?: "HINGLISH")
    val pendingAudits = audits.filter { it.status == "PENDING" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("advisor_chat_screen")
    ) {
        // Header + Mode Chips
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Studio Manager", style = MaterialTheme.typography.headlineSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        StatusPill(
                            text = if (autonomy == AutonomyMode.AUTO_PILOT) "AUTO-PILOT" else "ASK FIRST",
                            tint = if (autonomy == AutonomyMode.AUTO_PILOT) EmeraldSuccess else AmberGold,
                            container = if (autonomy == AutonomyMode.AUTO_PILOT) EmeraldSuccessContainer else AmberGoldContainer
                        )
                        StatusPill(
                            text = if (lang == AssistantLanguage.HINGLISH) "HINGLISH" else "ENGLISH",
                            tint = CyanSignal,
                            container = CyanSignalContainer
                        )
                    }
                }
                if (selectedTab == 0) {
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear chat", tint = TextSecondary)
                    }
                } else {
                    IconButton(onClick = onScanLiveMonitor) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Run live monitor scan", tint = CyanSignal)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("AI Chat") }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Audit (${pendingAudits.size})") }
            }
        }

        if (selectedTab == 0) {
            // Quick Prompt Chips
            val quickPrompts = listOf(
                "Analyze my accounts",
                "Run channel audit",
                "Best upload time",
                "Viral video ideas"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEach { prompt ->
                    SuggestionChip(
                        onClick = { onSendMessage(prompt) },
                        label = { Text(prompt, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            // Message Thread
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { msg ->
                    ChatBubble(
                        message = msg,
                        onApprove = { onApproveAction(msg) },
                        onCancel = { onCancelAction(msg) },
                        onSharePost = onShareFromAction
                    )
                }
                if (chatBusy) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyanSignal)
                                Text("Sir, analyzing your studio...", style = MaterialTheme.typography.bodySmall, color = CyanSignal)
                            }
                        }
                    }
                }
                if (chatError != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = chatError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Composer Footer
            Surface(
                color = SlateSurface,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (attachedVideo != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SlateElevated)
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (attachedVideo.thumbnailBitmap != null) {
                                Image(
                                    bitmap = attachedVideo.thumbnailBitmap.asImageBitmap(),
                                    contentDescription = "Video frame preview",
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 44.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(attachedVideo.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    "Duration: ${VideoHelper.formatDuration(attachedVideo.durationMs)} • Ready for multimodal AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanSignal
                                )
                            }
                            IconButton(onClick = onClearVideo) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove video", tint = TextSecondary)
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier.testTag("chat_attach_video_button")
                        ) {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = "Attach video", tint = ElectricCrimson)
                        }
                        IconButton(
                            onClick = {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    try {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Sir, boliye apna command...")
                                        }
                                        speechLauncher.launch(intent)
                                    } catch (_: Exception) {
                                    }
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.testTag("chat_voice_mic_button")
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Voice command", tint = CyanSignal)
                        }
                        OutlinedTextField(
                            value = draftMessage,
                            onValueChange = { draftMessage = it },
                            placeholder = { Text("Ask AI or 'raat 10 bajy schedule karo'...", maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_input_field"),
                            shape = RoundedCornerShape(16.dp),
                            maxLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanSignal,
                                unfocusedBorderColor = SlateBorder,
                                focusedContainerColor = SlateElevated,
                                unfocusedContainerColor = SlateElevated
                            )
                        )
                        IconButton(
                            onClick = {
                                val msg = draftMessage
                                draftMessage = ""
                                onSendMessage(msg)
                            },
                            enabled = !chatBusy && (draftMessage.isNotBlank() || attachedVideo != null),
                            modifier = Modifier.testTag("chat_send_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = if (!chatBusy && (draftMessage.isNotBlank() || attachedVideo != null)) ElectricCrimson else TextSecondary
                            )
                        }
                    }
                }
            }
        } else {
            // Proactive Audit & Alerts Tab
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    StudioCard(containerColor = SlateElevated, borderColor = ElectricCrimson.copy(alpha = 0.4f)) {
                        Text("Proactive Channel Audit Advisor", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Gemini analyzes your live accounts, handles, posting gaps, and YouTube videos to flag exact growth fixes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onRunAiAudit,
                            enabled = !auditBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_ai_audit_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
                        ) {
                            if (auditBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text("Auditing Studio...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Run Deep AI Channel Audit")
                            }
                        }
                    }
                }

                if (audits.isEmpty()) {
                    item {
                        StudioCard {
                            Text("No audit items yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Tap 'Run Deep AI Channel Audit' above to get personalized high-impact recommendations.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    items(audits, key = { it.id.ifBlank { it.hashCode().toString() } }) { audit ->
                        AuditFixCard(
                            audit = audit,
                            onApply = { onApplyAuditFix(audit) },
                            onDismiss = { onDismissAuditFix(audit) }
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    onApprove: () -> Unit,
    onCancel: () -> Unit,
    onSharePost: (String, String, String, String) -> Unit
) {
    val isUser = message.role == "USER"
    val isAlert = message.role == "SYSTEM_ALERT"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 330.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isUser -> ElectricCrimsonContainer
                isAlert -> AmberGoldContainer.copy(alpha = 0.7f)
                else -> SlateElevated
            },
            border = BorderStroke(
                1.dp,
                when {
                    isUser -> ElectricCrimson.copy(alpha = 0.4f)
                    isAlert -> AmberGold.copy(alpha = 0.55f)
                    else -> SlateBorder
                }
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (isAlert) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = "Live alert", tint = AmberGold, modifier = Modifier.size(16.dp))
                        Text("24/7 LIVE MONITOR ALERT", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                    }
                }
                if (message.attachedVideoName.isNotBlank()) {
                    StatusPill(
                        text = "Video: ${message.attachedVideoName} (${VideoHelper.formatDuration(message.attachedVideoDurationMs)})",
                        tint = CyanSignal,
                        container = CyanSignalContainer,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Structured Action Approval / Executed Card
                if (message.actionType.isNotBlank() && message.actionSummary.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateSurface,
                        border = BorderStroke(1.dp, CyanSignal.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(message.actionType.replace("_", " "), style = MaterialTheme.typography.labelSmall, color = CyanSignal)
                                when (message.actionStatus) {
                                    "EXECUTED" -> StatusPill("EXECUTED", EmeraldSuccess, EmeraldSuccessContainer)
                                    "CANCELLED" -> StatusPill("CANCELLED", TextSecondary, SlateElevated)
                                    else -> StatusPill("APPROVAL NEEDED", AmberGold, AmberGoldContainer)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(message.actionSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)

                            if (message.actionStatus == "PENDING") {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onApprove,
                                        modifier = Modifier.height(48.dp).weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color(0xFF002112))
                                    ) { Text("Approve & Run", fontWeight = FontWeight.Bold) }
                                    OutlinedButton(
                                        onClick = onCancel,
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Cancel") }
                                }
                            }

                            if (message.actionType == "CREATE_POST" && message.actionStatus == "EXECUTED") {
                                Spacer(Modifier.height(8.dp))
                                val parsed = remember(message.actionPayload) {
                                    try { JSONObject(message.actionPayload) } catch (_: Exception) { null }
                                }
                                if (parsed != null) {
                                    Button(
                                        onClick = {
                                            onSharePost(
                                                parsed.optString("title"),
                                                parsed.optString("description"),
                                                parsed.optString("platform", "YOUTUBE"),
                                                parsed.optString("videoUri", "")
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCrimson)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Upload / Share Video Now")
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        stringResource(R.string.share_video_note),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditFixCard(
    audit: AuditItem,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    val isPending = audit.status == "PENDING"
    StudioCard(
        containerColor = if (isPending) SlateSurface else SlateElevated.copy(alpha = 0.65f),
        borderColor = when {
            audit.status == "APPLIED" -> EmeraldSuccess.copy(alpha = 0.4f)
            audit.severity == "HIGH_IMPACT" && isPending -> ElectricCrimson.copy(alpha = 0.45f)
            else -> SlateBorder
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlatformBadge(audit.platform)
                SeverityPill(audit.severity)
            }
            if (audit.impactLabel.isNotBlank()) {
                Text(audit.impactLabel, style = MaterialTheme.typography.labelMedium, color = EmeraldSuccess)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(audit.title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(audit.issueMessage, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        Text("Fix: ${audit.fixSuggestion}", style = MaterialTheme.typography.bodySmall, color = CyanSignal)

        Spacer(Modifier.height(10.dp))
        if (isPending) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onApply,
                    modifier = Modifier.height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color(0xFF002112))
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Apply Fix", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                    Text("Dismiss", color = TextSecondary)
                }
            }
        } else {
            StatusPill(
                text = audit.status,
                tint = if (audit.status == "APPLIED") EmeraldSuccess else TextSecondary,
                container = if (audit.status == "APPLIED") EmeraldSuccessContainer else SlateElevated
            )
        }
    }
}
