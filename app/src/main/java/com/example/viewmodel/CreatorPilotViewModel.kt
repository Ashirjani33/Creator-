package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CreatorAiEngine
import com.example.data.FirestoreRepository
import com.example.data.LocalPrefsStore
import com.example.data.LocalStudioPrefs
import com.example.data.NativeSharesheetPublishingGateway
import com.example.data.PublishOutcome
import com.example.data.PublishingGateway
import com.example.data.YouTubeApiClient
import com.example.data.YouTubeTokenExpiredException
import com.example.model.AbComparisonResult
import com.example.model.AiTaskState
import com.example.model.AssistantLanguage
import com.example.model.AuditItem
import com.example.model.AutonomyMode
import com.example.model.BrandWorkspace
import com.example.model.ChatMessage
import com.example.model.CreatorProfile
import com.example.model.NicheIdea
import com.example.model.ScheduledPost
import com.example.model.SelectedVideo
import com.example.model.SeoLaunchPack
import com.example.model.SocialAccount
import com.example.model.UiState
import com.example.model.VideoScorecard
import com.example.model.ViralScript
import com.example.model.YouTubeLiveStats
import com.example.notifications.ReminderScheduler
import com.example.util.ChannelMonitorEngine
import com.example.util.VideoHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "CreatorPilotVM"
private const val STOP_TIMEOUT_MS = 5000L

