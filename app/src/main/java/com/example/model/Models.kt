package com.example.model

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partialText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

enum class AssistantLanguage(val label: String) {
    HINGLISH("Roman Urdu / Hinglish"),
    ENGLISH("English");

    companion object {
        fun fromRaw(raw: String): AssistantLanguage =
            entries.firstOrNull { it.name == raw } ?: HINGLISH
    }
}

enum class AutonomyMode(val label: String) {
    ASK_FIRST("Ask First"),
    AUTO_PILOT("Auto-Pilot");

    companion object {
        fun fromRaw(raw: String): AutonomyMode =
            entries.firstOrNull { it.name == raw } ?: ASK_FIRST
    }
}

enum class SocialPlatform(val displayName: String, val shortLabel: String) {
    YOUTUBE("YouTube", "YT"),
    TIKTOK("TikTok", "TT"),
    INSTAGRAM("Instagram", "IG");

    companion object {
        fun fromRaw(raw: String): SocialPlatform =
            entries.firstOrNull { it.name == raw } ?: YOUTUBE
    }
}

enum class TargetPlatform(val displayName: String) {
    YOUTUBE("YouTube"),
    TIKTOK("TikTok"),
    INSTAGRAM("Instagram"),
    ALL("All Platforms");

    companion object {
        fun fromRaw(raw: String): TargetPlatform =
            entries.firstOrNull { it.name == raw } ?: YOUTUBE
    }
}

enum class PostStatus(val label: String) {
    DRAFT("Draft"),
    SCHEDULED("Scheduled"),
    PUBLISHED("Published");

    companion object {
        fun fromRaw(raw: String): PostStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class AuditSeverity(val label: String) {
    HIGH_IMPACT("High Impact"),
    RECOMMENDED("Recommended"),
    TIP("Tip");

    companion object {
        fun fromRaw(raw: String): AuditSeverity =
            entries.firstOrNull { it.name == raw } ?: RECOMMENDED
    }
}

enum class AuditStatus {
    PENDING, APPLIED, DISMISSED;

    companion object {
        fun fromRaw(raw: String): AuditStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class CreatorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelName: String = "My Creator Studio",
    val niche: String = "Tech & Creator Tips",
    val activeWorkspaceId: String = "ws_main",
    val language: String = "HINGLISH",
    val autonomyMode: String = "ASK_FIRST",
    val monitorEnabled: Boolean = true,
    val watchHours: Long = 0L,
    val shortsViews90d: Long = 0L,
    val streakDays: Long = 0L,
    @ServerTimestamp val lastAuditAt: Timestamp? = null,
    val growthTips: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BrandWorkspace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "Main Channel",
    val niche: String = "Tech & Creator Tips",
    val brandVoice: String = "Respectful energetic pro studio director",
    val primaryPlatform: String = "YOUTUBE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workspaceId: String = "ws_main",
    val platform: String = "YOUTUBE",
    val handle: String = "",
    val displayName: String = "",
    val bioNote: String = "",
    val bestWindow: String = "8:00 PM - 10:00 PM",
    val autoPostEnabled: Boolean = false,
    val syncMode: String = "PLANNING_SHARESHEET",
    val subscribers: Long = 0L,
    val totalViews: Long = 0L,
    val videoCount: Long = 0L,
    @ServerTimestamp val lastSyncedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduledPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workspaceId: String = "ws_main",
    val platform: String = "YOUTUBE",
    val title: String = "",
    val description: String = "",
    val tags: List<String> = emptyList(),
    val tiktokCaption: String = "",
    val instagramCaption: String = "",
    val thumbnailPrompt: String = "",
    val status: String = "DRAFT",
    val scheduledAtEpochMs: Long = 0L,
    val scheduledLabel: String = "Unscheduled",
    val reminderEnabled: Boolean = true,
    val videoUri: String = "",
    val videoDurationMs: Long = 0L,
    val checklistScore: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workspaceId: String = "ws_main",
    val platform: String = "YOUTUBE",
    val title: String = "",
    val issueMessage: String = "",
    val fixSuggestion: String = "",
    val severity: String = "RECOMMENDED",
    val impactLabel: String = "+15% Growth",
    val status: String = "PENDING",
    val source: String = "AI_AUDIT",
    val actionTarget: String = "",
    val actionValue: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workspaceId: String = "ws_main",
    val role: String = "USER",
    val content: String = "",
    val attachedVideoUri: String = "",
    val attachedVideoName: String = "",
    val attachedVideoDurationMs: Long = 0L,
    val actionType: String = "",
    val actionSummary: String = "",
    val actionPayload: String = "",
    val actionStatus: String = "NONE",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// Non-Firestore runtime / AI domain models
data class SelectedVideo(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val thumbnailBitmap: Bitmap?
)

data class SeoLaunchPack(
    val titles: List<String>,
    val description: String,
    val tags: List<String>,
    val tiktokCaption: String,
    val instagramCaption: String,
    val bestWindow: String,
    val thumbnailPrompt: String
)

data class VideoScorecard(
    val overallScore: Int,
    val hookPower: Int,
    val visualFraming: Int,
    val seoPotential: Int,
    val bestPlatformFit: String,
    val strengths: List<String>,
    val improvements: List<String>,
    val recommendedTitle: String,
    val recommendedDescription: String,
    val recommendedTags: List<String>,
    val tiktokCaption: String,
    val instagramCaption: String,
    val thumbnailPrompt: String
)

data class ViralScript(
    val title: String,
    val format: String,
    val hook3s: String,
    val sections: List<String>,
    val bRollCues: List<String>,
    val ctaLine: String
)

data class AbComparisonResult(
    val winner: String,
    val scoreA: Int,
    val scoreB: Int,
    val reasoning: String,
    val improvedTitle: String
)

data class NicheIdea(
    val title: String,
    val angle: String,
    val platform: String,
    val viralityScore: Int,
    val difficulty: String
)

data class AuditProposal(
    val platform: String,
    val title: String,
    val issueMessage: String,
    val fixSuggestion: String,
    val severity: String,
    val impactLabel: String,
    val actionTarget: String,
    val actionValue: String
)

data class AiManagerReply(
    val replyText: String,
    val actionType: String,
    val actionSummary: String,
    val actionPayload: String
)

data class YouTubeVideoSummary(
    val videoId: String,
    val title: String,
    val publishedAt: String,
    val viewCount: Long,
    val likeCount: Long,
    val tagCount: Int
)

data class YouTubeLiveStats(
    val channelId: String,
    val title: String,
    val handle: String,
    val subscribers: Long,
    val totalViews: Long,
    val videoCount: Long,
    val recentVideos: List<YouTubeVideoSummary>,
    val uploadsPlaylistId: String = ""
)

data class ChecklistResult(
    val score: Int,
    val warnings: List<String>,
    val passed: List<String>
)
