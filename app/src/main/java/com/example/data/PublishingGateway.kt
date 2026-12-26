package com.example.data

import android.content.Context
import com.example.model.ScheduledPost
import com.example.util.ShareHelper

/**
 * Clean publishing boundary so verified server-side OAuth2 connectors
 * (YouTube Data API OAuth2, TikTok Content Posting API, Meta Instagram Graph API)
 * can plug into background auto-upload later without rewriting UI screens.
 */
sealed interface PublishOutcome {
    data class LaunchedSharesheet(val message: String) : PublishOutcome
    data class RequiresOAuthSetup(val message: String) : PublishOutcome
    data class Error(val message: String) : PublishOutcome
}

interface PublishingGateway {
    val supportsSilentBackgroundUpload: Boolean
    fun publishPost(context: Context, post: ScheduledPost): PublishOutcome
}

class NativeSharesheetPublishingGateway : PublishingGateway {
    override val supportsSilentBackgroundUpload: Boolean = false

    override fun publishPost(context: Context, post: ScheduledPost): PublishOutcome {
        return try {
            ShareHelper.sharePostWithVideo(context, post)
            PublishOutcome.LaunchedSharesheet(
                "Opened Android Sharesheet with caption & tags copied."
            )
        } catch (e: Exception) {
            PublishOutcome.Error(e.localizedMessage ?: "Failed to launch Sharesheet.")
        }
    }
}
