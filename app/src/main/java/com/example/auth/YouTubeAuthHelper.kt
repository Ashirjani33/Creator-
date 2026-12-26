package com.example.auth

import android.app.Activity
import android.content.Intent
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope

private const val TAG = "YouTubeAuthHelper"
const val YOUTUBE_READONLY_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"

/**
 * Requests an OAuth2 access token for reading the user's YouTube channel stats and uploads
 * directly inside the app via Google Play Services AuthorizationClient (no manual API key required).
 */
fun requestYouTubeAuthorization(
    activity: Activity,
    onTokenReady: (String) -> Unit,
    onResolutionNeeded: (IntentSenderRequest) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(YOUTUBE_READONLY_SCOPE)))
            .build()

        Identity.getAuthorizationClient(activity)
            .authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val pendingIntent = result.pendingIntent
                    if (pendingIntent != null) {
                        val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                        onResolutionNeeded(intentSenderRequest)
                    } else {
                        onError("Could not open YouTube account picker. Please try again.")
                    }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        onTokenReady(token)
                    } else {
                        onError("No YouTube access token returned. Please select your Google account and grant permission.")
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "YouTube authorization request failed", e)
                onError(mapYouTubeAuthError(e))
            }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to launch YouTube AuthorizationClient", e)
        onError(mapYouTubeAuthError(e))
    }
}

fun handleYouTubeAuthorizationResult(
    activity: Activity,
    resultCode: Int,
    data: Intent?,
    onTokenReady: (String) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit
) {
    if (resultCode != Activity.RESULT_OK || data == null) {
        onCancelled()
        return
    }
    try {
        val authResult = Identity.getAuthorizationClient(activity)
            .getAuthorizationResultFromIntent(data)
        val token = authResult.accessToken
        if (!token.isNullOrBlank()) {
            onTokenReady(token)
        } else {
            onError("YouTube permission completed without an access token. Please try again.")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed parsing YouTube authorization result", e)
        onError(mapYouTubeAuthError(e))
    }
}

fun clearCachedYouTubeToken(activity: Activity, token: String, onDone: () -> Unit = {}) {
    if (token.isBlank()) {
        onDone()
        return
    }
    try {
        Identity.getAuthorizationClient(activity)
            .clearToken(ClearTokenRequest.builder().setToken(token).build())
            .addOnCompleteListener { onDone() }
    } catch (_: Exception) {
        onDone()
    }
}

private fun mapYouTubeAuthError(e: Exception): String {
    val apiCode = (e as? ApiException)?.statusCode
    val raw = e.localizedMessage.orEmpty()
    val lower = raw.lowercase()
    return when {
        apiCode == 10 || "developer_error" in lower ->
            "YouTube OAuth signing mismatch (SHA-1). Run from AI Studio preview or register your APK's SHA-1 fingerprint in Google Cloud Console."
        apiCode == 12501 || "cancel" in lower ->
            "YouTube account selection cancelled."
        apiCode == 7 || "network" in lower ->
            "Network error while connecting to YouTube. Check internet and retry."
        "consent" in lower || "access_denied" in lower ->
            "Permission denied. Allow YouTube read access so CreatorPilot can load your channel stats."
        else -> raw.ifBlank { "Unable to connect YouTube account right now." }
    }
}
