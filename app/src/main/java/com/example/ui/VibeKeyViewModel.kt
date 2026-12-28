package com.example.ui

import android.app.Application
import android.content.Context
import android.provider.Settings
import android.util.Log
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiDiagnosticsSnapshot
import com.example.data.AppDiagnostics
import com.example.data.AppSettings
import com.example.data.ConnectionTestState
import com.example.data.ExplainUiState
import com.example.data.TransformHistoryEntity
import com.example.data.TransformMode
import com.example.data.TransformResult
import com.example.data.TransformUiState
import com.example.data.TranslateStyle
import com.example.data.VibeKeyRepository
import com.example.ime.VibeKeyInputMethodService
import com.example.ime.VibeKeyLensAccessibilityService
import com.example.ui.theme.DefaultBanglaMode
import com.example.ui.theme.HapticStrength
import com.example.ui.theme.ThemePreference
import com.example.ui.theme.VibeThemeCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "VibeKeyViewModel"

enum class HistoryFilter {
    ALL,
    BN_TO_GENZ_EN,
    BN_TO_NORMAL_EN,
    EN_TO_BN
}

data class KeyboardStatus(
    val isEnabled: Boolean = false,
    val isSelected: Boolean = false,
    val isLensEnabled: Boolean = false
)

data class StudioState(
    val inputText: String = "",
    val selectedStyle: TranslateStyle = TranslateStyle.GEN_Z,
    val transformState: TransformUiState = TransformUiState.Idle,
    val showKeybarSimulator: Boolean = false,
    val previousTextForUndo: String? = null,
    val jsonExpandedOverride: Boolean? = null
)

class VibeKeyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = VibeKeyRepository.getInstance(application)

    val settings: StateFlow<AppSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppSettings()
    )

    private val _studioState = MutableStateFlow(StudioState())
    val studioState: StateFlow<StudioState> = _studioState.asStateFlow()

    private val _historySearch = MutableStateFlow("")
    val historySearch: StateFlow<String> = _historySearch.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    val allHistory: StateFlow<List<TransformHistoryEntity>> = repository.historyFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val filteredHistory: StateFlow<List<TransformHistoryEntity>> = combine(
        repository.historyFlow,
        _historySearch,
        _historyFilter
    ) { items, query, filter ->
        val q = query.trim().lowercase()
        items.filter { item ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.BN_TO_GENZ_EN -> item.modeWire == TransformMode.BN_TO_GENZ_EN.wireValue
                HistoryFilter.BN_TO_NORMAL_EN -> item.modeWire == TransformMode.BN_TO_NORMAL_EN.wireValue
                HistoryFilter.EN_TO_BN -> item.modeWire == TransformMode.EN_TO_BN.wireValue
            }
            val matchesQuery = q.isEmpty() ||
                item.inputText.lowercase().contains(q) ||
                item.outputText.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    private val _keyboardStatus = MutableStateFlow(KeyboardStatus())
    val keyboardStatus: StateFlow<KeyboardStatus> = _keyboardStatus.asStateFlow()

    private val _lensPreviewState = MutableStateFlow<ExplainUiState>(ExplainUiState.Idle)
    val lensPreviewState: StateFlow<ExplainUiState> = _lensPreviewState.asStateFlow()

    val diagnostics: StateFlow<AiDiagnosticsSnapshot> = AppDiagnostics.state

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private val _keySaveStatus = MutableStateFlow<String?>(null)
    val keySaveStatus: StateFlow<String?> = _keySaveStatus.asStateFlow()

    private var transformJob: Job? = null
    private var explainJob: Job? = null
    private var debounceJob: Job? = null
    private var testJob: Job? = null
    private var syncedInitialStyle = false

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { prefs ->
                if (!syncedInitialStyle) {
                    syncedInitialStyle = true
                    _studioState.update { it.copy(selectedStyle = prefs.defaultStyle) }
                }
            }
        }
        refreshKeyboardStatus()
    }

    fun onInputChanged(newText: String) {
        _studioState.update { current ->
            current.copy(
                inputText = newText,
                transformState = if (newText.isBlank()) TransformUiState.Idle else current.transformState
            )
        }
        debounceJob?.cancel()
        if (newText.isBlank()) {
            transformJob?.cancel()
            return
        }
        if (settings.value.autoTransform && newText.trim().length >= 3) {
            scheduleAutoTransform(newText)
        }
    }

    fun onStarterSelected(phrase: String) {
        _studioState.update {
            it.copy(
                inputText = phrase,
                previousTextForUndo = null
            )
        }
        debounceJob?.cancel()
        transformNow(phrase, _studioState.value.selectedStyle)
    }

    fun onStyleSelected(style: TranslateStyle) {
        _studioState.update { it.copy(selectedStyle = style) }
        val currentText = _studioState.value.inputText
        if (currentText.isNotBlank() && settings.value.autoTransform) {
            debounceJob?.cancel()
            transformNow(currentText, style)
        }
    }

    fun onTransformClicked() {
        val state = _studioState.value
        val text = state.inputText.trim()
        if (text.isEmpty()) {
            _studioState.update {
                it.copy(transformState = TransformUiState.Error("Type something in Banglish, বাংলা, or English first."))
            }
            return
        }
        debounceJob?.cancel()
        transformNow(text, state.selectedStyle)
    }

    fun onClearInput() {
        debounceJob?.cancel()
        transformJob?.cancel()
        _studioState.update {
            it.copy(
                inputText = "",
                transformState = TransformUiState.Idle,
                previousTextForUndo = null
            )
        }
    }

    fun onSwapOutputToInput() {
        val current = _studioState.value
        val success = current.transformState as? TransformUiState.Success ?: return
        val newInput = success.result.output
        _studioState.update {
            it.copy(
                previousTextForUndo = current.inputText,
                inputText = newInput
            )
        }
        debounceJob?.cancel()
        transformNow(newInput, current.selectedStyle)
    }

    fun onApplyOutputToInputBar() {
        val current = _studioState.value
        val success = current.transformState as? TransformUiState.Success ?: return
        _studioState.update {
            it.copy(
                previousTextForUndo = current.inputText,
                inputText = success.result.output
            )
        }
    }

    fun onUndoApply() {
        val prev = _studioState.value.previousTextForUndo ?: return
        _studioState.update {
            it.copy(
                inputText = prev,
                previousTextForUndo = null
            )
        }
    }

    fun toggleKeybarSimulator() {
        _studioState.update { it.copy(showKeybarSimulator = !it.showKeybarSimulator) }
    }

    fun toggleJsonPreview() {
        val currentVisible = _studioState.value.jsonExpandedOverride ?: settings.value.showJsonPreview
        _studioState.update { it.copy(jsonExpandedOverride = !currentVisible) }
    }

    fun dismissError() {
        if (_studioState.value.transformState is TransformUiState.Error) {
            _studioState.update { it.copy(transformState = TransformUiState.Idle) }
        }
    }

    fun loadFromHistory(item: TransformHistoryEntity) {
        val style = TranslateStyle.fromWire(item.intensityWire)
        val mode = TransformMode.fromWire(item.modeWire)
        val result = TransformResult(
            mode = mode,
            output = item.outputText,
            rawJson = item.rawJson,
            latencyMs = item.latencyMs
        )
        debounceJob?.cancel()
        transformJob?.cancel()
        _studioState.update {
            it.copy(
                inputText = item.inputText,
                selectedStyle = style,
                transformState = TransformUiState.Success(result),
                previousTextForUndo = null
            )
        }
    }

    fun onHistorySearchChanged(query: String) {
        _historySearch.value = query
    }

    fun onHistoryFilterChanged(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun setDefaultStyle(style: TranslateStyle) {
        viewModelScope.launch {
            repository.setDefaultStyle(style)
            _studioState.update { it.copy(selectedStyle = style) }
        }
    }

    fun setAutoTransform(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoTransform(enabled)
        }
    }

    fun setShowJsonPreview(enabled: Boolean) {
        viewModelScope.launch {
            repository.setShowJsonPreview(enabled)
            _studioState.update { it.copy(jsonExpandedOverride = enabled) }
        }
    }

    fun setDebounceMs(ms: Long) {
        viewModelScope.launch {
            repository.setDebounceMs(ms)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            repository.setThemePreference(theme)
        }
    }

    fun setThemePreset(presetId: String) {
        val preset = VibeThemeCatalog.presetById(presetId)
        viewModelScope.launch {
            repository.setThemePreset(preset.id)
            // Keep explicit light/dark preference synced so selecting Frosted or dark presets applies immediately.
            repository.setThemePreference(if (preset.isDark) ThemePreference.DARK else ThemePreference.LIGHT)
        }
    }

    fun setAccentId(accentId: String) {
        viewModelScope.launch {
            repository.setAccentId(accentId)
        }
    }

    fun setHapticStrength(strength: HapticStrength) {
        viewModelScope.launch {
            repository.setHapticStrength(strength)
        }
    }

    fun setKeySoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setKeySoundEnabled(enabled)
        }
    }

    fun setKeyPopupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setKeyPopupEnabled(enabled)
        }
    }

    fun setDefaultBanglaMode(mode: DefaultBanglaMode) {
        viewModelScope.launch {
            repository.setDefaultBanglaMode(mode)
        }
    }

    fun savePersonalApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            _keySaveStatus.value = "Paste a valid Gemini API key first."
            return
        }
        viewModelScope.launch {
            try {
                repository.setPersonalApiKey(cleaned)
                _connectionTestState.value = ConnectionTestState.Idle
                _keySaveStatus.value = "Key encrypted and active for Studio, Keyboard & Lens."
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save encrypted personal API key", e)
                _keySaveStatus.value = e.localizedMessage ?: "Could not save key securely on this device."
            }
        }
    }

    fun clearPersonalApiKey() {
        viewModelScope.launch {
            repository.clearPersonalApiKey()
            _connectionTestState.value = ConnectionTestState.Idle
            _keySaveStatus.value = "Key removed. Switched back to Firebase AI Logic."
        }
    }

    fun testAiConnection(candidateKeyOverride: String? = null) {
        testJob?.cancel()
        testJob = viewModelScope.launch {
            _connectionTestState.value = ConnectionTestState.Testing
            _connectionTestState.value = repository.testConnection(candidateKeyOverride)
        }
    }

    fun refreshKeyboardStatus() {
        val context = getApplication<Application>()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val expectedPackage = context.packageName
        val expectedClass = VibeKeyInputMethodService::class.java.name
        val enabledList = imm?.enabledInputMethodList.orEmpty()
        val isEnabled = enabledList.any {
            it.packageName == expectedPackage && it.serviceName == expectedClass
        }
        val defaultIme = try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read DEFAULT_INPUT_METHOD", e)
            null
        }
        val isSelected = defaultIme != null &&
            defaultIme.startsWith("$expectedPackage/") &&
            defaultIme.contains("VibeKeyInputMethodService")

        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val lensServiceName = VibeKeyLensAccessibilityService::class.java.name
        val enabledA11y = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).orEmpty()
        val isLensEnabled = enabledA11y.any { info ->
            val svc = info.resolveInfo?.serviceInfo
            svc?.packageName == expectedPackage && svc.name == lensServiceName
        } || VibeKeyLensAccessibilityService.isServiceConnected.value

        _keyboardStatus.value = KeyboardStatus(
            isEnabled = isEnabled,
            isSelected = isSelected,
            isLensEnabled = isLensEnabled
        )
    }

    fun explainPreviewMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        explainJob?.cancel()
        explainJob = viewModelScope.launch {
            _lensPreviewState.value = ExplainUiState.Loading
            try {
                val res = repository.explainInBangla(trimmed)
                _lensPreviewState.value = ExplainUiState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Preview explain timed out", e)
                _lensPreviewState.value = ExplainUiState.Error("Timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Preview explain failed", e)
                _lensPreviewState.value = ExplainUiState.Error(
                    e.localizedMessage ?: "Failed to explain message."
                )
            }
        }
    }

    fun clearLensPreview() {
        explainJob?.cancel()
        _lensPreviewState.value = ExplainUiState.Idle
    }

    private fun scheduleAutoTransform(text: String) {
        val waitMs = settings.value.debounceMs
        val style = _studioState.value.selectedStyle
        debounceJob = viewModelScope.launch {
            delay(waitMs)
            transformNow(text, style)
        }
    }

    private fun transformNow(rawText: String, style: TranslateStyle) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        transformJob?.cancel()
        transformJob = viewModelScope.launch {
            _studioState.update { it.copy(transformState = TransformUiState.Loading) }
            try {
                val result = repository.transformAndRecord(
                    inputText = text,
                    style = style
                )
                _studioState.update { it.copy(transformState = TransformUiState.Success(result)) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Transform timed out", e)
                _studioState.update {
                    it.copy(
                        transformState = TransformUiState.Error(
                            message = "Request timed out. Check your connection and try again.",
                            isTimeout = true
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Transform failed", e)
                _studioState.update {
                    it.copy(
                        transformState = TransformUiState.Error(
                            message = e.localizedMessage ?: "Translation failed. Please try again."
                        )
                    )
                }
            }
        }
    }
}
