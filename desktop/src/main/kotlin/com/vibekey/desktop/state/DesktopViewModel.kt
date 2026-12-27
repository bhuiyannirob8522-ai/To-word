package com.vibekey.desktop.state

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.vibekey.desktop.data.DesktopStorage
import com.vibekey.desktop.data.GeminiDesktopService
import com.vibekey.desktop.data.MissingApiKeyException
import com.vibekey.desktop.engine.BanglaPhoneticEngine
import com.vibekey.desktop.engine.EmojiCatalog
import com.vibekey.desktop.model.AvroComposerState
import com.vibekey.desktop.model.DesktopSettings
import com.vibekey.desktop.model.DesktopTab
import com.vibekey.desktop.model.HistoryEntry
import com.vibekey.desktop.model.HistoryFilter
import com.vibekey.desktop.model.ThemeMode
import com.vibekey.desktop.model.TransformMode
import com.vibekey.desktop.model.TransformUiState
import com.vibekey.desktop.model.TranslateStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.util.UUID

class DesktopViewModel(
    private val scope: CoroutineScope,
    private val storage: DesktopStorage = DesktopStorage(),
    private val geminiService: GeminiDesktopService = GeminiDesktopService()
) {
    private val initialSettings = storage.loadSettings()

    private val _settings = MutableStateFlow(initialSettings)
    val settings: StateFlow<DesktopSettings> = _settings.asStateFlow()

    private val _activeTab = MutableStateFlow(DesktopTab.STUDIO)
    val activeTab: StateFlow<DesktopTab> = _activeTab.asStateFlow()

    private val _showRightPanel = MutableStateFlow(true)
    val showRightPanel: StateFlow<Boolean> = _showRightPanel.asStateFlow()

    private val _rightPanelEmojiMode = MutableStateFlow(true)
    val rightPanelEmojiMode: StateFlow<Boolean> = _rightPanelEmojiMode.asStateFlow()

    private val _showShortcutsDialog = MutableStateFlow(false)
    val showShortcutsDialog: StateFlow<Boolean> = _showShortcutsDialog.asStateFlow()

    private val _selectedStyle = MutableStateFlow(initialSettings.defaultStyle)
    val selectedStyle: StateFlow<TranslateStyle> = _selectedStyle.asStateFlow()

    private val _inputField = MutableStateFlow(TextFieldValue(""))
    val inputField: StateFlow<TextFieldValue> = _inputField.asStateFlow()

    private val _avroState = MutableStateFlow(AvroComposerState(enabled = initialSettings.avroEnabledByDefault))
    val avroState: StateFlow<AvroComposerState> = _avroState.asStateFlow()

    private val _transformState = MutableStateFlow<TransformUiState>(TransformUiState.Idle)
    val transformState: StateFlow<TransformUiState> = _transformState.asStateFlow()

    private val _history = MutableStateFlow(storage.loadHistory())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _historyQuery = MutableStateFlow("")
    val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    val filteredHistory: StateFlow<List<HistoryEntry>> = combine(
        _history,
        _historyQuery,
        _historyFilter
    ) { items, query, filter ->
        val q = query.trim().lowercase()
        items.filter { entry ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.GEN_Z -> entry.mode == TransformMode.BN_TO_GENZ_EN
                HistoryFilter.NORMAL -> entry.mode == TransformMode.BN_TO_NORMAL_EN
                HistoryFilter.EN_TO_BN -> entry.mode == TransformMode.EN_TO_BN
            }
            val matchesQuery = q.isEmpty() ||
                entry.input.lowercase().contains(q) ||
                entry.output.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(scope, SharingStarted.Eagerly, _history.value)

    private val _recentEmojis = MutableStateFlow(storage.loadRecentEmojis())
    val recentEmojis: StateFlow<List<String>> = _recentEmojis.asStateFlow()

    private val _selectedEmojiCategory = MutableStateFlow(EmojiCatalog.Category.RECENT)
    val selectedEmojiCategory: StateFlow<EmojiCatalog.Category> = _selectedEmojiCategory.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _apiKeyTestState = MutableStateFlow<String?>(null)
    val apiKeyTestState: StateFlow<String?> = _apiKeyTestState.asStateFlow()

    private val _testingApiKey = MutableStateFlow(false)
    val testingApiKey: StateFlow<Boolean> = _testingApiKey.asStateFlow()

    private var translateJob: Job? = null
    private var toastJob: Job? = null

    val hasEffectiveApiKey: Boolean
        get() = geminiService.resolveApiKey(_settings.value.geminiApiKey).isNotEmpty()

    val storagePath: String
        get() = storage.dataDirectoryPath()

    fun selectTab(tab: DesktopTab) {
        _activeTab.value = tab
    }

    fun toggleRightPanel(forceEmojiMode: Boolean? = null) {
        if (forceEmojiMode != null) {
            if (_showRightPanel.value && _rightPanelEmojiMode.value == forceEmojiMode) {
                _showRightPanel.value = false
            } else {
                _rightPanelEmojiMode.value = forceEmojiMode
                _showRightPanel.value = true
            }
        } else {
            _showRightPanel.value = !_showRightPanel.value
        }
    }

    fun setRightPanelEmojiMode(emojiMode: Boolean) {
        _rightPanelEmojiMode.value = emojiMode
        _showRightPanel.value = true
    }

    fun setShortcutsDialogVisible(visible: Boolean) {
        _showShortcutsDialog.value = visible
    }

    fun toggleTheme() {
        val next = if (_settings.value.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        updateSettings { it.copy(themeMode = next) }
    }

    fun setStyle(style: TranslateStyle) {
        _selectedStyle.value = style
    }

    fun toggleStyle() {
        val next = if (_selectedStyle.value == TranslateStyle.GEN_Z) TranslateStyle.NORMAL else TranslateStyle.GEN_Z
        _selectedStyle.value = next
        showToast("Style: ${next.label}")
    }

    fun toggleAvroMode() {
        val next = !_avroState.value.enabled
        val currentField = _inputField.value
        if (next) {
            _avroState.value = buildAvroState(enabled = true, value = currentField)
            showToast("অভ্র Bangla typing ON (Ctrl+M)")
        } else {
            _avroState.value = AvroComposerState(enabled = false)
            showToast("English typing ON (Ctrl+M)")
        }
    }

    fun onInputChanged(newValue: TextFieldValue) {
        val prev = _inputField.value
        val avro = _avroState.value

        // Detect live Space typed right after an active Banglish word in Avro mode -> auto-commit top candidate!
        if (avro.enabled &&
            avro.suggestions.isNotEmpty() &&
            newValue.text.length == prev.text.length + 1 &&
            newValue.selection.collapsed
        ) {
            val insertedIndex = newValue.selection.end - 1
            if (insertedIndex in newValue.text.indices && newValue.text[insertedIndex] == ' ') {
                val chosen = avro.suggestions.getOrNull(avro.selectedIndex) ?: avro.suggestions.first()
                // Replace the active token that existed just before the inserted space
                val tokenEnd = insertedIndex
                if (avro.tokenStart <= tokenEnd && avro.tokenEnd == tokenEnd) {
                    val (updated, cursor) = BanglaPhoneticEngine.replaceToken(
                        text = prev.text,
                        start = avro.tokenStart,
                        end = avro.tokenEnd,
                        replacement = chosen,
                        appendSpace = true
                    )
                    val committed = TextFieldValue(text = updated, selection = TextRange(cursor))
                    _inputField.value = committed
                    _avroState.value = buildAvroState(enabled = true, value = committed)
                    return
                }
            }
        }

        _inputField.value = newValue
        _avroState.value = buildAvroState(enabled = avro.enabled, value = newValue)
    }

    fun commitAvroCandidate(index: Int, appendSpace: Boolean = true): Boolean {
        val avro = _avroState.value
        if (!avro.enabled || avro.suggestions.isEmpty()) return false
        val chosen = avro.suggestions.getOrNull(index) ?: return false
        val current = _inputField.value
        val (updated, cursor) = BanglaPhoneticEngine.replaceToken(
            text = current.text,
            start = avro.tokenStart,
            end = avro.tokenEnd,
            replacement = chosen,
            appendSpace = appendSpace
        )
        val nextField = TextFieldValue(text = updated, selection = TextRange(cursor))
        _inputField.value = nextField
        _avroState.value = buildAvroState(enabled = true, value = nextField)
        return true
    }

    fun clearInput() {
        translateJob?.cancel()
        val cleared = TextFieldValue("")
        _inputField.value = cleared
        _avroState.value = buildAvroState(enabled = _avroState.value.enabled, value = cleared)
        _transformState.value = TransformUiState.Idle
    }

    fun applyStarterPhrase(text: String) {
        val next = TextFieldValue(text = text, selection = TextRange(text.length))
        _inputField.value = next
        _avroState.value = AvroComposerState(enabled = _avroState.value.enabled)
        _activeTab.value = DesktopTab.STUDIO
    }

    fun pasteIntoInput() {
        val clipboardText = readSystemClipboard().orEmpty()
        if (clipboardText.isBlank()) {
            showToast("Clipboard is empty")
            return
        }
        val next = TextFieldValue(text = clipboardText, selection = TextRange(clipboardText.length))
        _inputField.value = next
        _avroState.value = buildAvroState(enabled = _avroState.value.enabled, value = next)
        _activeTab.value = DesktopTab.STUDIO
        showToast("Pasted from clipboard")
    }

    fun translateNow() {
        // Commit any pending Roman word first if user pressed Ctrl+Enter inside Avro mode
        val avro = _avroState.value
        if (avro.enabled && avro.activeWord.isNotEmpty() && avro.suggestions.isNotEmpty()) {
            // Only commit if cursor is sitting inside/at end of a Banglish token and we're translating?
            // Actually keep raw Banglish intact unless user explicitly commits — AI understands both!
        }

        val input = _inputField.value.text.trim()
        if (input.isEmpty()) {
            showToast("Type or paste some text first")
            return
        }

        val style = _selectedStyle.value
        translateJob?.cancel()
        _transformState.value = TransformUiState.Loading
        _activeTab.value = DesktopTab.STUDIO

        translateJob = scope.launch {
            try {
                val result = geminiService.transform(
                    inputText = input,
                    style = style,
                    settingsApiKey = _settings.value.geminiApiKey
                )
                _transformState.value = TransformUiState.Success(result)
                addHistoryEntry(
                    HistoryEntry(
                        id = UUID.randomUUID().toString(),
                        input = input,
                        output = result.output,
                        mode = result.mode,
                        rawJson = result.rawJson,
                        latencyMs = result.latencyMs,
                        modelUsed = result.modelUsed,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: MissingApiKeyException) {
                _transformState.value = TransformUiState.Error(
                    message = e.message ?: "Add a Gemini API key in Settings.",
                    missingApiKey = true
                )
            } catch (e: Exception) {
                _transformState.value = TransformUiState.Error(
                    message = e.message ?: "Could not translate right now."
                )
            }
        }
    }

    fun copyOutputToClipboard() {
        val state = _transformState.value
        if (state is TransformUiState.Success) {
            writeSystemClipboard(state.result.output)
            showToast("Copied translation to clipboard")
        }
    }

    fun copyText(text: String, label: String = "Copied") {
        writeSystemClipboard(text)
        showToast(label)
    }

    fun flipOutputToInput() {
        val state = _transformState.value
        if (state is TransformUiState.Success) {
            val text = state.result.output
            val next = TextFieldValue(text = text, selection = TextRange(text.length))
            _inputField.value = next
            _avroState.value = AvroComposerState(enabled = _avroState.value.enabled)
            _transformState.value = TransformUiState.Idle
            showToast("Moved output into input")
        }
    }

    fun selectEmojiCategory(category: EmojiCatalog.Category) {
        _selectedEmojiCategory.value = category
    }

    fun insertEmoji(emoji: String) {
        val current = _inputField.value
        val start = current.selection.start.coerceIn(0, current.text.length)
        val end = current.selection.end.coerceIn(start, current.text.length)
        val updated = current.text.substring(0, start) + emoji + current.text.substring(end)
        val nextCursor = start + emoji.length
        val nextField = TextFieldValue(text = updated, selection = TextRange(nextCursor))
        _inputField.value = nextField
        _avroState.value = buildAvroState(enabled = _avroState.value.enabled, value = nextField)

        val updatedRecent = (listOf(emoji) + _recentEmojis.value.filterNot { it == emoji }).take(32)
        _recentEmojis.value = updatedRecent
        scope.launch(Dispatchers.IO) {
            storage.saveRecentEmojis(updatedRecent)
        }
    }

    fun updateHistoryQuery(query: String) {
        _historyQuery.value = query
    }

    fun updateHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun loadHistoryEntryIntoStudio(entry: HistoryEntry) {
        val field = TextFieldValue(text = entry.input, selection = TextRange(entry.input.length))
        _inputField.value = field
        _avroState.value = AvroComposerState(enabled = _avroState.value.enabled)
        _transformState.value = TransformUiState.Success(
            com.vibekey.desktop.model.TransformResult(
                mode = entry.mode,
                output = entry.output,
                rawJson = entry.rawJson,
                latencyMs = entry.latencyMs,
                modelUsed = entry.modelUsed
            )
        )
        _activeTab.value = DesktopTab.STUDIO
    }

    fun deleteHistoryEntry(id: String) {
        val next = _history.value.filterNot { it.id == id }
        _history.value = next
        scope.launch(Dispatchers.IO) {
            storage.saveHistory(next)
        }
        showToast("Removed entry")
    }

    fun clearAllHistory() {
        _history.value = emptyList()
        scope.launch(Dispatchers.IO) {
            storage.saveHistory(emptyList())
        }
        showToast("History cleared")
    }

    fun setDefaultStyle(style: TranslateStyle) {
        _selectedStyle.value = style
        updateSettings { it.copy(defaultStyle = style) }
    }

    fun setShowJsonPreview(show: Boolean) {
        updateSettings { it.copy(showJsonPreview = show) }
    }

    fun toggleJsonPreview() {
        updateSettings { it.copy(showJsonPreview = !it.showJsonPreview) }
    }

    fun setAvroEnabledByDefault(enabled: Boolean) {
        updateSettings { it.copy(avroEnabledByDefault = enabled) }
    }

    fun saveApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        updateSettings { it.copy(geminiApiKey = cleaned) }
        _apiKeyTestState.value = null
        showToast(if (cleaned.isEmpty()) "API key cleared" else "API key saved locally")
    }

    fun testApiKey(rawKey: String) {
        val candidate = rawKey.trim().ifEmpty { geminiService.resolveApiKey(_settings.value.geminiApiKey) }
        _testingApiKey.value = true
        _apiKeyTestState.value = null
        scope.launch {
            val result = geminiService.testApiKey(candidate)
            _testingApiKey.value = false
            _apiKeyTestState.value = result.fold(
                onSuccess = { it },
                onFailure = { "Error: ${it.message ?: "Connection failed"}" }
            )
        }
    }

    private fun addHistoryEntry(entry: HistoryEntry) {
        val deduped = listOf(entry) + _history.value.filterNot {
            it.input == entry.input && it.output == entry.output && it.mode == entry.mode
        }
        _history.value = deduped.take(200)
        scope.launch(Dispatchers.IO) {
            storage.saveHistory(_history.value)
        }
    }

    private fun updateSettings(transform: (DesktopSettings) -> DesktopSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        scope.launch(Dispatchers.IO) {
            storage.saveSettings(updated)
        }
    }

    private fun buildAvroState(enabled: Boolean, value: TextFieldValue): AvroComposerState {
        if (!enabled || !value.selection.collapsed) {
            return AvroComposerState(enabled = enabled)
        }
        val token = BanglaPhoneticEngine.extractActiveToken(value.text, value.selection.end)
            ?: return AvroComposerState(enabled = true)
        return AvroComposerState(
            enabled = true,
            activeWord = token.word,
            tokenStart = token.start,
            tokenEnd = token.end,
            suggestions = BanglaPhoneticEngine.suggestions(token.word),
            selectedIndex = 0
        )
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _toastMessage.value = message
        toastJob = scope.launch {
            delay(2200L)
            _toastMessage.value = null
        }
    }

    private fun writeSystemClipboard(text: String) {
        runCatching {
            val selection = StringSelection(text)
            Toolkit.getDefaultToolkit().systemClipboard.setContents(selection, selection)
        }
    }

    private fun readSystemClipboard(): String? {
        return runCatching {
            val cb = Toolkit.getDefaultToolkit().systemClipboard
            if (cb.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                cb.getData(DataFlavor.stringFlavor) as? String
            } else {
                null
            }
        }.getOrNull()
    }
}
