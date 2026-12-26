package com.example.data

import com.example.model.YouTubeLiveStats
import com.example.model.YouTubeVideoSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class YouTubeTokenExpiredException(message: String) : IllegalStateException(message)

/**
 * Fetches real live statistics and recent uploads directly from YouTube Data API v3.
 * Primary path: OAuth2 Bearer access token via in-app Google account picker (NO manual API key needed).
 * Secondary optional path: Creator's on-device BYOK API key (never uploaded to Firestore).
 */
class YouTubeApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * Fetches all YouTube channels (including Brand Accounts) owned/managed by the authorized
     * Google account using the OAuth2 access token — zero manual API key required.
     */
    suspend fun fetchMyChannelsWithToken(accessToken: String): Result<List<YouTubeLiveStats>> =
        withContext(Dispatchers.IO) {
            try {
                val token = accessToken.trim()
                if (token.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("YouTube access token is missing. Please connect again."))
                }
                val url =
                    "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics,contentDetails&mine=true&maxResults=25"
                val body = executeGet(url, bearerToken = token)
                val json = JSONObject(body)
                if (json.has("error")) {
                    val err = json.getJSONObject("error")
                    val code = err.optInt("code", 0)
                    val msg = err.optString("message", "YouTube API error")
                    if (code == 401) {
                        return@withContext Result.failure(YouTubeTokenExpiredException("YouTube session expired. Please reconnect your account."))
                    }
                    return@withContext Result.failure(IllegalStateException(humanizeYouTubeError(code, msg)))
                }
                val items = json.optJSONArray("items")
                if (items == null || items.length() == 0) {
                    return@withContext Result.failure(
                        IllegalStateException("Is Google account par koi YouTube channel nahi mila. Doosra Google/YouTube account select karein.")
                    )
                }

                val channels = buildList {
                    for (i in 0 until items.length()) {
                        val item = items.getJSONObject(i)
                        val channelId = item.optString("id")
                        val snippet = item.optJSONObject("snippet")
                        val stats = item.optJSONObject("statistics")
                        val uploadsId = item.optJSONObject("contentDetails")
                            ?.optJSONObject("relatedPlaylists")
                            ?.optString("uploads")
                            .orEmpty()
                        val title = snippet?.optString("title", "YouTube Channel") ?: "YouTube Channel"
                        val customUrl = snippet?.optString("customUrl").orEmpty()
                        val handle = when {
                            customUrl.startsWith("@") -> customUrl
                            customUrl.isNotBlank() -> "@$customUrl"
                            else -> "@${title.replace(" ", "").take(20)}"
                        }
                        // Preload recent videos immediately for the primary/single channel (or up to 2 channels)
                        val recent = if (uploadsId.isNotBlank() && (items.length() == 1 || i < 2)) {
                            fetchRecentVideos(uploadsId, bearerToken = token, encodedKey = null)
                        } else {
                            emptyList()
                        }
                        add(
                            YouTubeLiveStats(
                                channelId = channelId,
                                title = title,
                                handle = handle,
                                subscribers = stats?.optString("subscriberCount", "0")?.toLongOrNull() ?: 0L,
                                totalViews = stats?.optString("viewCount", "0")?.toLongOrNull() ?: 0L,
                                videoCount = stats?.optString("videoCount", "0")?.toLongOrNull() ?: 0L,
                                recentVideos = recent,
                                uploadsPlaylistId = uploadsId
                            )
                        )
                    }
                }
                Result.success(channels)
            } catch (e: YouTubeTokenExpiredException) {
                Result.failure(e)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchRecentVideosWithToken(
        accessToken: String,
        uploadsPlaylistId: String
    ): List<YouTubeVideoSummary> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank() || uploadsPlaylistId.isBlank()) return@withContext emptyList()
        fetchRecentVideos(uploadsPlaylistId, bearerToken = accessToken.trim(), encodedKey = null)
    }

    /**
     * Optional manual API key fallback (only used if the user expands Advanced Settings).
     */
    suspend fun fetchChannelStats(
        apiKey: String,
        handleOrChannelId: String
    ): Result<YouTubeLiveStats> = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            val cleanQuery = handleOrChannelId.trim()
            if (cleanKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Enter your YouTube Data API v3 key first."))
            }
            if (cleanQuery.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Enter your YouTube @handle or Channel ID (UC...)."))
            }

            val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
            val channelParam = when {
                cleanQuery.startsWith("UC") && cleanQuery.length >= 20 ->
                    "id=${URLEncoder.encode(cleanQuery, "UTF-8")}"
                cleanQuery.startsWith("@") ->
                    "forHandle=${URLEncoder.encode(cleanQuery, "UTF-8")}"
                else ->
                    "forHandle=${URLEncoder.encode("@$cleanQuery", "UTF-8")}"
            }

            val channelUrl =
                "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics,contentDetails&$channelParam&key=$encodedKey"
            val channelBody = executeGet(channelUrl, bearerToken = null)
            val channelJson = JSONObject(channelBody)
            if (channelJson.has("error")) {
                val err = channelJson.getJSONObject("error")
                return@withContext Result.failure(
                    IllegalStateException(humanizeYouTubeError(err.optInt("code"), err.optString("message", "YouTube API error")))
                )
            }
            val items = channelJson.optJSONArray("items")
            if (items == null || items.length() == 0) {
                return@withContext Result.failure(
                    IllegalStateException("Channel not found for '$cleanQuery'. Try your exact @handle or UC... Channel ID.")
                )
            }

            val item = items.getJSONObject(0)
            val channelId = item.getString("id")
            val snippet = item.optJSONObject("snippet")
            val stats = item.optJSONObject("statistics")
            val uploadsPlaylistId = item.optJSONObject("contentDetails")
                ?.optJSONObject("relatedPlaylists")
                ?.optString("uploads")
                .orEmpty()

            val recentVideos = if (uploadsPlaylistId.isNotBlank()) {
                fetchRecentVideos(uploadsPlaylistId, bearerToken = null, encodedKey = encodedKey)
            } else {
                emptyList()
            }

            Result.success(
                YouTubeLiveStats(
                    channelId = channelId,
                    title = snippet?.optString("title", cleanQuery) ?: cleanQuery,
                    handle = snippet?.optString("customUrl", cleanQuery) ?: cleanQuery,
                    subscribers = stats?.optString("subscriberCount", "0")?.toLongOrNull() ?: 0L,
                    totalViews = stats?.optString("viewCount", "0")?.toLongOrNull() ?: 0L,
                    videoCount = stats?.optString("videoCount", "0")?.toLongOrNull() ?: 0L,
                    recentVideos = recentVideos,
                    uploadsPlaylistId = uploadsPlaylistId
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchRecentVideos(
        uploadsPlaylistId: String,
        bearerToken: String?,
        encodedKey: String?
    ): List<YouTubeVideoSummary> {
        return try {
            val authSuffix = if (!encodedKey.isNullOrBlank()) "&key=$encodedKey" else ""
            val playlistUrl =
                "https://www.googleapis.com/youtube/v3/playlistItems?part=snippet&maxResults=10&playlistId=${
                    URLEncoder.encode(uploadsPlaylistId, "UTF-8")
                }$authSuffix"
            val playlistJson = JSONObject(executeGet(playlistUrl, bearerToken = bearerToken))
            val items = playlistJson.optJSONArray("items") ?: return emptyList()
            val videoIds = mutableListOf<String>()
            for (i in 0 until items.length()) {
                val vidId = items.getJSONObject(i)
                    .optJSONObject("snippet")
                    ?.optJSONObject("resourceId")
                    ?.optString("videoId")
                    .orEmpty()
                if (vidId.isNotBlank()) videoIds.add(vidId)
            }
            if (videoIds.isEmpty()) return emptyList()

            val videosUrl =
                "https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics&id=${
                    URLEncoder.encode(videoIds.joinToString(","), "UTF-8")
                }$authSuffix"
            val videosJson = JSONObject(executeGet(videosUrl, bearerToken = bearerToken))
            val vItems = videosJson.optJSONArray("items") ?: return emptyList()
            buildList {
                for (i in 0 until vItems.length()) {
                    val v = vItems.getJSONObject(i)
                    val s = v.optJSONObject("snippet")
                    val st = v.optJSONObject("statistics")
                    val tagsArr = s?.optJSONArray("tags")
                    add(
                        YouTubeVideoSummary(
                            videoId = v.optString("id"),
                            title = s?.optString("title", "Untitled") ?: "Untitled",
                            publishedAt = s?.optString("publishedAt", "").orEmpty(),
                            viewCount = st?.optString("viewCount", "0")?.toLongOrNull() ?: 0L,
                            likeCount = st?.optString("likeCount", "0")?.toLongOrNull() ?: 0L,
                            tagCount = tagsArr?.length() ?: 0
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun executeGet(url: String, bearerToken: String?): String {
        val builder = Request.Builder().url(url).get()
        if (!bearerToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearerToken")
        }
        client.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errorMsg = try {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                } catch (_: Exception) {
                    null
                }
                if (response.code == 401) {
                    throw YouTubeTokenExpiredException("YouTube session expired. Please reconnect your account.")
                }
                throw IllegalStateException(
                    humanizeYouTubeError(response.code, errorMsg ?: "HTTP ${response.code} from YouTube")
                )
            }
            return body
        }
    }

    private fun humanizeYouTubeError(code: Int, rawMessage: String): String {
        val lower = rawMessage.lowercase()
        return when {
            code == 403 && ("not been used" in lower || "disabled" in lower || "accessnotconfigured" in lower) ->
                "YouTube Data API v3 is not enabled on the Google Cloud project yet. Enable 'YouTube Data API v3' once in Google Cloud Console (no API key needed in the app!)."
            code == 403 && ("insufficient" in lower || "scope" in lower) ->
                "YouTube read permission missing. Tap Connect YouTube and approve channel access."
            code == 403 && "quota" in lower ->
                "Daily YouTube API quota reached. Please try again later."
            else -> rawMessage.ifBlank { "HTTP $code from YouTube API" }
        }
    }
}