class CreatorPilotViewModel(
    private val repository: FirestoreRepository,
    private val localPrefs: LocalPrefsStore,
    private val aiEngine: CreatorAiEngine,
    private val youtubeApi: YouTubeApiClient,
    private val publishingGateway: PublishingGateway,
    private val currentUserId: String,
    private val userDisplayName: String?
) : ViewModel() {

    private fun <T> Flow<T>.asUiState(): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync studio data."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<CreatorProfile?>> =
        repository.observeProfile(currentUserId).asUiState()
    val workspacesState: StateFlow<UiState<List<BrandWorkspace>>> =
        repository.observeWorkspaces(currentUserId).asUiState()
    val accountsState: StateFlow<UiState<List<SocialAccount>>> =
        repository.observeAccounts(currentUserId).asUiState()
    val postsState: StateFlow<UiState<List<ScheduledPost>>> =
        repository.observePosts(currentUserId).asUiState()
    val auditsState: StateFlow<UiState<List<AuditItem>>> =
        repository.observeAudits(currentUserId).asUiState()
    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(currentUserId).asUiState()

    val localPrefsState: StateFlow<LocalStudioPrefs> = localPrefs.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LocalStudioPrefs())

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    // Live YouTube Data API v3 state
    private val _liveStatsState = MutableStateFlow<AiTaskState<YouTubeLiveStats>>(AiTaskState.Idle)
    val liveStatsState: StateFlow<AiTaskState<YouTubeLiveStats>> = _liveStatsState.asStateFlow()

    // In-app YouTube OAuth2 multi-channel picker state (access token kept strictly in memory)
    private var lastYouTubeAccessToken: String = ""
    private val _youTubeAuthBusy = MutableStateFlow(false)
    val youTubeAuthBusy: StateFlow<Boolean> = _youTubeAuthBusy.asStateFlow()

    private val _youTubeAuthError = MutableStateFlow<String?>(null)
    val youTubeAuthError: StateFlow<String?> = _youTubeAuthError.asStateFlow()

    private val _youTubeChannelChoices = MutableStateFlow<List<YouTubeLiveStats>>(emptyList())
    val youTubeChannelChoices: StateFlow<List<YouTubeLiveStats>> = _youTubeChannelChoices.asStateFlow()

    // AI Chat state
    private val _chatBusy = MutableStateFlow(false)
    val chatBusy: StateFlow<Boolean> = _chatBusy.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _chatAttachedVideo = MutableStateFlow<SelectedVideo?>(null)
    val chatAttachedVideo: StateFlow<SelectedVideo?> = _chatAttachedVideo.asStateFlow()

    // Studio tool states
    private val _studioVideo = MutableStateFlow<SelectedVideo?>(null)
    val studioVideo: StateFlow<SelectedVideo?> = _studioVideo.asStateFlow()

    private val _scorecardState = MutableStateFlow<AiTaskState<VideoScorecard>>(AiTaskState.Idle)
    val scorecardState: StateFlow<AiTaskState<VideoScorecard>> = _scorecardState.asStateFlow()

    private val _seoPackState = MutableStateFlow<AiTaskState<SeoLaunchPack>>(AiTaskState.Idle)
    val seoPackState: StateFlow<AiTaskState<SeoLaunchPack>> = _seoPackState.asStateFlow()

    private val _thumbnailState = MutableStateFlow<AiTaskState<Bitmap>>(AiTaskState.Idle)
    val thumbnailState: StateFlow<AiTaskState<Bitmap>> = _thumbnailState.asStateFlow()

    private val _scriptState = MutableStateFlow<AiTaskState<ViralScript>>(AiTaskState.Idle)
    val scriptState: StateFlow<AiTaskState<ViralScript>> = _scriptState.asStateFlow()

    private val _abState = MutableStateFlow<AiTaskState<AbComparisonResult>>(AiTaskState.Idle)
    val abState: StateFlow<AiTaskState<AbComparisonResult>> = _abState.asStateFlow()

    private val _commentRepliesState = MutableStateFlow<AiTaskState<List<String>>>(AiTaskState.Idle)
    val commentRepliesState: StateFlow<AiTaskState<List<String>>> = _commentRepliesState.asStateFlow()

    private val _ideasState = MutableStateFlow<AiTaskState<List<NicheIdea>>>(AiTaskState.Idle)
    val ideasState: StateFlow<AiTaskState<List<NicheIdea>>> = _ideasState.asStateFlow()

    private val _digestState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val digestState: StateFlow<AiTaskState<String>> = _digestState.asStateFlow()

    private val _auditBusy = MutableStateFlow(false)
    val auditBusy: StateFlow<Boolean> = _auditBusy.asStateFlow()

    private val _isMonitoring = MutableStateFlow(false)
    val isMonitoring: StateFlow<Boolean> = _isMonitoring.asStateFlow()

    private val _lastMonitorRunMs = MutableStateFlow(0L)
    val lastMonitorRunMs: StateFlow<Long> = _lastMonitorRunMs.asStateFlow()

    private var lastAutoScanExecuted = false

    init {
        viewModelScope.launch {
            localPrefs.prefsFlow.collect { prefs ->
                aiEngine.setOptionalGeminiApiKey(prefs.geminiApiKey)
            }
        }
        viewModelScope.launch {
            repository.ensureStudioInitialized(userDisplayName)
                .onFailure { _toastEvent.tryEmit("Studio init notice: ${it.localizedMessage}") }
            delay(2500L)
            if (!lastAutoScanExecuted) {
                lastAutoScanExecuted = true
                runProactiveMonitorScan(context = null, notifyOnIssues = false)
            }
        }
    }

    private fun currentProfile(): CreatorProfile? = (profileState.value as? UiState.Success)?.data
    private fun currentAccounts(): List<SocialAccount> = (accountsState.value as? UiState.Success)?.data.orEmpty()
    private fun currentPosts(): List<ScheduledPost> = (postsState.value as? UiState.Success)?.data.orEmpty()
    private fun currentAudits(): List<AuditItem> = (auditsState.value as? UiState.Success)?.data.orEmpty()
    private fun currentLiveStats(): YouTubeLiveStats? = (_liveStatsState.value as? AiTaskState.Success)?.data
    private fun currentLanguage(): AssistantLanguage = AssistantLanguage.fromRaw(currentProfile()?.language ?: "HINGLISH")
    private fun currentAutonomy(): AutonomyMode = AutonomyMode.fromRaw(currentProfile()?.autonomyMode ?: "ASK_FIRST")

    // ---------------- Continuous 24/7 Channel Monitor ----------------

    fun runProactiveMonitorScan(context: Context?, notifyOnIssues: Boolean = true) {
        val profile = currentProfile()
        if (profile != null && !profile.monitorEnabled) {
            if (notifyOnIssues) _toastEvent.tryEmit("Channel Monitor is paused. Enable it in Accounts.")
            return
        }
        viewModelScope.launch {
            _isMonitoring.value = true
            try {
                val issues = ChannelMonitorEngine.scanForIssues(
                    profile = profile,
                    accounts = currentAccounts(),
                    posts = currentPosts(),
                    existingAudits = currentAudits(),
                    liveStats = currentLiveStats(),
                    language = currentLanguage()
                )
                val now = System.currentTimeMillis()
                _lastMonitorRunMs.value = now
                localPrefs.setLastMonitorCheck(now)

                if (issues.isNotEmpty()) {
                    issues.take(3).forEach { issue ->
                        repository.createAudit(issue)
                    }
                    val top = issues.first()
                    val alertText = if (currentLanguage() == AssistantLanguage.HINGLISH) {
                        "Live Monitor Alert (${issues.size} naye points mile):\n• ${top.title}: ${top.issueMessage}\nFix: ${top.fixSuggestion}"
                    } else {
                        "Live Monitor Alert (${issues.size} new issue(s) spotted):\n• ${top.title}: ${top.issueMessage}\nFix: ${top.fixSuggestion}"
                    }
                    repository.addMessage(
                        ChatMessage(
                            workspaceId = profile?.activeWorkspaceId ?: "ws_main",
                            role = "SYSTEM_ALERT",
                            content = alertText,
                            actionStatus = "NONE"
                        )
                    )
                    if (notifyOnIssues && context != null && localPrefsState.value.monitorAlertNotifications) {
                        ReminderScheduler.postMonitorAlertNotification(
                            context = context,
                            title = "CreatorPilot Alert: ${top.title}",
                            message = top.issueMessage
                        )
                    }
                    if (notifyOnIssues) {
                        _toastEvent.tryEmit("Monitor found ${issues.size} actionable issue(s) — check AI Chat.")
                    }
                } else if (notifyOnIssues) {
                    _toastEvent.tryEmit("All clear Sir! No new studio issues found.")
                }
            } finally {
                _isMonitoring.value = false
            }
        }
    }

    // ---------------- Video Selection ----------------

    fun attachVideoToChat(context: Context, uri: Uri) {
        viewModelScope.launch {
            val selected = VideoHelper.inspectVideo(context, uri)
            _chatAttachedVideo.value = selected
            _toastEvent.tryEmit("Attached ${selected.displayName} (${VideoHelper.formatDuration(selected.durationMs)})")
        }
    }

    fun clearChatVideo() {
        _chatAttachedVideo.value = null
    }

    fun selectStudioVideo(context: Context, uri: Uri) {
        viewModelScope.launch {
            val selected = VideoHelper.inspectVideo(context, uri)
            _studioVideo.value = selected
            _scorecardState.value = AiTaskState.Idle
        }
    }

    // ---------------- AI Manager Chat + Action Execution ----------------

    fun sendChatMessage(rawText: String, context: Context? = null) {
        val attached = _chatAttachedVideo.value
        val text = rawText.trim().ifBlank {
            if (attached != null) "Is video ko analyze karo, viral title/SEO likho aur best time pe schedule kar do." else return
        }
        if (_chatBusy.value) return

        viewModelScope.launch {
            _chatBusy.value = true
            _chatError.value = null
            val wsId = currentProfile()?.activeWorkspaceId ?: "ws_main"

            // Persist user message immediately
            repository.addMessage(
                ChatMessage(
                    workspaceId = wsId,
                    role = "USER",
                    content = text,
                    attachedVideoUri = attached?.uriString.orEmpty(),
                    attachedVideoName = attached?.displayName.orEmpty(),
                    attachedVideoDurationMs = attached?.durationMs ?: 0L,
                    actionStatus = "NONE"
                )
            )
            _chatAttachedVideo.value = null

            val result = aiEngine.chatWithManager(
                userMessage = text,
                language = currentLanguage(),
                profile = currentProfile(),
                accounts = currentAccounts(),
                posts = currentPosts(),
                audits = currentAudits(),
                liveStats = currentLiveStats(),
                videoFrame = attached?.thumbnailBitmap,
                videoName = attached?.displayName.orEmpty(),
                videoDurationSec = (attached?.durationMs ?: 0L) / 1000L
            )

            result.onSuccess { reply ->
                val hasAction = reply.actionType != "NONE" && reply.actionType.isNotBlank() && reply.actionPayload.isNotBlank()
                val shouldAutoRun = hasAction && currentAutonomy() == AutonomyMode.AUTO_PILOT

                // If CREATE_POST came from an attached video, merge videoUri into payload
                val enrichedPayload = if (reply.actionType == "CREATE_POST" && attached != null) {
                    try {
                        JSONObject(reply.actionPayload).apply {
                            put("videoUri", attached.uriString)
                            put("videoDurationMs", attached.durationMs)
                        }.toString()
                    } catch (_: Exception) {
                        reply.actionPayload
                    }
                } else {
                    reply.actionPayload
                }

                val initialStatus = when {
                    !hasAction -> "NONE"
                    shouldAutoRun -> "EXECUTED"
                    else -> "PENDING"
                }

                if (shouldAutoRun) {
                    executeStructuredAction(reply.actionType, enrichedPayload, context)
                }

                repository.addMessage(
                    ChatMessage(
                        workspaceId = wsId,
                        role = "ASSISTANT",
                        content = reply.replyText,
                        actionType = if (hasAction) reply.actionType else "",
                        actionSummary = if (hasAction) reply.actionSummary else "",
                        actionPayload = if (hasAction) enrichedPayload else "",
                        actionStatus = initialStatus
                    )
                )
            }.onFailure { err ->
                _chatError.value = err.localizedMessage ?: "AI Manager request failed."
            }
            _chatBusy.value = false
        }
    }

    fun approveChatAction(message: ChatMessage, context: Context?) {
        viewModelScope.launch {
            val ok = executeStructuredAction(message.actionType, message.actionPayload, context)
            if (ok) {
                repository.updateMessageActionStatus(message.id, "EXECUTED")
                _toastEvent.tryEmit("Action executed successfully!")
            } else {
                _toastEvent.tryEmit("Could not apply action payload.")
            }
        }
    }

    fun cancelChatAction(message: ChatMessage) {
        viewModelScope.launch {
            repository.updateMessageActionStatus(message.id, "CANCELLED")
            _toastEvent.tryEmit("Action cancelled.")
        }
    }

    private suspend fun executeStructuredAction(
        actionType: String,
        payloadRaw: String,
        context: Context?
    ): Boolean {
        return try {
            val json = JSONObject(payloadRaw)
            val profile = currentProfile()
            val wsId = profile?.activeWorkspaceId ?: "ws_main"

            when (actionType) {
                "UPDATE_PROFILE" -> {
                    val map = mutableMapOf<String, Any>()
                    json.optString("channelName").takeIf { it.isNotBlank() }?.let { map["channelName"] = it.take(100) }
                    json.optString("niche").takeIf { it.isNotBlank() }?.let { map["niche"] = it.take(80) }
                    json.optString("language").takeIf { it in listOf("HINGLISH", "ENGLISH") }?.let { map["language"] = it }
                    json.optString("autonomyMode").takeIf { it in listOf("ASK_FIRST", "AUTO_PILOT") }?.let { map["autonomyMode"] = it }
                    if (map.isNotEmpty()) repository.updateProfile(map)
                    true
                }

                "UPDATE_ACCOUNT" -> {
                    val platform = json.optString("platform", "YOUTUBE").uppercase()
                    val existing = currentAccounts().firstOrNull { it.platform == platform }
                        ?: SocialAccount(workspaceId = wsId, platform = platform)
                    val updated = existing.copy(
                        handle = json.optString("handle").ifBlank { existing.handle },
                        displayName = json.optString("displayName").ifBlank { existing.displayName },
                        bestWindow = json.optString("bestWindow").ifBlank { existing.bestWindow },
                        bioNote = json.optString("bioNote").ifBlank { existing.bioNote }
                    )
                    repository.upsertAccount(updated).isSuccess
                }

                "CREATE_POST" -> {
                    val scheduleText = json.optString("scheduledLabel", "Today, 10:00 PM")
                    val (epochMs, prettyLabel) = VideoHelper.parseScheduleTime(scheduleText)
                    val tagsList = json.optJSONArray("tags")?.toListOfStrings()
                        ?: json.optString("tags").split(",").map { it.trim() }.filter { it.isNotBlank() }
                    val title = json.optString("title", "Scheduled Creator Video")
                    val description = json.optString("description", "")
                    val checklist = VideoHelper.evaluatePreUploadChecklist(title, description, tagsList, false, false)

                    val post = ScheduledPost(
                        workspaceId = wsId,
                        platform = json.optString("platform", "YOUTUBE").uppercase(),
                        title = title,
                        description = description,
                        tags = tagsList,
                        tiktokCaption = json.optString("tiktokCaption", ""),
                        instagramCaption = json.optString("instagramCaption", ""),
                        thumbnailPrompt = json.optString("thumbnailPrompt", ""),
                        status = "SCHEDULED",
                        scheduledAtEpochMs = epochMs,
                        scheduledLabel = prettyLabel,
                        reminderEnabled = true,
                        videoUri = json.optString("videoUri", ""),
                        videoDurationMs = json.optLong("videoDurationMs", 0L),
                        checklistScore = checklist.score.toLong()
                    )
                    val res = repository.savePost(post)
                    res.onSuccess { newId ->
                        if (context != null) {
                            ReminderScheduler.scheduleUploadReminder(
                                context,
                                newId,
                                post.title,
                                post.platform,
                                epochMs
                            )
                        }
                    }
                    res.isSuccess
                }

                "ADD_TIP" -> {
                    val tip = json.optString("tip").trim()
                    if (tip.isNotBlank()) {
                        val existingTips = profile?.growthTips.orEmpty().toMutableList()
                        existingTips.add(0, tip.take(180))
                        repository.updateProfile(mapOf("growthTips" to existingTips.take(20)))
                    }
                    true
                }

                else -> false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Action parse/exec failed for $actionType", e)
            false
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChat(currentUserId)
            _toastEvent.tryEmit("Chat history cleared.")
        }
    }

    // ---------------- Proactive Channel Audit ----------------

    fun runAiChannelAudit(context: Context? = null) {
        if (_auditBusy.value) return
        viewModelScope.launch {
            _auditBusy.value = true
            val res = aiEngine.runChannelAudit(
                language = currentLanguage(),
                profile = currentProfile(),
                accounts = currentAccounts(),
                posts = currentPosts(),
                liveStats = currentLiveStats()
            )
            res.onSuccess { items ->
                val wsId = currentProfile()?.activeWorkspaceId ?: "ws_main"
                items.forEach { prop ->
                    repository.createAudit(
                        AuditItem(
                            workspaceId = wsId,
                            platform = prop.platform,
                            title = prop.title,
                            issueMessage = prop.issueMessage,
                            fixSuggestion = prop.fixSuggestion,
                            severity = prop.severity,
                            impactLabel = prop.impactLabel,
                            status = "PENDING",
                            source = "AI_AUDIT",
                            actionTarget = prop.actionTarget,
                            actionValue = prop.actionValue
                        )
                    )
                }
                repository.updateProfile(mapOf("lastAuditAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
                _toastEvent.tryEmit("Audit complete! ${items.size} fixes ready.")
            }.onFailure { err ->
                _toastEvent.tryEmit(err.localizedMessage ?: "Channel audit failed.")
            }
            _auditBusy.value = false
        }
    }

    fun applyAuditFix(audit: AuditItem) {
        viewModelScope.launch {
            val profile = currentProfile()
            when (audit.actionTarget) {
                "bestWindow" -> {
                    val acc = currentAccounts().firstOrNull {
                        audit.platform == "ALL" || it.platform == audit.platform
                    }
                    if (acc != null && audit.actionValue.isNotBlank()) {
                        repository.upsertAccount(acc.copy(bestWindow = audit.actionValue.take(80)))
                    }
                }
                "bioNote" -> {
                    val acc = currentAccounts().firstOrNull {
                        audit.platform == "ALL" || it.platform == audit.platform
                    }
                    if (acc != null && audit.actionValue.isNotBlank()) {
                        repository.upsertAccount(acc.copy(bioNote = audit.actionValue.take(500)))
                    }
                }
                "niche" -> {
                    if (audit.actionValue.isNotBlank()) {
                        repository.updateProfile(mapOf("niche" to audit.actionValue.take(80)))
                    }
                }
                "tip" -> {
                    val tips = profile?.growthTips.orEmpty().toMutableList()
                    tips.add(0, audit.fixSuggestion.take(180))
                    repository.updateProfile(mapOf("growthTips" to tips.take(20)))
                }
            }
            repository.updateAuditStatus(audit.id, "APPLIED")
            _toastEvent.tryEmit("Applied fix: ${audit.title}")
        }
    }

    fun dismissAuditFix(audit: AuditItem) {
        viewModelScope.launch {
            repository.updateAuditStatus(audit.id, "DISMISSED")
        }
    }

    // ---------------- Studio AI Generators ----------------

    fun analyzeStudioVideo(notes: String) {
        val video = _studioVideo.value
        if (video == null && notes.isBlank()) {
            _scorecardState.value = AiTaskState.Error("Pick a video or enter a topic note first.")
            return
        }
        viewModelScope.launch {
            _scorecardState.value = AiTaskState.Loading
            aiEngine.analyzeVideo(
                frame = video?.thumbnailBitmap,
                fileName = video?.displayName ?: "concept_video.mp4",
                durationSec = (video?.durationMs ?: 0L) / 1000L,
                notes = notes,
                language = currentLanguage()
            ).onSuccess { card ->
                _scorecardState.value = AiTaskState.Success(card)
            }.onFailure { err ->
                _scorecardState.value = AiTaskState.Error(err.localizedMessage ?: "Video analysis failed.")
            }
        }
    }

    fun generateSeoPack(topic: String) {
        if (topic.isBlank()) {
            _seoPackState.value = AiTaskState.Error("Enter a video topic first.")
            return
        }
        viewModelScope.launch {
            _seoPackState.value = AiTaskState.Loading
            aiEngine.generateSeoPack(
                topic = topic.trim(),
                niche = currentProfile()?.niche ?: "Creator Content",
                language = currentLanguage()
            ).onSuccess { _seoPackState.value = AiTaskState.Success(it) }
                .onFailure { _seoPackState.value = AiTaskState.Error(it.localizedMessage ?: "SEO pack failed.") }
        }
    }

    fun generateThumbnail(prompt: String) {
        viewModelScope.launch {
            _thumbnailState.value = AiTaskState.Loading
            aiEngine.generateThumbnail16x9(prompt)
                .onSuccess { _thumbnailState.value = AiTaskState.Success(it) }
                .onFailure { _thumbnailState.value = AiTaskState.Error(it.localizedMessage ?: "Thumbnail failed.") }
        }
    }

    fun generateScript(topic: String, shortForm: Boolean) {
        if (topic.isBlank()) {
            _scriptState.value = AiTaskState.Error("Enter a script topic first.")
            return
        }
        viewModelScope.launch {
            _scriptState.value = AiTaskState.Loading
            aiEngine.generateScript(topic.trim(), shortForm, currentLanguage())
                .onSuccess { _scriptState.value = AiTaskState.Success(it) }
                .onFailure { _scriptState.value = AiTaskState.Error(it.localizedMessage ?: "Script failed.") }
        }
    }

    fun compareAbTitles(optionA: String, optionB: String) {
        if (optionA.isBlank() || optionB.isBlank()) {
            _abState.value = AiTaskState.Error("Enter both Option A and Option B.")
            return
        }
        viewModelScope.launch {
            _abState.value = AiTaskState.Loading
            aiEngine.compareAbTitles(optionA.trim(), optionB.trim(), currentLanguage())
                .onSuccess { _abState.value = AiTaskState.Success(it) }
                .onFailure { _abState.value = AiTaskState.Error(it.localizedMessage ?: "Comparison failed.") }
        }
    }

    fun generateCommentReplies(comment: String) {
        if (comment.isBlank()) {
            _commentRepliesState.value = AiTaskState.Error("Paste a viewer comment first.")
            return
        }
        viewModelScope.launch {
            _commentRepliesState.value = AiTaskState.Loading
            aiEngine.generateCommentReplies(comment.trim(), currentLanguage())
                .onSuccess { _commentRepliesState.value = AiTaskState.Success(it) }
                .onFailure { _commentRepliesState.value = AiTaskState.Error(it.localizedMessage ?: "Reply failed.") }
        }
    }

    fun loadNicheIdeas() {
        viewModelScope.launch {
            _ideasState.value = AiTaskState.Loading
            aiEngine.generateNicheIdeas(
                niche = currentProfile()?.niche ?: "Tech & Growth",
                language = currentLanguage()
            ).onSuccess { _ideasState.value = AiTaskState.Success(it) }
                .onFailure { _ideasState.value = AiTaskState.Error(it.localizedMessage ?: "Ideas failed.") }
        }
    }

    fun generateWeeklyDigest() {
        viewModelScope.launch {
            _digestState.value = AiTaskState.Loading
            aiEngine.generateWeeklyDigest(
                profile = currentProfile(),
                accounts = currentAccounts(),
                posts = currentPosts(),
                audits = currentAudits(),
                language = currentLanguage()
            ).onSuccess { _digestState.value = AiTaskState.Success(it) }
                .onFailure { _digestState.value = AiTaskState.Error(it.localizedMessage ?: "Digest failed.") }
        }
    }

    // ---------------- Queue & Scheduling ----------------

    fun savePost(post: ScheduledPost, context: Context?) {
        viewModelScope.launch {
            val checklist = VideoHelper.evaluatePreUploadChecklist(
                post.title,
                post.description,
                post.tags,
                hasAiDisclosure = false,
                hasEndScreenCta = false
            )
            val wsId = currentProfile()?.activeWorkspaceId ?: "ws_main"
            val enriched = post.copy(
                workspaceId = post.workspaceId.ifBlank { wsId },
                checklistScore = checklist.score.toLong()
            )
            repository.savePost(enriched)
                .onSuccess { id ->
                    if (context != null && enriched.status == "SCHEDULED" && enriched.reminderEnabled) {
                        ReminderScheduler.scheduleUploadReminder(
                            context,
                            id,
                            enriched.title,
                            enriched.platform,
                            enriched.scheduledAtEpochMs
                        )
                    } else if (context != null && id.isNotBlank()) {
                        ReminderScheduler.cancelUploadReminder(context, id)
                    }
                    _toastEvent.tryEmit("Post saved to queue!")
                }
                .onFailure { _toastEvent.tryEmit(it.localizedMessage ?: "Failed to save post.") }
        }
    }

    fun deletePost(postId: String, context: Context?) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess {
                    if (context != null) ReminderScheduler.cancelUploadReminder(context, postId)
                    _toastEvent.tryEmit("Post deleted.")
                }
                .onFailure { _toastEvent.tryEmit(it.localizedMessage ?: "Delete failed.") }
        }
    }

    fun launchPostShare(context: Context, post: ScheduledPost) {
        when (val outcome = publishingGateway.publishPost(context, post)) {
            is PublishOutcome.LaunchedSharesheet -> _toastEvent.tryEmit(outcome.message)
            is PublishOutcome.RequiresOAuthSetup -> _toastEvent.tryEmit(outcome.message)
            is PublishOutcome.Error -> _toastEvent.tryEmit(outcome.message)
        }
    }

    // ---------------- Profile, Workspaces & Accounts ----------------

    fun updateLanguage(language: AssistantLanguage) {
        viewModelScope.launch {
            repository.updateProfile(mapOf("language" to language.name))
            _toastEvent.tryEmit("Language: ${language.label}")
        }
    }

    fun updateAutonomy(mode: AutonomyMode) {
        viewModelScope.launch {
            repository.updateProfile(mapOf("autonomyMode" to mode.name))
            _toastEvent.tryEmit("AI Mode: ${mode.label}")
        }
    }

    fun updateMonitorEnabled(enabled: Boolean, context: Context?) {
        viewModelScope.launch {
            repository.updateProfile(mapOf("monitorEnabled" to enabled))
            if (context != null) ReminderScheduler.schedulePeriodicMonitor(context, enabled)
            _toastEvent.tryEmit(if (enabled) "24/7 Monitor Active" else "Monitor Paused")
        }
    }

    fun updateStudioDetails(channelName: String, niche: String, watchHours: Long, shortsViews: Long, streakDays: Long) {
        viewModelScope.launch {
            repository.updateProfile(
                mapOf(
                    "channelName" to channelName.trim().take(100).ifBlank { "Creator Studio" },
                    "niche" to niche.trim().take(80).ifBlank { "General" },
                    "watchHours" to watchHours.coerceAtLeast(0L),
                    "shortsViews90d" to shortsViews.coerceAtLeast(0L),
                    "streakDays" to streakDays.coerceAtLeast(0L)
                )
            ).onSuccess { _toastEvent.tryEmit("Studio profile updated!") }
        }
    }

    fun switchWorkspace(workspaceId: String) {
        viewModelScope.launch {
            repository.updateProfile(mapOf("activeWorkspaceId" to workspaceId))
        }
    }

    fun createWorkspace(name: String, niche: String, brandVoice: String, platform: String) {
        viewModelScope.launch {
            repository.createWorkspace(name, niche, brandVoice, platform)
                .onSuccess { id ->
                    repository.updateProfile(mapOf("activeWorkspaceId" to id))
                    _toastEvent.tryEmit("Workspace '$name' created!")
                }
                .onFailure { _toastEvent.tryEmit(it.localizedMessage ?: "Failed to create workspace.") }
        }
    }

    fun saveAccount(account: SocialAccount) {
        viewModelScope.launch {
            repository.upsertAccount(account)
                .onSuccess { _toastEvent.tryEmit("${account.platform} account saved!") }
                .onFailure { _toastEvent.tryEmit(it.localizedMessage ?: "Failed to save account.") }
        }
    }

    // ---------------- Direct In-App YouTube OAuth2 Connect (No API Key Required) ----------------

    fun setYouTubeAuthBusy(busy: Boolean) {
        _youTubeAuthBusy.value = busy
    }

    fun setYouTubeAuthError(message: String?) {
        _youTubeAuthError.value = message
        if (!message.isNullOrBlank()) {
            _toastEvent.tryEmit(message)
        }
    }

    fun dismissYouTubeChannelPicker() {
        _youTubeChannelChoices.value = emptyList()
    }

    fun connectYouTubeWithToken(
        accessToken: String,
        context: Context?,
        onTokenExpired: (String) -> Unit
    ) {
        lastYouTubeAccessToken = accessToken
        viewModelScope.launch {
            _youTubeAuthBusy.value = true
            _youTubeAuthError.value = null
            _liveStatsState.value = AiTaskState.Loading

            youtubeApi.fetchMyChannelsWithToken(accessToken)
                .onSuccess { channels ->
                    if (channels.size == 1) {
                        persistAndAnnounceYouTubeChannel(channels.first(), context)
                    } else {
                        _youTubeChannelChoices.value = channels
                        _liveStatsState.value = AiTaskState.Idle
                        _toastEvent.tryEmit("Found ${channels.size} YouTube channels — select yours!")
                    }
                }
                .onFailure { err ->
                    if (err is YouTubeTokenExpiredException) {
                        onTokenExpired(accessToken)
                        lastYouTubeAccessToken = ""
                    }
                    val msg = err.localizedMessage ?: "Unable to load YouTube channel details."
                    _youTubeAuthError.value = msg
                    _liveStatsState.value = AiTaskState.Error(msg)
                    _toastEvent.tryEmit(msg)
                }
            _youTubeAuthBusy.value = false
        }
    }

    fun selectYouTubeChannel(channel: YouTubeLiveStats, context: Context?) {
        _youTubeChannelChoices.value = emptyList()
        viewModelScope.launch {
            _youTubeAuthBusy.value = true
            val enriched = if (channel.recentVideos.isEmpty() && channel.uploadsPlaylistId.isNotBlank() && lastYouTubeAccessToken.isNotBlank()) {
                val recent = youtubeApi.fetchRecentVideosWithToken(lastYouTubeAccessToken, channel.uploadsPlaylistId)
                channel.copy(recentVideos = recent)
            } else {
                channel
            }
            persistAndAnnounceYouTubeChannel(enriched, context)
            _youTubeAuthBusy.value = false
        }
    }

    private suspend fun persistAndAnnounceYouTubeChannel(
        stats: YouTubeLiveStats,
        context: Context?
    ) {
        _liveStatsState.value = AiTaskState.Success(stats)
        val wsId = currentProfile()?.activeWorkspaceId ?: "ws_main"
        val existingYt = currentAccounts().firstOrNull { it.platform == "YOUTUBE" }
            ?: SocialAccount(workspaceId = wsId, platform = "YOUTUBE")
        repository.upsertAccount(
            existingYt.copy(
                handle = stats.handle,
                displayName = stats.title,
                subscribers = stats.subscribers,
                totalViews = stats.totalViews,
                videoCount = stats.videoCount,
                syncMode = "LIVE_API"
            )
        )
        repository.updateProfile(mapOf("channelName" to stats.title.take(100)))

        val summaryText = buildString {
            if (currentLanguage() == AssistantLanguage.HINGLISH) {
                appendLine("Sir, YouTube channel '${stats.title}' (${stats.handle}) successfully connect ho gaya!")
                appendLine("• Subscribers: ${VideoHelper.formatCount(stats.subscribers)}")
                appendLine("• Total Views: ${VideoHelper.formatCount(stats.totalViews)}")
                appendLine("• Total Videos: ${stats.videoCount}")
                if (stats.recentVideos.isNotEmpty()) {
                    appendLine("\nPurani recent videos loaded (${stats.recentVideos.size}):")
                    stats.recentVideos.take(5).forEach { v ->
                        appendLine("– ${v.title} (${VideoHelper.formatCount(v.viewCount)} views, ${v.tagCount} tags)")
                    }
                }
                append("Ab aap 'Analyze my accounts' ya 'Run channel audit' likhein — main poora growth plan bata dunga.")
            } else {
                appendLine("Sir, YouTube channel '${stats.title}' (${stats.handle}) is now connected!")
                appendLine("• Subscribers: ${VideoHelper.formatCount(stats.subscribers)}")
                appendLine("• Total Views: ${VideoHelper.formatCount(stats.totalViews)}")
                appendLine("• Total Videos: ${stats.videoCount}")
                if (stats.recentVideos.isNotEmpty()) {
                    appendLine("\nLoaded recent uploads (${stats.recentVideos.size}):")
                    stats.recentVideos.take(5).forEach { v ->
                        appendLine("– ${v.title} (${VideoHelper.formatCount(v.viewCount)} views, ${v.tagCount} tags)")
                    }
                }
                append("Ask me to analyze your channel or run an audit anytime.")
            }
        }
        repository.addMessage(
            ChatMessage(
                workspaceId = wsId,
                role = "ASSISTANT",
                content = summaryText,
                actionStatus = "NONE"
            )
        )
        _toastEvent.tryEmit("Connected YouTube: ${stats.title}!")
        runProactiveMonitorScan(context = context, notifyOnIssues = true)
    }

    fun connectSocialHandle(platform: String, handle: String, displayName: String) {
        val cleanHandle = handle.trim().let {
            if (it.isBlank()) "" else if (it.startsWith("@")) it else "@$it"
        }
        if (cleanHandle.isBlank()) {
            _toastEvent.tryEmit("Enter your $platform @handle first.")
            return
        }
        viewModelScope.launch {
            val wsId = currentProfile()?.activeWorkspaceId ?: "ws_main"
            val existing = currentAccounts().firstOrNull { it.platform == platform }
                ?: SocialAccount(workspaceId = wsId, platform = platform)
            repository.upsertAccount(
                existing.copy(
                    handle = cleanHandle,
                    displayName = displayName.trim().ifBlank { existing.displayName.ifBlank { platform } },
                    syncMode = "PLANNING_SHARESHEET"
                )
            ).onSuccess {
                _toastEvent.tryEmit("$platform connected as $cleanHandle!")
            }.onFailure {
                _toastEvent.tryEmit(it.localizedMessage ?: "Failed to save $platform handle.")
            }
        }
    }

    // ---------------- Optional On-Device Free Gemini API Key ----------------

    fun saveGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            val clean = apiKey.trim()
            localPrefs.saveGeminiApiKey(clean)
            aiEngine.setOptionalGeminiApiKey(clean)
            _toastEvent.tryEmit(
                if (clean.isBlank()) "Switched back to built-in free Gemini AI mode."
                else "Free Gemini API key saved on-device!"
            )
        }
    }

    // ---------------- Optional On-Device YouTube Data API v3 Sync ----------------

    fun saveAndSyncYouTube(apiKey: String, handleOrId: String, context: Context?) {
        viewModelScope.launch {
            localPrefs.saveYouTubeConfig(apiKey, handleOrId)
            _liveStatsState.value = AiTaskState.Loading
            youtubeApi.fetchChannelStats(apiKey, handleOrId)
                .onSuccess { stats ->
                    persistAndAnnounceYouTubeChannel(stats, context)
                }
                .onFailure { err ->
                    _liveStatsState.value = AiTaskState.Error(err.localizedMessage ?: "YouTube sync failed.")
                }
        }
    }

    fun saveOAuthServerUrl(url: String) {
        viewModelScope.launch {
            localPrefs.saveOAuthServerUrl(url)
            _toastEvent.tryEmit("OAuth2 backend endpoint saved locally.")
        }
    }

    fun toggleMonitorNotifications(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.setMonitorNotifications(enabled)
        }
    }

    private fun JSONArray.toListOfStrings(): List<String> =
        (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }

    companion object {
        fun create(
            context: Context,
            currentUserId: String,
            userDisplayName: String?
        ): CreatorPilotViewModel {
            val appCtx = context.applicationContext
            return CreatorPilotViewModel(
                repository = FirestoreRepository(appCtx),
                localPrefs = LocalPrefsStore(appCtx),
                aiEngine = CreatorAiEngine(),
                youtubeApi = YouTubeApiClient(),
                publishingGateway = NativeSharesheetPublishingGateway(),
                currentUserId = currentUserId,
                userDisplayName = userDisplayName
            )
        }
    }
}
