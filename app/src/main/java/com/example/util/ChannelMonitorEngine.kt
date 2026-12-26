package com.example.util

import com.example.model.AssistantLanguage
import com.example.model.AuditItem
import com.example.model.CreatorProfile
import com.example.model.ScheduledPost
import com.example.model.SocialAccount
import com.example.model.YouTubeLiveStats

/**
 * Proactive 24/7 studio health monitor ("har waqt channel or accounts ko dekhta rahy").
 * Immediately flags real issues detected across connected accounts, live YouTube API stats,
 * posting queue gaps, and weak SEO checklists.
 */
object ChannelMonitorEngine {

    fun scanForIssues(
        profile: CreatorProfile?,
        accounts: List<SocialAccount>,
        posts: List<ScheduledPost>,
        existingAudits: List<AuditItem>,
        liveStats: YouTubeLiveStats?,
        language: AssistantLanguage
    ): List<AuditItem> {
        val pendingTitles = existingAudits
            .filter { it.status == "PENDING" }
            .map { it.title.lowercase() }
            .toSet()
        val workspaceId = profile?.activeWorkspaceId ?: "ws_main"
        val isHinglish = language == AssistantLanguage.HINGLISH
        val found = mutableListOf<AuditItem>()

        fun addIfNew(
            platform: String,
            title: String,
            issue: String,
            fix: String,
            severity: String,
            impact: String,
            target: String,
            value: String
        ) {
            if (title.lowercase() in pendingTitles) return
            found += AuditItem(
                workspaceId = workspaceId,
                platform = platform,
                title = title,
                issueMessage = issue,
                fixSuggestion = fix,
                severity = severity,
                impactLabel = impact,
                status = "PENDING",
                source = "LIVE_MONITOR",
                actionTarget = target,
                actionValue = value
            )
        }

        // 1. Missing handles on connected accounts
        accounts.forEach { acc ->
            if (acc.handle.isBlank()) {
                addIfNew(
                    platform = acc.platform,
                    title = "Connect ${acc.platform.lowercase().replaceFirstChar { it.uppercase() }} handle",
                    issue = if (isHinglish)
                        "Sir, aapka ${acc.platform} handle abhi khaali hai — iske bina AI exact account monitoring nahi kar sakta."
                    else
                        "Sir, your ${acc.platform} handle is empty. Add it so monitoring stays aligned across platforms.",
                    fix = if (isHinglish)
                        "Accounts tab mein ja kar apna exact @handle add karein."
                    else
                        "Add your exact @handle in the Accounts tab.",
                    severity = "HIGH_IMPACT",
                    impact = "Full Sync",
                    target = "accounts",
                    value = acc.platform
                )
            }
            if (acc.bioNote.isBlank() && acc.handle.isNotBlank()) {
                addIfNew(
                    platform = acc.platform,
                    title = "Add bio hook on ${acc.platform.lowercase().replaceFirstChar { it.uppercase() }}",
                    issue = if (isHinglish)
                        "Sir, ${acc.handle} ke bio notes khaali hain — clear bio hook se profile-to-follow rate barhta hai."
                    else
                        "Sir, bio notes for ${acc.handle} are empty. A clear value proposition lifts follower conversion.",
                    fix = if (isHinglish)
                        "Ek short keyword-rich niche bio apply karein."
                    else
                        "Apply a punchy keyword-rich niche bio.",
                    severity = "RECOMMENDED",
                    impact = "+12% Follows",
                    target = "bioNote",
                    value = "Daily ${profile?.niche ?: "creator"} tips, honest reviews & viral breakdowns."
                )
            }
        }

        // 2. Empty upcoming schedule alert
        val scheduledCount = posts.count { it.status == "SCHEDULED" }
        if (scheduledCount == 0) {
            addIfNew(
                platform = "ALL",
                title = "Upload queue is empty",
                issue = if (isHinglish)
                    "Sir, abhi aapki queue mein koi scheduled video nahi hai. Gap aane se algorithm reach drop hoti hai."
                else
                    "Sir, you have zero scheduled uploads right now. Posting gaps hurt algorithmic momentum.",
                fix = if (isHinglish)
                    "AI Studio ya Chat mein video bhej kar aaj raat 9:00 PM slot book karein."
                else
                    "Generate a launch pack or send a video in chat to lock tonight's 9:00 PM slot.",
                severity = "HIGH_IMPACT",
                impact = "+25% Consistency",
                target = "schedule",
                value = "Today, 9:00 PM"
            )
        }

        // 3. Overdue scheduled posts alert
        val now = System.currentTimeMillis()
        posts.filter { it.status == "SCHEDULED" && it.scheduledAtEpochMs in 1 until (now - 10 * 60_000L) }
            .take(2)
            .forEach { overdue ->
                addIfNew(
                    platform = overdue.platform,
                    title = "Overdue upload: ${overdue.title.take(36)}",
                    issue = if (isHinglish)
                        "Sir, '${overdue.title}' ka time (${overdue.scheduledLabel}) guzar chuka hai lekin abhi Published mark nahi hui."
                    else
                        "Sir, '${overdue.title}' passed its scheduled slot (${overdue.scheduledLabel}) without being marked published.",
                    fix = if (isHinglish)
                        "Queue tab se abhi Upload / Share Now tap karein ya slot update karein."
                    else
                        "Open Queue to launch Upload / Share Now or reschedule the slot.",
                    severity = "HIGH_IMPACT",
                    impact = "Urgent",
                    target = "queue",
                    value = overdue.id
                )
            }

        // 4. Low SEO checklist alert
        posts.filter { it.status != "PUBLISHED" && it.checklistScore in 1..69 }
            .take(2)
            .forEach { weak ->
                addIfNew(
                    platform = weak.platform,
                    title = "Weak SEO score on draft",
                    issue = if (isHinglish)
                        "Sir, '${weak.title.take(34)}' ka SEO score sirf ${weak.checklistScore}/100 hai — upload se pehle tags aur description strong karein."
                    else
                        "Sir, '${weak.title.take(34)}' scored ${weak.checklistScore}/100. Strengthen tags and description before upload.",
                    fix = if (isHinglish)
                        "Studio tab mein AI Launch Pack run karke 15 tags generate karein."
                    else
                        "Run the AI Launch Pack in Studio to generate 15 targeted tags.",
                    severity = "RECOMMENDED",
                    impact = "+18% CTR",
                    target = "studio",
                    value = weak.title
                )
            }

        // 5. Real YouTube Data API v3 live anomalies
        if (liveStats != null) {
            val missingTagVideos = liveStats.recentVideos.filter { it.tagCount < 5 }
            if (missingTagVideos.isNotEmpty()) {
                val sample = missingTagVideos.first()
                addIfNew(
                    platform = "YOUTUBE",
                    title = "Recent YouTube videos missing tags",
                    issue = if (isHinglish)
                        "Sir, live API scan mein '${sample.title.take(38)}' par sirf ${sample.tagCount} tags mile (${missingTagVideos.size} videos affected)."
                    else
                        "Sir, live YouTube scan found only ${sample.tagCount} tags on '${sample.title.take(38)}' (${missingTagVideos.size} videos low on tags).",
                    fix = if (isHinglish)
                        "Har recent upload par 12–15 searchable tags aur updated description hook lagayein."
                    else
                        "Add 12–15 searchable tags and a stronger first-two-line description hook.",
                    severity = "HIGH_IMPACT",
                    impact = "+20% Search",
                    target = "studio",
                    value = sample.title
                )
            }

            val shortTitles = liveStats.recentVideos.filter { it.title.length < 28 }
            if (shortTitles.isNotEmpty()) {
                addIfNew(
                    platform = "YOUTUBE",
                    title = "YouTube titles too short for CTR",
                    issue = if (isHinglish)
                        "Sir, '${shortTitles.first().title}' title bohat chhota hai. Curiosity ya benefit add karein."
                    else
                        "Sir, '${shortTitles.first().title}' is too short to communicate clear viewer payoff.",
                    fix = if (isHinglish)
                        "Studio ke A/B Title Comparator mein stronger version test karein."
                    else
                        "Test a stronger hook title in Studio's A/B Title Comparator.",
                    severity = "RECOMMENDED",
                    impact = "+15% CTR",
                    target = "studio",
                    value = shortTitles.first().title
                )
            }
        }

        return found
    }
}
