package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.ChecklistResult
import com.example.model.ScheduledPost
import com.example.model.SelectedVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object VideoHelper {

    suspend fun inspectVideo(context: Context, uri: Uri): SelectedVideo = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var fileName = "creator_video.mp4"
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) fileName = cursor.getString(idx) ?: fileName
                }
            }
        } catch (_: Exception) {
        }

        var durationMs = 0L
        var frame: Bitmap? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val rawFrame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            if (rawFrame != null) {
                val maxDim = 640
                val scale = minOf(maxDim.toFloat() / rawFrame.width, maxDim.toFloat() / rawFrame.height, 1f)
                frame = Bitmap.createScaledBitmap(
                    rawFrame,
                    (rawFrame.width * scale).toInt().coerceAtLeast(1),
                    (rawFrame.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        SelectedVideo(
            uriString = uri.toString(),
            displayName = fileName,
            durationMs = durationMs,
            thumbnailBitmap = frame
        )
    }

    fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60
        val secs = totalSec % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun formatCount(value: Long): String = when {
        value >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", value / 1_000_000_000.0)
        value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        value >= 1_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        else -> value.toString()
    }

    /**
     * Parses natural-language English & Roman Urdu / Hinglish schedule phrases
     * (e.g., "Raat 10 bajy", "Tomorrow 8:30 PM", "Subah 9 baje") into exact epoch millis.
     */
    fun parseScheduleTime(rawText: String, nowMs: Long = System.currentTimeMillis()): Pair<Long, String> {
        val lower = rawText.lowercase(Locale.US)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }

        val isTomorrow = "kal" in lower || "tomorrow" in lower
        val isNight = "raat" in lower || "night" in lower || "sham" in lower || "evening" in lower || "pm" in lower
        val isMorning = "subah" in lower || "morning" in lower || "am" in lower

        val timeRegex = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm|baje|bajy|bje)?""")
        val match = timeRegex.find(lower)
        if (match != null) {
            var hour = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 21
            val minute = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            val suffix = match.groupValues[3]
            if (suffix == "pm" || (isNight && hour in 1..11)) {
                if (hour < 12) hour += 12
            } else if (suffix == "am" || isMorning) {
                if (hour == 12) hour = 0
            }
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            if (isTomorrow) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            } else if (cal.timeInMillis <= nowMs + 60_000L) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        } else {
            // Default to next prime-time 9:00 PM slot
            cal.set(Calendar.HOUR_OF_DAY, 21)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            if (cal.timeInMillis <= nowMs + 60_000L) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val dayPrefix = when {
            cal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR) &&
                cal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) -> "Today"
            else -> SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(cal.timeInMillis))
        }
        val timeLabel = SimpleDateFormat("h:mm a", Locale.US).format(Date(cal.timeInMillis))
        return cal.timeInMillis to "$dayPrefix, $timeLabel"
    }

    /**
     * Hashtag Safety & Copyright Pre-Upload Checklist evaluator.
     */
    fun evaluatePreUploadChecklist(
        title: String,
        description: String,
        tags: List<String>,
        hasAiDisclosure: Boolean,
        hasEndScreenCta: Boolean
    ): ChecklistResult {
        val warnings = mutableListOf<String>()
        val passed = mutableListOf<String>()
        var score = 100

        val bannedOrSpammy = listOf("sub4sub", "follow4follow", "like4like", "freeviews", "f4f", "l4l")
        val foundSpam = tags.filter { tag -> bannedOrSpammy.any { it in tag.lowercase(Locale.US) } }
        if (foundSpam.isNotEmpty()) {
            warnings += "Spammy/flagged hashtags detected: ${foundSpam.joinToString()}"
            score -= 20
        } else {
            passed += "No banned or spammy hashtags detected"
        }

        if (title.length < 20) {
            warnings += "Title is short (${title.length} chars). Aim for 40–70 chars for higher CTR."
            score -= 15
        } else if (title.length > 90) {
            warnings += "Title may truncate on mobile (${title.length} chars)."
            score -= 10
        } else {
            passed += "Optimal mobile-friendly title length (${title.length} chars)"
        }

        val allCapsRatio = title.filter { it.isLetter() }.let { letters ->
            if (letters.isEmpty()) 0f else letters.count { it.isUpperCase() }.toFloat() / letters.length
        }
        if (allCapsRatio > 0.7f && title.length > 10) {
            warnings += "Excessive ALL CAPS can look like clickbait."
            score -= 10
        } else {
            passed += "Clean casing with low clickbait risk"
        }

        if (tags.size < 8) {
            warnings += "Only ${tags.size} tags added — add 10–15 targeted tags."
            score -= 10
        } else {
            passed += "Strong tag coverage (${tags.size} tags)"
        }

        if (description.trim().length < 80) {
            warnings += "Description is thin. Add hook keywords + links + CTA."
            score -= 10
        } else {
            passed += "Rich SEO description ready"
        }

        if (hasAiDisclosure) {
            passed += "Altered/AI & sponsor disclosure checked"
        } else {
            warnings += "Confirm AI-generated or paid promotion disclosure before publishing."
            score -= 5
        }

        if (hasEndScreenCta) {
            passed += "End-screen / pinned comment CTA confirmed"
        } else {
            warnings += "Add an end-screen or pinned comment CTA to boost session watch time."
            score -= 5
        }

        return ChecklistResult(
            score = score.coerceIn(0, 100),
            warnings = warnings,
            passed = passed
        )
    }

    fun exportPostsAsCsv(posts: List<ScheduledPost>): String = buildString {
        appendLine("Platform,Status,Scheduled,Title,Tags,ChecklistScore")
        posts.forEach { p ->
            val safeTitle = p.title.replace("\"", "\"\"")
            val safeTags = p.tags.joinToString(" | ").replace("\"", "\"\"")
            appendLine("\"${p.platform}\",\"${p.status}\",\"${p.scheduledLabel}\",\"$safeTitle\",\"$safeTags\",${p.checklistScore}")
        }
    }

    fun exportPostsAsJson(posts: List<ScheduledPost>): String {
        val arr = JSONArray()
        posts.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("platform", p.platform)
                    put("status", p.status)
                    put("scheduledLabel", p.scheduledLabel)
                    put("title", p.title)
                    put("description", p.description)
                    put("tags", JSONArray(p.tags))
                    put("tiktokCaption", p.tiktokCaption)
                    put("instagramCaption", p.instagramCaption)
                    put("checklistScore", p.checklistScore)
                }
            )
        }
        return arr.toString(2)
    }
}
