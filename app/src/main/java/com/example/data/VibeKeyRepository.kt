package com.example.data

import android.content.Context
import com.example.ensureFirebaseInitialized
import com.example.ensureReleaseAppCheckInstalled
import com.example.ui.theme.DefaultBanglaMode
import com.example.ui.theme.HapticStrength
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

private const val ENGINE_PERSONAL_KEY = "Personal API Key"
private const val ENGINE_FIREBASE_AI = "Firebase AI Logic"

class VibeKeyRepository(context: Context) {
    private val appContext = context.applicationContext
    private val firebaseAiService = GeminiTransformerService()
    private val directRestClient = GeminiDirectRestClient()
    private val historyDao = VibeKeyDatabase.getInstance(appContext).historyDao()
    val settingsStore = SettingsStore(appContext)

    val historyFlow: Flow<List<TransformHistoryEntity>> = historyDao.observeRecent()
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun getActivePersonalApiKey(): String = settingsStore.personalApiKeyFlow.first().trim()

    suspend fun isUsingPersonalApiKey(): Boolean = getActivePersonalApiKey().isNotEmpty()

    suspend fun transformAndRecord(
        inputText: String,
        style: TranslateStyle
    ): TransformResult {
        val personalKey = getActivePersonalApiKey()
        val usingPersonal = personalKey.isNotEmpty()
        val engineLabel = if (usingPersonal) ENGINE_PERSONAL_KEY else ENGINE_FIREBASE_AI

        val result = try {
            if (usingPersonal) {
                directRestClient.transform(inputText = inputText, style = style, apiKey = personalKey)
            } else {
                if (!ensureFirebaseInitialized(appContext)) {
                    throw IllegalStateException(
                        "AI config missing in this APK. Add a personal Gemini API key in Settings or rebuild with GOOGLE_SERVICES_JSON."
                    )
                }
                ensureReleaseAppCheckInstalled(appContext)
                firebaseAiService.transform(inputText = inputText, style = style)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppDiagnostics.recordError(engineLabel, e.localizedMessage.orEmpty(), usingPersonal)
            throw e
        }

        AppDiagnostics.recordSuccess(engineLabel, result.latencyMs)
        historyDao.insert(
            TransformHistoryEntity(
                inputText = inputText.trim(),
                outputText = result.output,
                modeWire = result.mode.wireValue,
                intensityWire = style.wireValue,
                rawJson = result.rawJson,
                latencyMs = result.latencyMs
            )
        )
        return result
    }

    suspend fun explainInBangla(inputText: String): BanglaExplainResult {
        val personalKey = getActivePersonalApiKey()
        val usingPersonal = personalKey.isNotEmpty()
        val engineLabel = if (usingPersonal) ENGINE_PERSONAL_KEY else ENGINE_FIREBASE_AI

        return try {
            val res = if (usingPersonal) {
                directRestClient.explainInBangla(inputText = inputText, apiKey = personalKey)
            } else {
                if (!ensureFirebaseInitialized(appContext)) {
                    throw IllegalStateException(
                        "AI config missing in this APK. Add a personal Gemini API key in Settings or rebuild with GOOGLE_SERVICES_JSON."
                    )
                }
                ensureReleaseAppCheckInstalled(appContext)
                firebaseAiService.explainInBangla(inputText)
            }
            AppDiagnostics.recordSuccess(engineLabel, res.latencyMs)
            res
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppDiagnostics.recordError(engineLabel, e.localizedMessage.orEmpty(), usingPersonal)
            throw e
        }
    }

    suspend fun testConnection(candidateKeyOverride: String? = null): ConnectionTestState {
        val personalKey = candidateKeyOverride?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: getActivePersonalApiKey()
        val usingPersonal = personalKey.isNotEmpty()
        val engineLabel = if (usingPersonal) ENGINE_PERSONAL_KEY else ENGINE_FIREBASE_AI

        return try {
            val res = if (usingPersonal) {
                directRestClient.transform("ami valo achi", TranslateStyle.NORMAL, personalKey)
            } else {
                if (!ensureFirebaseInitialized(appContext)) {
                    val msg = "Firebase config missing in this APK (google-services.json absent)."
                    AppDiagnostics.recordError(engineLabel, msg, false)
                    return ConnectionTestState.Failure(
                        message = msg,
                        hint = AppDiagnostics.friendlyErrorHint(msg, false)
                    )
                }
                ensureReleaseAppCheckInstalled(appContext)
                firebaseAiService.transform("ami valo achi", TranslateStyle.NORMAL)
            }
            AppDiagnostics.recordSuccess(engineLabel, res.latencyMs)
            ConnectionTestState.Success(
                sampleOutput = res.output,
                latencyMs = res.latencyMs,
                engineLabel = engineLabel
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Connection test failed."
            AppDiagnostics.recordError(engineLabel, msg, usingPersonal)
            ConnectionTestState.Failure(
                message = msg,
                hint = AppDiagnostics.friendlyErrorHint(msg, usingPersonal)
            )
        }
    }

    suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun setDefaultStyle(style: TranslateStyle) {
        settingsStore.setDefaultStyle(style)
    }

    suspend fun setAutoTransform(enabled: Boolean) {
        settingsStore.setAutoTransform(enabled)
    }

    suspend fun setShowJsonPreview(enabled: Boolean) {
        settingsStore.setShowJsonPreview(enabled)
    }

    suspend fun setDebounceMs(debounceMs: Long) {
        settingsStore.setDebounceMs(debounceMs)
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        settingsStore.setThemePreference(theme)
    }

    suspend fun setThemePreset(presetId: String) {
        settingsStore.setThemePreset(presetId)
    }

    suspend fun setAccentId(accentId: String) {
        settingsStore.setAccentId(accentId)
    }

    suspend fun setHapticStrength(strength: HapticStrength) {
        settingsStore.setHapticStrength(strength)
    }

    suspend fun setKeySoundEnabled(enabled: Boolean) {
        settingsStore.setKeySoundEnabled(enabled)
    }

    suspend fun setKeyPopupEnabled(enabled: Boolean) {
        settingsStore.setKeyPopupEnabled(enabled)
    }

    suspend fun setDefaultBanglaMode(mode: DefaultBanglaMode) {
        settingsStore.setDefaultBanglaMode(mode)
    }

    suspend fun setPersonalApiKey(rawKey: String) {
        settingsStore.setPersonalApiKey(rawKey)
    }

    suspend fun clearPersonalApiKey() {
        settingsStore.clearPersonalApiKey()
    }

    companion object {
        @Volatile
        private var instance: VibeKeyRepository? = null

        fun getInstance(context: Context): VibeKeyRepository {
            return instance ?: synchronized(this) {
                instance ?: VibeKeyRepository(context).also { instance = it }
            }
        }
    }
}
