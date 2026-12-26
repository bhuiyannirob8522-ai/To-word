package com.example.data

import android.content.Context
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow

class VibeKeyRepository(context: Context) {
    private val appContext = context.applicationContext
    private val aiService = GeminiTransformerService()
    private val historyDao = VibeKeyDatabase.getInstance(appContext).historyDao()
    val settingsStore = SettingsStore(appContext)

    val historyFlow: Flow<List<TransformHistoryEntity>> = historyDao.observeRecent()
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun transformAndRecord(
        inputText: String,
        style: TranslateStyle
    ): TransformResult {
        val result = aiService.transform(inputText = inputText, style = style)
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
        return aiService.explainInBangla(inputText)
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
