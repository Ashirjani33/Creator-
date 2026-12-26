package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AbComparisonResult
import com.example.model.AiManagerReply
import com.example.model.AssistantLanguage
import com.example.model.AuditItem
import com.example.model.AuditProposal
import com.example.model.CreatorProfile
import com.example.model.NicheIdea
import com.example.model.ScheduledPost
import com.example.model.SeoLaunchPack
import com.example.model.SocialAccount
import com.example.model.VideoScorecard
import com.example.model.ViralScript
import com.example.model.YouTubeLiveStats
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "CreatorAiEngine"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"

private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class CreatorAiEngine {

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun jsonModelPair(schema: Schema, maxTokens: Int = 4096): Pair<GenerativeModel, GenerativeModel> {
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        return primary to fallback
    }

    private suspend fun streamText(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) buffer.append(delta)
        }
        return buffer.toString()
    }

    private suspend fun streamContent(
        model: GenerativeModel,
        input: com.google.firebase.ai.type.Content
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) buffer.append(delta)
        }
        return buffer.toString()
    }

    private val thumbnailModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun languageDirective(language: AssistantLanguage): String =
        if (language == AssistantLanguage.HINGLISH) {
            "Respond respectfully as 'Sir' in natural Roman Urdu / Hinglish (easy Pakistani/Indian creator style mixed with crisp English studio terms). Example tone: 'Sir, yeh title zyada strong hai, is se CTR upar jayega.'"
        } else {
            "Respond respectfully as 'Sir' in crisp, concise, motivating English like an elite YouTube/TikTok studio manager."
        }

    // ---------------- 1. AI Manager Conversational Chat + Structured Actions ----------------

    private val managerSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string("Helpful respectful reply to the creator"),
            "actionType" to Schema.enumeration(
                listOf("NONE", "UPDATE_PROFILE", "UPDATE_ACCOUNT", "CREATE_POST", "ADD_TIP"),
                "Optional studio action to propose or execute"
            ),
            "actionSummary" to Schema.string("Short human-readable summary of the action, or empty string if NONE"),
            "actionPayload" to Schema.string("JSON string with action fields: for CREATE_POST {platform,title,description,tags,tiktokCaption,instagramCaption,thumbnailPrompt,scheduledLabel}; for UPDATE_PROFILE {channelName,niche,language,autonomyMode}; for UPDATE_ACCOUNT {platform,handle,displayName,bestWindow,bioNote}; for ADD_TIP {tip}; empty string if NONE")
        )
    )

    suspend fun chatWithManager(
        userMessage: String,
        language: AssistantLanguage,
        profile: CreatorProfile?,
        accounts: List<SocialAccount>,
        posts: List<ScheduledPost>,
        audits: List<AuditItem>,
        liveStats: YouTubeLiveStats?,
        videoFrame: Bitmap? = null,
        videoName: String = "",
        videoDurationSec: Long = 0L
    ): Result<AiManagerReply> = try {
        val (primary, fallback) = jsonModelPair(managerSchema, 4096)
        val contextSummary = buildString {
            appendLine("STUDIO CONTEXT:")
            appendLine("Channel: ${profile?.channelName ?: "Creator Studio"} | Niche: ${profile?.niche ?: "General"} | Autonomy: ${profile?.autonomyMode ?: "ASK_FIRST"} | Streak: ${profile?.streakDays ?: 0} days")
            appendLine("ACCOUNTS:")
            accounts.forEach {
                appendLine("- ${it.platform}: handle='${it.handle}', subs=${it.subscribers}, views=${it.totalViews}, videos=${it.videoCount}, window='${it.bestWindow}', bio='${it.bioNote}'")
            }
            if (liveStats != null) {
                appendLine("LIVE YOUTUBE API STATS: ${liveStats.title} (${liveStats.handle}) subs=${liveStats.subscribers} views=${liveStats.totalViews} videos=${liveStats.videoCount}")
                liveStats.recentVideos.take(5).forEach { v ->
                    appendLine("  * Video '${v.title}' views=${v.viewCount} tags=${v.tagCount} published=${v.publishedAt}")
                }
            }
            val pendingAudits = audits.filter { it.status == "PENDING" }
            appendLine("PENDING AUDIT FIXES (${pendingAudits.size}):")
            pendingAudits.take(5).forEach { appendLine("- [${it.severity}] ${it.title}: ${it.issueMessage}") }
            val upcoming = posts.filter { it.status != "PUBLISHED" }.take(5)
            appendLine("UPCOMING QUEUE (${upcoming.size}):")
            upcoming.forEach { appendLine("- [${it.status}] ${it.platform}: ${it.title} @ ${it.scheduledLabel}") }
            if (videoName.isNotBlank()) {
                appendLine("ATTACHED VIDEO: filename='$videoName', duration=${videoDurationSec}s. Frame attached below.")
                appendLine("Analyze this video frame + name + duration, generate viral title, SEO description, 15+ tags, TikTok caption, Instagram Reels caption, thumbnail prompt, and propose CREATE_POST action with exact schedule label requested (e.g., if user said 'raat 10 bajy', use 'Today, 10:00 PM').")
            }
            appendLine("LANGUAGE RULE: ${languageDirective(language)}")
            appendLine("If user asks to schedule/upload/update/change/fix anything, return the matching actionType and valid JSON object inside actionPayload.")
            appendLine("USER REQUEST: $userMessage")
        }

        val input = if (videoFrame != null) {
            content {
                image(videoFrame)
                text(contextSummary)
            }
        } else {
            content { text(contextSummary) }
        }

        val rawJson = runWithFallback(primary, fallback) { model ->
            streamContent(model, input)
        }
        val json = JSONObject(rawJson)
        Result.success(
            AiManagerReply(
                replyText = json.optString("replyText", "Sir, main hazir hoon!"),
                actionType = json.optString("actionType", "NONE"),
                actionSummary = json.optString("actionSummary", ""),
                actionPayload = json.optString("actionPayload", "")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "chatWithManager failed", e)
        Result.failure(e)
    }

    // ---------------- 2. Proactive Channel Audit Generator ----------------

    private val auditSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "platform" to Schema.enumeration(listOf("YOUTUBE", "TIKTOK", "INSTAGRAM", "ALL")),
                        "title" to Schema.string("Short issue title"),
                        "issueMessage" to Schema.string("Clear alert explaining what is wrong"),
                        "fixSuggestion" to Schema.string("Concrete actionable fix"),
                        "severity" to Schema.enumeration(listOf("HIGH_IMPACT", "RECOMMENDED", "TIP")),
                        "impactLabel" to Schema.string("e.g. +25% CTR or +18% Reach"),
                        "actionTarget" to Schema.enumeration(listOf("bestWindow", "bioNote", "niche", "schedule", "tip")),
                        "actionValue" to Schema.string("Value to apply when user taps Apply Fix")
                    )
                ),
                "List of 4 to 6 actionable channel audit fixes"
            )
        )
    )

    suspend fun runChannelAudit(
        language: AssistantLanguage,
        profile: CreatorProfile?,
        accounts: List<SocialAccount>,
        posts: List<ScheduledPost>,
        liveStats: YouTubeLiveStats?
    ): Result<List<AuditProposal>> = try {
        val (primary, fallback) = jsonModelPair(auditSchema, 4096)
        val prompt = buildString {
            appendLine("You are CreatorPilot, a proactive 24/7 YouTube/TikTok/Instagram channel auditor.")
            appendLine(languageDirective(language))
            appendLine("Identify 4 real mistakes or high-leverage growth opportunities based on this exact studio snapshot:")
            appendLine("Studio: ${profile?.channelName}, Niche: ${profile?.niche}, WatchHours: ${profile?.watchHours}, Streak: ${profile?.streakDays}")
            accounts.forEach {
                appendLine("Account ${it.platform}: handle='${it.handle}', subs=${it.subscribers}, views=${it.totalViews}, videos=${it.videoCount}, window='${it.bestWindow}', bio='${it.bioNote}'")
            }
            appendLine("Scheduled/Draft posts count: ${posts.size}")
            if (liveStats != null) {
                appendLine("Live YT Videos:")
                liveStats.recentVideos.forEach {
                    appendLine("- '${it.title}' (${it.viewCount} views, ${it.tagCount} tags)")
                }
            }
        }
        val raw = runWithFallback(primary, fallback) { streamText(it, prompt) }
        val arr = JSONObject(raw).getJSONArray("items")
        val list = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            AuditProposal(
                platform = o.optString("platform", "ALL"),
                title = o.optString("title", "Optimize Channel"),
                issueMessage = o.optString("issueMessage", "Improvement opportunity spotted."),
                fixSuggestion = o.optString("fixSuggestion", "Apply recommended studio adjustment."),
                severity = o.optString("severity", "RECOMMENDED"),
                impactLabel = o.optString("impactLabel", "+15% Growth"),
                actionTarget = o.optString("actionTarget", "tip"),
                actionValue = o.optString("actionValue", "")
            )
        }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "runChannelAudit failed", e)
        Result.failure(e)
    }

    // ---------------- 3. Cross-Platform SEO Launch Pack ----------------

    private val seoSchema = Schema.obj(
        properties = mapOf(
            "titles" to Schema.array(Schema.string(), "3 high-CTR YouTube titles"),
            "description" to Schema.string("SEO description with hook, chapters outline, and CTA"),
            "tags" to Schema.array(Schema.string(), "15 optimized SEO tags"),
            "tiktokCaption" to Schema.string("Punchy TikTok caption with 5 hashtags"),
            "instagramCaption" to Schema.string("Engaging Instagram Reels caption with hashtags"),
            "bestWindow" to Schema.string("Best upload time window e.g. Today, 9:00 PM"),
            "thumbnailPrompt" to Schema.string("Detailed 16:9 high-CTR thumbnail art prompt")
        )
    )

    suspend fun generateSeoPack(
        topic: String,
        niche: String,
        language: AssistantLanguage
    ): Result<SeoLaunchPack> = try {
        val (primary, fallback) = jsonModelPair(seoSchema, 4096)
        val prompt = """
            Generate a complete Cross-Platform Viral Launch Pack for a creator in niche "$niche".
            Topic: "$topic".
            ${languageDirective(language)}
            Provide 3 clickable high-CTR YouTube titles, SEO description with CTA, 15 relevant tags,
            TikTok caption, Instagram Reels caption, best schedule window, and a detailed 16:9 thumbnail prompt.
        """.trimIndent()
        val raw = runWithFallback(primary, fallback) { streamText(it, prompt) }
        val j = JSONObject(raw)
        Result.success(
            SeoLaunchPack(
                titles = j.getJSONArray("titles").toStringList(),
                description = j.optString("description"),
                tags = j.getJSONArray("tags").toStringList(),
                tiktokCaption = j.optString("tiktokCaption"),
                instagramCaption = j.optString("instagramCaption"),
                bestWindow = j.optString("bestWindow", "Today, 9:00 PM"),
                thumbnailPrompt = j.optString("thumbnailPrompt")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "generateSeoPack failed", e)
        Result.failure(e)
    }

    // ---------------- 4. Multimodal Video Scorecard ----------------

    private val scorecardSchema = Schema.obj(
        properties = mapOf(
            "overallScore" to Schema.integer("0 to 100 overall viral potential score"),
            "hookPower" to Schema.integer("0 to 100 hook power score"),
            "visualFraming" to Schema.integer("0 to 100 visual framing score"),
            "seoPotential" to Schema.integer("0 to 100 SEO potential score"),
            "bestPlatformFit" to Schema.string("Best fit e.g. YouTube Shorts, Long-Form, TikTok, or Instagram Reels"),
            "strengths" to Schema.array(Schema.string(), "Exactly 3 strengths"),
            "improvements" to Schema.array(Schema.string(), "Exactly 3 concrete improvements"),
            "recommendedTitle" to Schema.string("Best high-CTR title"),
            "recommendedDescription" to Schema.string("SEO description"),
            "recommendedTags" to Schema.array(Schema.string(), "15 SEO tags"),
            "tiktokCaption" to Schema.string("TikTok caption"),
            "instagramCaption" to Schema.string("Instagram Reels caption"),
            "thumbnailPrompt" to Schema.string("16:9 thumbnail generation prompt")
        )
    )

    suspend fun analyzeVideo(
        frame: Bitmap?,
        fileName: String,
        durationSec: Long,
        notes: String,
        language: AssistantLanguage
    ): Result<VideoScorecard> = try {
        val (primary, fallback) = jsonModelPair(scorecardSchema, 4096)
        val promptText = buildString {
            appendLine("Analyze this creator video for YouTube, TikTok, and Instagram Reels performance.")
            appendLine("File: '$fileName' | Duration: ${durationSec}s | Notes: '$notes'")
            appendLine(languageDirective(language))
            appendLine("Give honest numeric scores (0-100) for overallScore, hookPower, visualFraming, seoPotential, bestPlatformFit, 3 strengths, 3 improvements, and a ready-to-publish SEO pack + 16:9 thumbnail prompt.")
        }
        val input = if (frame != null) {
            content {
                image(frame)
                text(promptText)
            }
        } else {
            content { text(promptText) }
        }
        val raw = runWithFallback(primary, fallback) { streamContent(it, input) }
        val j = JSONObject(raw)
        Result.success(
            VideoScorecard(
                overallScore = j.optInt("overallScore", 70).coerceIn(0, 100),
                hookPower = j.optInt("hookPower", 70).coerceIn(0, 100),
                visualFraming = j.optInt("visualFraming", 70).coerceIn(0, 100),
                seoPotential = j.optInt("seoPotential", 70).coerceIn(0, 100),
                bestPlatformFit = j.optString("bestPlatformFit", "YouTube Shorts"),
                strengths = j.getJSONArray("strengths").toStringList(),
                improvements = j.getJSONArray("improvements").toStringList(),
                recommendedTitle = j.optString("recommendedTitle"),
                recommendedDescription = j.optString("recommendedDescription"),
                recommendedTags = j.getJSONArray("recommendedTags").toStringList(),
                tiktokCaption = j.optString("tiktokCaption"),
                instagramCaption = j.optString("instagramCaption"),
                thumbnailPrompt = j.optString("thumbnailPrompt")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "analyzeVideo failed", e)
        Result.failure(e)
    }

    // ---------------- 5. Viral Script & Hook Writer ----------------

    private val scriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Catchy video title"),
            "format" to Schema.string("Format description e.g. 60s Shorts/Reels or 8-min Long-Form"),
            "hook3s" to Schema.string("Scroll-stopping first 3 seconds hook"),
            "sections" to Schema.array(Schema.string(), "Ordered script beat sections"),
            "bRollCues" to Schema.array(Schema.string(), "Visual B-roll and pacing cues"),
            "ctaLine" to Schema.string("Strong closing call to action")
        )
    )

    suspend fun generateScript(
        topic: String,
        isShortForm: Boolean,
        language: AssistantLanguage
    ): Result<ViralScript> = try {
        val (primary, fallback) = jsonModelPair(scriptSchema, 4096)
        val fmt = if (isShortForm) "60-second vertical Shorts/Reels/TikTok" else "8-10 minute YouTube long-form outline"
        val prompt = "Write a viral $fmt script about '$topic'. ${languageDirective(language)} Include an ultra-strong first 3-second hook, ordered sections, B-roll cues, and CTA."
        val raw = runWithFallback(primary, fallback) { streamText(it, prompt) }
        val j = JSONObject(raw)
        Result.success(
            ViralScript(
                title = j.optString("title"),
                format = j.optString("format", fmt),
                hook3s = j.optString("hook3s"),
                sections = j.getJSONArray("sections").toStringList(),
                bRollCues = j.getJSONArray("bRollCues").toStringList(),
                ctaLine = j.optString("ctaLine")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "generateScript failed", e)
        Result.failure(e)
    }

    // ---------------- 6. A/B Title & Thumbnail Idea Comparator ----------------

    private val abSchema = Schema.obj(
        properties = mapOf(
            "winner" to Schema.enumeration(listOf("A", "B")),
            "scoreA" to Schema.integer("Predicted CTR score 0-100 for option A"),
            "scoreB" to Schema.integer("Predicted CTR score 0-100 for option B"),
            "reasoning" to Schema.string("Why the winner earns higher CTR"),
            "improvedTitle" to Schema.string("Even stronger upgraded title combining best elements")
        )
    )

    suspend fun compareAbTitles(
        optionA: String,
        optionB: String,
        language: AssistantLanguage
    ): Result<AbComparisonResult> = try {
        val (primary, fallback) = jsonModelPair(abSchema, 2048)
        val prompt = "Compare these two YouTube/Reels title + thumbnail concepts for CTR.\nOption A: $optionA\nOption B: $optionB\n${languageDirective(language)}"
        val raw = runWithFallback(primary, fallback) { streamText(it, prompt) }
        val j = JSONObject(raw)
        Result.success(
            AbComparisonResult(
                winner = j.optString("winner", "A"),
                scoreA = j.optInt("scoreA", 50).coerceIn(0, 100),
                scoreB = j.optInt("scoreB", 50).coerceIn(0, 100),
                reasoning = j.optString("reasoning"),
                improvedTitle = j.optString("improvedTitle")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "compareAbTitles failed", e)
        Result.failure(e)
    }

    // ---------------- 7. Smart Comment Reply Assistant ----------------

    private val commentSchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(Schema.string(), "3 witty community-friendly reply options")
        )
    )

    suspend fun generateCommentReplies(
        comment: String,
        language: AssistantLanguage
    ): Result<List<String>> = try {
        val (primary, fallback) = jsonModelPair(commentSchema, 2048)
        val prompt = "Draft 3 warm, engaging, witty creator replies to boost comment threads for this viewer comment: \"$comment\". ${languageDirective(language)}"
        val raw = runWithFallback(primary, fallback) { streamText(it, prompt) }
        Result.success(JSONObject(raw).getJSONArray("replies").toStringList())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "generateCommentReplies failed", e)
        Result.failure(e)
    }

    // ---------------- 8. Trending Topic & Niche Idea Radar ----------------

    private val ideasSchema = Schema.obj(
        properties = mapOf(
            "ideas" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Viral video title idea"),
                        "angle" to Schema.string("Unique twist or hook angle"),
                        "platform" to Schema.string("Best platform"),
                        "viralityScore" to Schema.integer("1 to 100"),
                        "difficulty" to Schema.enumeration(listOf("Easy", "Medium", "Pro"))
                    )
                ),
                "5 fresh trending niche ideas"
            )
        )
    )

    suspend fun generateNicheIdeas(
        niche: String,
        language: AssistantLanguage
    ): Result<List<NicheIdea>> = try {
        val (primary, fallback) = jsonModelPair(ideasSchema, 4096)
        val prompt = "Suggest 5 high-virality content ideas right now for a creator in niche '$niche'. ${languageDirective(language)}"
        val raw = runWithFallback(primary, fallback) { streamText(it, prompt) }
        val arr = JSONObject(raw).getJSONArray("ideas")
        val list = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            NicheIdea(
                title = o.optString("title"),
                angle = o.optString("angle"),
                platform = o.optString("platform", "YouTube Shorts"),
                viralityScore = o.optInt("viralityScore", 80).coerceIn(1, 100),
                difficulty = o.optString("difficulty", "Medium")
            )
        }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "generateNicheIdeas failed", e)
        Result.failure(e)
    }

    // ---------------- 9. Weekly Growth Digest ----------------

    suspend fun generateWeeklyDigest(
        profile: CreatorProfile?,
        accounts: List<SocialAccount>,
        posts: List<ScheduledPost>,
        audits: List<AuditItem>,
        language: AssistantLanguage
    ): Result<String> = try {
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        val prompt = """
            Write a crisp, shareable Weekly Growth Digest (under 180 words) for "${profile?.channelName ?: "Creator Studio"}" (${profile?.niche}).
            ${languageDirective(language)}
            Accounts: ${accounts.joinToString { "${it.platform}: ${it.subscribers} subs, ${it.totalViews} views" }}
            Queue: ${posts.count { it.status == "PUBLISHED" }} published, ${posts.count { it.status == "SCHEDULED" }} scheduled, ${posts.count { it.status == "DRAFT" }} drafts.
            Pending fixes: ${audits.count { it.status == "PENDING" }} | Streak: ${profile?.streakDays ?: 0} days.
            End with 1 bold next-week mission.
        """.trimIndent()
        val text = runWithFallback(primary, fallback) { streamText(it, prompt) }
        if (text.isBlank()) Result.failure(IllegalStateException("Empty digest returned."))
        else Result.success(text)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "generateWeeklyDigest failed", e)
        Result.failure(e)
    }

    // ---------------- 10. Real 16:9 AI Thumbnail Generator ----------------

    suspend fun generateThumbnail16x9(prompt: String): Result<Bitmap> = try {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a thumbnail prompt first."))
        }
        val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = thumbnailModel.generateContent(
                "High-CTR YouTube 16:9 cinematic thumbnail, ultra crisp lighting, dramatic contrast, no watermarks: $cleanPrompt"
            )
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }
        if (bitmap != null) {
            Result.success(bitmap)
        } else {
            Result.failure(IllegalStateException("No image was returned by the model. Please refine your prompt and try again."))
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Thumbnail generation timed out", e)
        Result.failure(IllegalStateException("Image generation timed out after 60 seconds. Please retry."))
    } catch (e: QuotaExceededException) {
        Log.e(TAG, "Thumbnail quota exceeded", e)
        Result.failure(IllegalStateException("Image generation quota exceeded (image generation requires a Firebase Blaze plan or available quota)."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Thumbnail generation failed", e)
        Result.failure(IllegalStateException(e.localizedMessage ?: "Thumbnail generation failed."))
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
}
