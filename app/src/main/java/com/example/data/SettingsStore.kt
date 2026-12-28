package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.DefaultBanglaMode
import com.example.ui.theme.HapticStrength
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
        val THEME_PRESET = stringPreferencesKey("theme_preset_id")
        val ACCENT_ID = stringPreferencesKey("accent_id")
        val HAPTIC_STRENGTH = stringPreferencesKey("haptic_strength")
        val KEY_SOUND_ENABLED = booleanPreferencesKey("key_sound_enabled")
        val KEY_POPUP_ENABLED = booleanPreferencesKey("key_popup_enabled")
        val DEFAULT_BANGLA_MODE = stringPreferencesKey("default_bangla_mode")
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
        val presetId = prefs[Keys.THEME_PRESET] ?: "slate"
        val accentId = prefs[Keys.ACCENT_ID] ?: "sky"
        val haptic = HapticStrength.fromWire(prefs[Keys.HAPTIC_STRENGTH] ?: HapticStrength.LIGHT.wireValue)
        val keySound = prefs[Keys.KEY_SOUND_ENABLED] ?: false
        val keyPopup = prefs[Keys.KEY_POPUP_ENABLED] ?: true
        val banglaMode = DefaultBanglaMode.fromWire(
            prefs[Keys.DEFAULT_BANGLA_MODE] ?: DefaultBanglaMode.PROBHAT.wireValue
        )
        val decryptedKey = SecureApiKeyCipher.decrypt(prefs[Keys.PERSONAL_API_KEY_ENC].orEmpty())

        AppSettings(
            defaultStyle = style,
            autoTransform = prefs[Keys.AUTO_TRANSFORM] ?: false,
            showJsonPreview = prefs[Keys.SHOW_JSON_PREVIEW] ?: false,
            debounceMs = debounce,
            themePreference = theme,
            themePresetId = presetId,
            accentId = accentId,
            hapticStrength = haptic,
            keySoundEnabled = keySound,
            keyPopupEnabled = keyPopup,
            defaultBanglaMode = banglaMode,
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

    suspend fun setThemePreset(presetId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = presetId
            // Keep themePreference aligned with chosen preset so the change shows immediately.
            prefs[Keys.THEME_PREF] = if (presetId == "pearl") {
                ThemePreference.LIGHT.name
            } else {
                ThemePreference.DARK.name
            }
        }
    }

    suspend fun setAccentId(accentId: String) {
        dataStore.edit { it[Keys.ACCENT_ID] = accentId }
    }

    suspend fun setHapticStrength(strength: HapticStrength) {
        dataStore.edit { it[Keys.HAPTIC_STRENGTH] = strength.wireValue }
    }

    suspend fun setKeySoundEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.KEY_SOUND_ENABLED] = enabled }
    }

    suspend fun setKeyPopupEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.KEY_POPUP_ENABLED] = enabled }
    }

    suspend fun setDefaultBanglaMode(mode: DefaultBanglaMode) {
        dataStore.edit { it[Keys.DEFAULT_BANGLA_MODE] = mode.wireValue }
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
