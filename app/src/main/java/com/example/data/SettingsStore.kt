package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vibeKeyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vibekey_settings"
)

class SettingsStore(context: Context) {
    private val dataStore = context.applicationContext.vibeKeyDataStore

    private object Keys {
        val DEFAULT_STYLE = stringPreferencesKey("default_intensity")
        val AUTO_TRANSFORM = booleanPreferencesKey("auto_transform")
        val SHOW_JSON_PREVIEW = booleanPreferencesKey("show_json_preview")
        val DEBOUNCE_MS = longPreferencesKey("debounce_ms")
        val THEME_PREF = stringPreferencesKey("theme_preference")
        val PERSONAL_API_KEY_ENC = stringPreferencesKey("personal_api_key_enc")
    }

    val personalApiKeyFlow: Flow<String> = dataStore.data.map { prefs ->
        val encoded = prefs[Keys.PERSONAL_API_KEY_ENC].orEmpty()
        SecureApiKeyCipher.decrypt(encoded)
    }

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        val style = TranslateStyle.fromWire(
            prefs[Keys.DEFAULT_STYLE] ?: TranslateStyle.GEN_Z.wireValue
        )
        val theme = runCatching {
            ThemePreference.valueOf(prefs[Keys.THEME_PREF] ?: ThemePreference.DARK.name)
        }.getOrDefault(ThemePreference.DARK)
        val debounce = (prefs[Keys.DEBOUNCE_MS] ?: 650L).coerceIn(300L, 1500L)
        val decryptedKey = SecureApiKeyCipher.decrypt(prefs[Keys.PERSONAL_API_KEY_ENC].orEmpty())

        AppSettings(
            defaultStyle = style,
            autoTransform = prefs[Keys.AUTO_TRANSFORM] ?: false,
            showJsonPreview = prefs[Keys.SHOW_JSON_PREVIEW] ?: false,
            debounceMs = debounce,
            themePreference = theme,
            hasPersonalApiKey = decryptedKey.isNotBlank(),
            personalApiKeyMask = SecureApiKeyCipher.maskKey(decryptedKey)
        )
    }

    suspend fun setDefaultStyle(style: TranslateStyle) {
        dataStore.edit { it[Keys.DEFAULT_STYLE] = style.wireValue }
    }

    suspend fun setAutoTransform(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_TRANSFORM] = enabled }
    }

    suspend fun setShowJsonPreview(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_JSON_PREVIEW] = enabled }
    }

    suspend fun setDebounceMs(debounceMs: Long) {
        dataStore.edit { it[Keys.DEBOUNCE_MS] = debounceMs.coerceIn(300L, 1500L) }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        dataStore.edit { it[Keys.THEME_PREF] = theme.name }
    }

    suspend fun setPersonalApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        dataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.PERSONAL_API_KEY_ENC)
            } else {
                prefs[Keys.PERSONAL_API_KEY_ENC] = SecureApiKeyCipher.encrypt(cleaned)
            }
        }
    }

    suspend fun clearPersonalApiKey() {
        dataStore.edit { it.remove(Keys.PERSONAL_API_KEY_ENC) }
    }
}
