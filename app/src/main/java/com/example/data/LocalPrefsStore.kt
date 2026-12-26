package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "creator_pilot_local_prefs"
)

data class LocalStudioPrefs(
    val geminiApiKey: String = "",
    val youtubeApiKey: String = "",
    val youtubeHandleOrId: String = "",
    val lastMonitorCheckMs: Long = 0L,
    val monitorAlertNotifications: Boolean = true,
    val oauthServerUrl: String = ""
)

class LocalPrefsStore(private val context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("optional_gemini_api_key")
        val YT_API_KEY = stringPreferencesKey("youtube_data_api_v3_key")
        val YT_HANDLE_OR_ID = stringPreferencesKey("youtube_handle_or_channel_id")
        val LAST_MONITOR_CHECK = longPreferencesKey("last_monitor_check_ms")
        val MONITOR_NOTIFICATIONS = booleanPreferencesKey("monitor_alert_notifications")
        val OAUTH_SERVER_URL = stringPreferencesKey("oauth_server_url")
    }

    val prefsFlow: Flow<LocalStudioPrefs> = appContext.studioDataStore.data.map { prefs ->
        LocalStudioPrefs(
            geminiApiKey = prefs[Keys.GEMINI_API_KEY].orEmpty(),
            youtubeApiKey = prefs[Keys.YT_API_KEY].orEmpty(),
            youtubeHandleOrId = prefs[Keys.YT_HANDLE_OR_ID].orEmpty(),
            lastMonitorCheckMs = prefs[Keys.LAST_MONITOR_CHECK] ?: 0L,
            monitorAlertNotifications = prefs[Keys.MONITOR_NOTIFICATIONS] ?: true,
            oauthServerUrl = prefs[Keys.OAUTH_SERVER_URL].orEmpty()
        )
    }

    suspend fun saveGeminiApiKey(apiKey: String) {
        appContext.studioDataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY] = apiKey.trim()
        }
    }

    suspend fun saveYouTubeConfig(apiKey: String, handleOrId: String) {
        appContext.studioDataStore.edit { prefs ->
            prefs[Keys.YT_API_KEY] = apiKey.trim()
            prefs[Keys.YT_HANDLE_OR_ID] = handleOrId.trim()
        }
    }

    suspend fun setMonitorNotifications(enabled: Boolean) {
        appContext.studioDataStore.edit { prefs ->
            prefs[Keys.MONITOR_NOTIFICATIONS] = enabled
        }
    }

    suspend fun setLastMonitorCheck(timestampMs: Long) {
        appContext.studioDataStore.edit { prefs ->
            prefs[Keys.LAST_MONITOR_CHECK] = timestampMs
        }
    }

    suspend fun saveOAuthServerUrl(url: String) {
        appContext.studioDataStore.edit { prefs ->
            prefs[Keys.OAUTH_SERVER_URL] = url.trim()
        }
    }
}
