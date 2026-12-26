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

/**
 * Fetches real live statistics and recent uploads directly from YouTube Data API v3
 * using the creator's optional on-device BYOK API key (never uploaded to Firestore).
 */
class YouTubeApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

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
            val channelBody = executeGet(channelUrl)
            val channelJson = JSONObject(channelBody)
            if (channelJson.has("error")) {
                val msg = channelJson.getJSONObject("error").optString("message", "YouTube API error")
                return@withContext Result.failure(IllegalStateException(msg))
            }
            val items = channelJson.optJSONArray("items")
            if (items == null || items.length() == 0) {
                return@withContext Result.failure(IllegalStateException("Channel not found for '$cleanQuery'. Try your exact @handle or UC... Channel ID."))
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
                fetchRecentVideos(encodedKey, uploadsPlaylistId)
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
                    recentVideos = recentVideos
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchRecentVideos(
        encodedKey: String,
        uploadsPlaylistId: String
    ): List<YouTubeVideoSummary> {
        return try {
            val playlistUrl =
                "https://www.googleapis.com/youtube/v3/playlistItems?part=snippet&maxResults=8&playlistId=${
                    URLEncoder.encode(uploadsPlaylistId, "UTF-8")
                }&key=$encodedKey"
            val playlistJson = JSONObject(executeGet(playlistUrl))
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
                }&key=$encodedKey"
            val videosJson = JSONObject(executeGet(videosUrl))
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

    private fun executeGet(url: String): String {
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errorMsg = try {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                } catch (_: Exception) {
                    null
                }
                throw IllegalStateException(errorMsg ?: "HTTP ${response.code} from YouTube API")
            }
            return body
        }
    }
}
