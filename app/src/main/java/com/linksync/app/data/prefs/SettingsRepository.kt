package com.linksync.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "linksync_settings")

data class AppSettings(
    val webAppUrl: String = DEFAULT_WEB_APP_URL,
    val token: String = DEFAULT_TOKEN,
    val geminiApiKey: String = "",
    val autoCaptureEnabled: Boolean = true,
    val lastCapturedUrl: String = ""
) {
    companion object {
        const val DEFAULT_WEB_APP_URL =
            "https://script.google.com/macros/s/AKfycbzfh5Cc-CmA3tjg4hAIglx2oaQ8UukQGBvZzEtBEph5eZIfgIouPMPRUfzKNrzCOr2Q/exec"
        const val DEFAULT_TOKEN = "video123456"
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val WEB_APP_URL = stringPreferencesKey("web_app_url")
        val TOKEN = stringPreferencesKey("token")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val AUTO_CAPTURE_ENABLED = booleanPreferencesKey("auto_capture_enabled")
        val LAST_CAPTURED_URL = stringPreferencesKey("last_captured_url")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            webAppUrl = prefs[Keys.WEB_APP_URL] ?: AppSettings.DEFAULT_WEB_APP_URL,
            token = prefs[Keys.TOKEN] ?: AppSettings.DEFAULT_TOKEN,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY].orEmpty(),
            autoCaptureEnabled = prefs[Keys.AUTO_CAPTURE_ENABLED] ?: true,
            lastCapturedUrl = prefs[Keys.LAST_CAPTURED_URL].orEmpty()
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun saveConnectionSettings(webAppUrl: String, token: String, geminiApiKey: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEB_APP_URL] = webAppUrl.trim()
            prefs[Keys.TOKEN] = token.trim()
            prefs[Keys.GEMINI_API_KEY] = geminiApiKey.trim()
        }
    }

    suspend fun setAutoCaptureEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_CAPTURE_ENABLED] = enabled
        }
    }

    suspend fun setLastCapturedUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_CAPTURED_URL] = url
        }
    }
}
