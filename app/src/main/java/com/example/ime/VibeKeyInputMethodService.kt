package com.example.ime

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.TransformMode
import com.example.data.TranslateStyle
import com.example.data.VibeKeyRepository
import com.example.ensureFirebaseInitialized
import com.example.ensureReleaseAppCheckInstalled
import com.example.ui.theme.DefaultBanglaMode
import com.example.ui.theme.HapticStrength
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.BreakIterator
import kotlin.math.abs

private const val TAG = "VibeKeyIME"
const val EXTRA_REQUEST_MIC = "extra_request_mic_permission"

enum class KeyboardLangMode(val shortLabel: String, val displayLabel: String) {
    EN("EN", "English"),
    BANGLA_PHONETIC("অভ্র", "Avro (Phonetic)"),
    BANGLA_DIRECT("প্রভাত", "Probhat"),
    BANGLA_JATIYO("জাতীয়", "Jatiyo (National)");

    val isDirectBangla: Boolean
        get() = this == BANGLA_DIRECT || this == BANGLA_JATIYO
}

private enum class KeyboardPanel {
    KEYS,
    NUMPAD,
    CLIPBOARD,
    EMOJI,
    MORE
}

class VibeKeyInputMethodService : InputMethodService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: VibeKeyRepository
    private var clipboardManager: ClipboardManager? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var audioManager: AudioManager? = null
    private var popupHelper: ImePopupHelper? = null

    private var activeStyle: TranslateStyle = TranslateStyle.GEN_Z
    private var langMode: KeyboardLangMode = KeyboardLangMode.EN
    private var activePanel: KeyboardPanel = KeyboardPanel.KEYS
    private var activeEmojiCategory: EmojiCatalog.Category = EmojiCatalog.Category.SMILEYS
    private var isShifted: Boolean = false
    private var isSymbolsMode: Boolean = false
    private var useBanglaNumpadDigits: Boolean = false
    private var isListening: Boolean = false
    private var isTranslating: Boolean = false

    // Live theme & tap feedback settings synced from VibeKey DataStore
    private var currentPresetId: String = "obsidian"
    private var currentAccentId: String = "sky"
    private var hapticStrength: HapticStrength = HapticStrength.LIGHT
    private var keySoundEnabled: Boolean = false
    private var keyPopupEnabled: Boolean = true
    private var defaultBanglaMode: DefaultBanglaMode = DefaultBanglaMode.PROBHAT
    private var hasSyncedInitialLayout: Boolean = false

    // Live Avro/Ridmik phonetic word buffer
    private var phoneticBuffer: String = ""

    private var transformJob: Job? = null
    private var backspaceRepeatJob: Job? = null
    private var spaceLongPressJob: Job? = null
    private var statusFlashJob: Job? = null
    private var rebuildPending: Boolean = false
    private var suggestionsPending: Boolean = false
    private var lastSuggestionSignature: String = ""
    private var statusFlashActive: Boolean = false
    private var lastUndoBefore: String? = null
    private var lastUndoAfter: String? = null

    // In-session clipboard history & persisted recently-used emojis
    private val clipboardHistory = mutableListOf<String>()
    private val recentEmojis = mutableListOf<String>()
    private val imePrefs by lazy {
        getSharedPreferences("transkey_ime_prefs", Context.MODE_PRIVATE)
    }

    private fun loadRecentEmojis() {
        recentEmojis.clear()
        val raw = imePrefs.getString("recent_emojis_v1", "").orEmpty()
        if (raw.isNotEmpty()) {
            raw.split('\u001F').filter { it.isNotBlank() }.take(32).forEach { recentEmojis.add(it) }
        }
    }

    private fun saveRecentEmoji(emoji: String) {
        recentEmojis.remove(emoji)
        recentEmojis.add(0, emoji)
        while (recentEmojis.size > 32) recentEmojis.removeAt(recentEmojis.lastIndex)
        imePrefs.edit().putString("recent_emojis_v1", recentEmojis.joinToString("\u001F")).apply()
    }

    private fun activeBoardModes(): List<KeyboardLangMode> {
        val fixedBangla = if (defaultBanglaMode == DefaultBanglaMode.JATIYO) {
            KeyboardLangMode.BANGLA_JATIYO
        } else {
            KeyboardLangMode.BANGLA_DIRECT
        }
        return listOf(
            KeyboardLangMode.EN,
            KeyboardLangMode.BANGLA_PHONETIC,
            fixedBangla
        )
    }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        recordCurrentClipboard()
        if (activePanel == KeyboardPanel.CLIPBOARD) rebuildPanel()
    }

    // Dynamic View references
    private var rootLayout: LinearLayout? = null
    private var topSuggestionFrame: FrameLayout? = null
    private var aiActionBar: LinearLayout? = null
    private var topStripFrame: FrameLayout? = null
    private var toolbarLayout: LinearLayout? = null
    private var suggestionRow: LinearLayout? = null
    private var statusView: TextView? = null
    private var genZButton: Button? = null
    private var normalButton: Button? = null
    private var lensTopButton: Button? = null
    private var micButton: ImageButton? = null
    private var clipButton: ImageButton? = null
    private var emojiButton: ImageButton? = null
    private var undoButton: ImageButton? = null
    private var numpadButton: TextView? = null
    private var moreButton: ImageButton? = null
    private var panelContainer: LinearLayout? = null

    override fun onCreate() {
        super.onCreate()
        ensureFirebaseInitialized(this)
        ensureReleaseAppCheckInstalled(this)
        repository = VibeKeyRepository.getInstance(this)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        popupHelper = ImePopupHelper(this)
        loadRecentEmojis()
        PersonalDictionaryStore.ensureLoaded(this)
        clipboardManager?.addPrimaryClipChangedListener(clipListener)
        recordCurrentClipboard()

        serviceScope.launch {
            try {
                repository.settingsFlow.collect { s ->
                    val themeChanged = s.themePresetId != currentPresetId || s.accentId != currentAccentId
                    val prevBangla = defaultBanglaMode
                    val defaultLayoutChanged = !hasSyncedInitialLayout || s.defaultBanglaMode != prevBangla
                    activeStyle = s.defaultStyle
                    currentPresetId = s.themePresetId
                    currentAccentId = s.accentId
                    hapticStrength = s.hapticStrength
                    keySoundEnabled = s.keySoundEnabled
                    keyPopupEnabled = s.keyPopupEnabled
                    defaultBanglaMode = s.defaultBanglaMode
                    if (!hasSyncedInitialLayout) {
                        hasSyncedInitialLayout = true
                        langMode = s.defaultBanglaMode.toKeyboardLangMode()
                    } else if (s.defaultBanglaMode != prevBangla) {
                        // Only switch immediately if user is currently on the fixed Bangla board (Probhat <-> Jatiyo)
                        if (langMode.isDirectBangla) {
                            langMode = s.defaultBanglaMode.toKeyboardLangMode()
                        }
                    }
                    ImeUiDrawables.applyTheme(currentPresetId, currentAccentId)
                    if (themeChanged || defaultLayoutChanged) {
                        applyDynamicThemeToChrome()
                        rebuildPanel()
                    } else {
                        refreshStyleButtons()
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to observe VibeKey settings", e)
            }
        }
    }

    override fun onDestroy() {
        backspaceRepeatJob?.cancel()
        spaceLongPressJob?.cancel()
        statusFlashJob?.cancel()
        statusFlashActive = false
        rebuildPending = false
        suggestionsPending = false
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        popupHelper?.release()
        popupHelper = null
        stopVoiceTyping()
        speechRecognizer?.destroy()
        speechRecognizer = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onFinishInput() {
        backspaceRepeatJob?.cancel()
        spaceLongPressJob?.cancel()
        statusFlashJob?.cancel()
        statusFlashActive = false
        rebuildPending = false
        suggestionsPending = false
        popupHelper?.release()
        stopVoiceTyping()
        phoneticBuffer = ""
        lastSuggestionSignature = ""
        super.onFinishInput()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        backspaceRepeatJob?.cancel()
        spaceLongPressJob?.cancel()
        statusFlashJob?.cancel()
        statusFlashActive = false
        rebuildPending = false
        suggestionsPending = false
        popupHelper?.release()
        stopVoiceTyping()
        super.onFinishInputView(finishingInput)
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lastSuggestionSignature = ""
        ImeUiDrawables.applyTheme(currentPresetId, currentAccentId)
        applyDynamicThemeToChrome()
        rebuildPanel()
    }

    private fun triggerTapFeedback(view: View) {
        when (hapticStrength) {
            HapticStrength.OFF -> Unit
            HapticStrength.LIGHT -> view.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
            )
            HapticStrength.STRONG -> {
                val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
                view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
            }
        }
        if (keySoundEnabled) {
            audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.55f)
        }
    }

    private fun applyDynamicThemeToChrome() {
        rootLayout?.background = ImeUiDrawables.keyboardBackdrop()
        topSuggestionFrame?.background = ImeUiDrawables.ridmikToolbarBg()
        aiActionBar?.background = ImeUiDrawables.ridmikToolbarBg()
        topStripFrame?.background = ImeUiDrawables.ridmikToolbarBg()
        statusView?.setTextColor(ImeUiDrawables.COLOR_MUTED)
        lastSuggestionSignature = ""
        refreshToolbarHighlights()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        // If the user taps elsewhere while composing a Banglish word, reset buffer cleanly
        if (phoneticBuffer.isNotEmpty() && candidatesStart == -1 && candidatesEnd == -1) {
            phoneticBuffer = ""
        }
        if (activePanel == KeyboardPanel.KEYS) {
            updatePhoneticSuggestions()
        }
    }

    override fun onCreateInputView(): View {
        ImeUiDrawables.applyTheme(currentPresetId, currentAccentId)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ImeUiDrawables.keyboardBackdrop()
            setPadding(dp(3), 0, dp(3), dp(12))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        rootLayout = root

        // -----------------------------------------------------------------
        // ROW 1 (TOP-MOST): 3-word plain-text suggestions (ONLY when typing!)
        // Also shows transient status / error text without hiding AI bar.
        // -----------------------------------------------------------------
        val suggFrame = FrameLayout(this).apply {
            background = ImeUiDrawables.ridmikToolbarBg()
            visibility = View.VISIBLE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(36)
            ).apply { bottomMargin = dp(2) }
        }
        topSuggestionFrame = suggFrame

        val sRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        suggestionRow = sRow
        suggFrame.addView(sRow)

        val status = TextView(this).apply {
            text = ""
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ImeUiDrawables.COLOR_MUTED)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            visibility = View.GONE
            setPadding(dp(10), 0, dp(10), 0)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        statusView = status
        suggFrame.addView(status)
        root.addView(suggFrame)

        // -----------------------------------------------------------------
        // ROW 2 (ALWAYS VISIBLE): Gen-Z AI | Normal AI | Lens
        // Directly on top as requested — tap Gen-Z or Normal to translate instantly!
        // -----------------------------------------------------------------
        val aiBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ImeUiDrawables.ridmikToolbarBg()
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(40)
            ).apply { bottomMargin = dp(2) }
        }
        aiActionBar = aiBar

        val gzBtn = makeTopAiButton("Gen-Z AI") {
            activeStyle = TranslateStyle.GEN_Z
            refreshToolbarHighlights()
            triggerTransform(TranslateStyle.GEN_Z)
        }
        genZButton = gzBtn
        aiBar.addView(gzBtn)

        val nmBtn = makeTopAiButton("Normal AI") {
            activeStyle = TranslateStyle.NORMAL
            refreshToolbarHighlights()
            triggerTransform(TranslateStyle.NORMAL)
        }
        normalButton = nmBtn
        aiBar.addView(nmBtn)

        val lsBtn = makeTopAiButton("Lens") {
            handleLensToggle()
        }
        lensTopButton = lsBtn
        aiBar.addView(lsBtn)

        root.addView(aiBar)

        // -----------------------------------------------------------------
        // ROW 3: Clean Ridmik Utility Toolbar (Emoji | Clipboard | Undo | 123 | ••• | Mic)
        // -----------------------------------------------------------------
        val topFrame = FrameLayout(this).apply {
            background = ImeUiDrawables.ridmikToolbarBg()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38)
            ).apply { bottomMargin = dp(3) }
        }
        topStripFrame = topFrame

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.VISIBLE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        toolbarLayout = toolbar

        // 1. Emoji Picker
        val eBtn = createToolbarIconButton(R.drawable.ic_kb_emoji, "Emoji Picker", ImeUiDrawables.COLOR_INK) {
            activePanel = if (activePanel == KeyboardPanel.EMOJI) KeyboardPanel.KEYS else KeyboardPanel.EMOJI
            refreshToolbarHighlights()
            rebuildPanel()
        }
        emojiButton = eBtn
        toolbar.addView(eBtn)

        // 2. Clipboard / Copy-Paste
        val cBtn = createToolbarIconButton(R.drawable.ic_kb_clipboard_bar, "Copy & Paste", ImeUiDrawables.COLOR_INK) {
            activePanel = if (activePanel == KeyboardPanel.CLIPBOARD) KeyboardPanel.KEYS else KeyboardPanel.CLIPBOARD
            refreshToolbarHighlights()
            rebuildPanel()
        }
        clipButton = cBtn
        toolbar.addView(cBtn)

        // 3. Undo last AI replace
        val uBtn = createToolbarIconButton(R.drawable.ic_kb_undo, "Undo", ImeUiDrawables.COLOR_INK) {
            if (lastUndoBefore != null && lastUndoAfter != null) {
                performUndo()
            } else {
                setStatus("Nothing to undo yet", ImeUiDrawables.COLOR_MUTED)
            }
        }
        undoButton = uBtn
        toolbar.addView(uBtn)

        // 4. Ridmik 123 rounded badge -> opens calculator-style Number Pad
        val nBtnContainer = FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = "Number Pad"
            background = ImeUiDrawables.ridmikToolbarButtonBg(this@VibeKeyInputMethodService)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            setOnClickListener { v ->
                triggerTapFeedback(v)
                commitPhoneticIfActive(addSpace = false)
                useBanglaNumpadDigits = langMode != KeyboardLangMode.EN
                activePanel = if (activePanel == KeyboardPanel.NUMPAD) KeyboardPanel.KEYS else KeyboardPanel.NUMPAD
                isSymbolsMode = false
                refreshToolbarHighlights()
                rebuildPanel()
            }
        }
        val nBadge = TextView(this).apply {
            text = "123"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ImeUiDrawables.COLOR_DARK_TEXT)
            background = ImeUiDrawables.ridmikSmallBadge(this@VibeKeyInputMethodService, ImeUiDrawables.COLOR_INK, cornerDp = 5)
            setPadding(dp(5), dp(2), dp(5), dp(2))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
        numpadButton = nBadge
        nBtnContainer.addView(nBadge)
        toolbar.addView(nBtnContainer)

        // 5. More Menu (•••) -> 3 Layouts, Undo, Copy, Paste, Select All, Themes
        val moreBtn = createToolbarIconButton(R.drawable.ic_kb_more, "More Tools", ImeUiDrawables.COLOR_INK) {
            activePanel = if (activePanel == KeyboardPanel.MORE) KeyboardPanel.KEYS else KeyboardPanel.MORE
            refreshToolbarHighlights()
            rebuildPanel()
        }
        moreButton = moreBtn
        toolbar.addView(moreBtn)

        // 6. Mic Voice Typing
        val mBtn = createToolbarIconButton(R.drawable.ic_kb_mic, "Voice Typing", ImeUiDrawables.COLOR_INK) {
            toggleVoiceTyping()
        }
        micButton = mBtn
        toolbar.addView(mBtn)

        topFrame.addView(toolbar)
        root.addView(topFrame)

        // Main Panel Container (Keys / Numpad / Clipboard / Emoji / More)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        panelContainer = container
        root.addView(container)

        refreshToolbarHighlights()
        rebuildPanelNow()
        return root
    }

    private fun makeTopAiButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(ImeUiDrawables.COLOR_INK)
        background = ImeUiDrawables.ridmikKey(this@VibeKeyInputMethodService, ImeUiDrawables.COLOR_KEY, cornerDp = 7)
        setPadding(dp(4), 0, dp(4), 0)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
            setMargins(dp(2), 0, dp(2), 0)
        }
        setOnClickListener { v ->
            triggerTapFeedback(v)
            onClick()
        }
    }

    private fun DefaultBanglaMode.toKeyboardLangMode(): KeyboardLangMode = when (this) {
        DefaultBanglaMode.PROBHAT -> KeyboardLangMode.BANGLA_DIRECT
        DefaultBanglaMode.JATIYO -> KeyboardLangMode.BANGLA_JATIYO
    }

    private fun switchLangMode(newMode: KeyboardLangMode) {
        commitPhoneticIfActive(addSpace = false)
        isSymbolsMode = false
        isShifted = false
        langMode = newMode
        setStatus(
            when (langMode) {
                KeyboardLangMode.EN -> "English (QWERTY)"
                KeyboardLangMode.BANGLA_PHONETIC -> "Avro (Phonetic)"
                KeyboardLangMode.BANGLA_DIRECT -> "Probhat (প্রভাত)"
                KeyboardLangMode.BANGLA_JATIYO -> "Jatiyo (জাতীয়)"
            },
            if (langMode == KeyboardLangMode.EN) ImeUiDrawables.COLOR_INK else ImeUiDrawables.COLOR_LIME
        )
        rebuildPanel()
    }

    private fun createToolbarIconButton(
        iconRes: Int,
        desc: String,
        tintColor: Int,
        onClick: () -> Unit
    ): ImageButton = ImageButton(this).apply {
        setImageResource(iconRes)
        setColorFilter(tintColor)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = desc
        background = ImeUiDrawables.ridmikToolbarButtonBg(this@VibeKeyInputMethodService)
        setPadding(dp(11), dp(11), dp(11), dp(11))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        setOnClickListener {
            triggerTapFeedback(it)
            onClick()
        }
    }

    private fun refreshToolbarHighlights() {
        val lensShowing = VibeKeyLensAccessibilityService.isOverlayVisible.value
        val canUndo = lastUndoBefore != null && lastUndoAfter != null
        val genZActive = activeStyle == TranslateStyle.GEN_Z
        val normalActive = activeStyle == TranslateStyle.NORMAL

        genZButton?.apply {
            isEnabled = !isTranslating
            alpha = if (isTranslating && !genZActive) 0.55f else 1f
            text = if (isTranslating && genZActive) "Gen-Z…" else "Gen-Z AI"
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                if (genZActive) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_KEY,
                cornerDp = 7
            )
            setTextColor(if (genZActive) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK)
        }
        normalButton?.apply {
            isEnabled = !isTranslating
            alpha = if (isTranslating && !normalActive) 0.55f else 1f
            text = if (isTranslating && normalActive) "Normal…" else "Normal AI"
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                if (normalActive) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_KEY,
                cornerDp = 7
            )
            setTextColor(if (normalActive) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK)
        }
        lensTopButton?.apply {
            text = if (lensShowing) "Lens: ON" else "Lens"
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                if (lensShowing) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_KEY_ALT,
                cornerDp = 7
            )
            setTextColor(if (lensShowing) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK)
        }

        emojiButton?.setColorFilter(
            if (activePanel == KeyboardPanel.EMOJI) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_INK
        )
        clipButton?.setColorFilter(
            if (activePanel == KeyboardPanel.CLIPBOARD) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_INK
        )
        undoButton?.apply {
            alpha = if (canUndo) 1f else 0.42f
            setColorFilter(if (canUndo) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_INK)
        }
        numpadButton?.apply {
            val active = activePanel == KeyboardPanel.NUMPAD
            background = ImeUiDrawables.ridmikSmallBadge(
                this@VibeKeyInputMethodService,
                if (active) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_INK,
                cornerDp = 5
            )
            setTextColor(ImeUiDrawables.COLOR_DARK_TEXT)
        }
        moreButton?.setColorFilter(
            if (activePanel == KeyboardPanel.MORE) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_INK
        )
        micButton?.setColorFilter(
            if (isListening) ImeUiDrawables.COLOR_MAGENTA else ImeUiDrawables.COLOR_INK
        )
    }

    private fun refreshStyleButtons() {
        refreshToolbarHighlights()
    }

    /**
     * Defers panel view replacement to the next message-queue turn so child views are never
     * removed while Android is inside dispatchTouchEvent / onClick / dispatchDraw.
     */
    private fun rebuildPanel() {
        val container = panelContainer ?: return
        if (rebuildPending) return
        rebuildPending = true
        container.post {
            rebuildPending = false
            if (panelContainer === container) {
                rebuildPanelNow()
            }
        }
    }

    private fun rebuildPanelNow() {
        val container = panelContainer ?: return
        container.removeAllViews()
        when (activePanel) {
            KeyboardPanel.KEYS -> rebuildKeys(container)
            KeyboardPanel.NUMPAD -> RidmikPanels.buildNumpadPanel(
                ctx = this,
                container = container,
                useBanglaMainDigits = useBanglaNumpadDigits,
                onToggleMainDigits = {
                    useBanglaNumpadDigits = !useBanglaNumpadDigits
                    rebuildPanel()
                },
                onCommitText = { txt ->
                    currentInputConnection?.commitText(txt, 1)
                },
                onLongPressAlternates = { anchor, alts ->
                    popupHelper?.showAlternateStrip(anchor, alts) { picked ->
                        triggerTapFeedback(anchor)
                        currentInputConnection?.commitText(picked, 1)
                    }
                },
                onReturnToKeys = {
                    activePanel = KeyboardPanel.KEYS
                    refreshToolbarHighlights()
                    rebuildPanel()
                },
                onEnter = { performEnterAction() },
                makeBackspaceKey = { w, h -> makeBackspaceKey(weight = w, keyHeightDp = h) },
                onFeedback = { v -> triggerTapFeedback(v) }
            )
            KeyboardPanel.CLIPBOARD -> rebuildClipboardPanel(container)
            KeyboardPanel.EMOJI -> {
                RidmikPanels.buildEmojiPanel(
                    ctx = this,
                    container = container,
                    activeCategory = activeEmojiCategory,
                    recentEmojis = recentEmojis.toList(),
                    onSelectCategory = { cat ->
                        activeEmojiCategory = cat
                        rebuildPanel()
                    },
                    onPickEmoji = { emoji ->
                        currentInputConnection?.commitText(emoji, 1)
                        saveRecentEmoji(emoji)
                    },
                    onReturnToKeys = {
                        activePanel = KeyboardPanel.KEYS
                        refreshToolbarHighlights()
                        rebuildPanel()
                    },
                    makeBackspaceKey = { w, h -> makeBackspaceKey(weight = w, keyHeightDp = h) },
                    onFeedback = { v -> triggerTapFeedback(v) }
                )
            }
            KeyboardPanel.MORE -> RidmikPanels.buildMorePanel(
                ctx = this,
                container = container,
                activeLang = langMode,
                availableModes = activeBoardModes(),
                canUndo = lastUndoBefore != null && lastUndoAfter != null,
                onSelectLang = { mode ->
                    if (langMode != mode) switchLangMode(mode)
                },
                onUndo = {
                    performUndo()
                    activePanel = KeyboardPanel.KEYS
                    refreshToolbarHighlights()
                    rebuildPanel()
                },
                onCopy = { performCopy() },
                onPaste = { performPaste() },
                onSelectAll = { performSelectAll() },
                onOpenApp = {
                    try {
                        startActivity(
                            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Unable to open TransKey app", e)
                    }
                },
                onReturnToKeys = {
                    activePanel = KeyboardPanel.KEYS
                    refreshToolbarHighlights()
                    rebuildPanel()
                },
                onFeedback = { v -> triggerTapFeedback(v) }
            )
        }
        val inEmoji = activePanel == KeyboardPanel.EMOJI
        aiActionBar?.visibility = if (inEmoji) View.GONE else View.VISIBLE
        topStripFrame?.visibility = if (inEmoji) View.GONE else View.VISIBLE
        topSuggestionFrame?.visibility = if (inEmoji) View.GONE else View.VISIBLE
        updatePhoneticSuggestionsNow()
    }

    // -------------------------------------------------------------------------
    // KEYBOARD LAYOUTS (EN / Ridmik Avro Phonetic / Direct বাংলা)
    // -------------------------------------------------------------------------
    private fun rebuildKeys(container: LinearLayout) {
        when {
            isSymbolsMode -> buildSymbolKeys(container)
            langMode == KeyboardLangMode.BANGLA_DIRECT -> buildBanglaGridKeys(
                container = container,
                row1 = ProbhatKeymap.row1,
                row2 = ProbhatKeymap.row2,
                row3 = ProbhatKeymap.row3,
                row1MarginDp = 1,
                row2IndentDp = 18,
                row2MarginDp = 2,
                row3MarginDp = 1,
                shiftDesc = "Probhat Shift"
            )
            langMode == KeyboardLangMode.BANGLA_JATIYO -> buildBanglaGridKeys(
                container = container,
                row1 = JatiyoKeymap.row1,
                row2 = JatiyoKeymap.row2,
                row3 = JatiyoKeymap.row3,
                row1MarginDp = 1,
                row2IndentDp = 8,
                row2MarginDp = 1,
                row3MarginDp = 1,
                shiftDesc = "Jatiyo Shift"
            )
            else -> buildQwertyKeys(container, phoneticMode = langMode == KeyboardLangMode.BANGLA_PHONETIC)
        }
        container.addView(buildBottomControlRow())
    }

    private fun buildQwertyKeys(container: LinearLayout, phoneticMode: Boolean) {
        val row1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
        val row1Hints = if (phoneticMode) {
            listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০")
        } else {
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        }
        val row2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
        val row2Hints = listOf("@", "#", "&", "*", "=", "!", "?", "(", ")")
        val row3 = listOf("z", "x", "c", "v", "b", "n", "m")
        val row3Hints = listOf("\"", "'", "-", "_", ":", ";", "/")

        container.addView(buildCharRow(row1, phoneticMode, keyHeightDp = 50, cornerHints = row1Hints))
        val r2 = buildCharRow(row2, phoneticMode, keyHeightDp = 50, cornerHints = row2Hints)
        r2.setPadding(dp(16), 0, dp(16), 0)
        container.addView(r2)

        val r3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(5) }
        }
        r3.addView(
            makeIconActionKey(
                iconRes = if (isShifted) R.drawable.ic_kb_shift_filled else R.drawable.ic_kb_shift,
                weight = 1.45f,
                topColor = if (isShifted) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_KEY_ALT,
                lipColor = if (isShifted) ImeUiDrawables.COLOR_LIME_LIP else ImeUiDrawables.COLOR_KEY_ALT_LIP,
                tint = if (isShifted) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK,
                desc = "Shift",
                keyHeightDp = 50
            ) {
                isShifted = !isShifted
                rebuildPanel()
            }
        )
        row3.forEachIndexed { idx, ch ->
            r3.addView(makeCharKey(ch, phoneticMode, keyHeightDp = 50, cornerHint = row3Hints.getOrNull(idx)))
        }
        r3.addView(makeBackspaceKey(weight = 1.45f, keyHeightDp = 50))
        container.addView(r3)
    }

    private fun buildBanglaGridKeys(
        container: LinearLayout,
        row1: List<BanglaKeySpec>,
        row2: List<BanglaKeySpec>,
        row3: List<BanglaKeySpec>,
        row1MarginDp: Int,
        row2IndentDp: Int,
        row2MarginDp: Int,
        row3MarginDp: Int,
        shiftDesc: String
    ) {
        container.addView(buildProbhatRow(row1, keyHeightDp = 50, marginDp = row1MarginDp, textSp = 17.5f))

        val r2 = buildProbhatRow(row2, keyHeightDp = 50, marginDp = row2MarginDp, textSp = 18.5f)
        r2.setPadding(dp(row2IndentDp), 0, dp(row2IndentDp), 0)
        container.addView(r2)

        val r3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(5) }
        }
        r3.addView(
            makeIconActionKey(
                iconRes = if (isShifted) R.drawable.ic_kb_shift_filled else R.drawable.ic_kb_shift,
                weight = 1.45f,
                topColor = if (isShifted) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_KEY_ALT,
                lipColor = if (isShifted) ImeUiDrawables.COLOR_LIME_LIP else ImeUiDrawables.COLOR_KEY_ALT_LIP,
                tint = if (isShifted) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK,
                desc = shiftDesc,
                keyHeightDp = 50
            ) {
                isShifted = !isShifted
                rebuildPanel()
            }
        )
        row3.forEach {
            r3.addView(makeProbhatKeyView(it, keyHeightDp = 50, marginDp = row3MarginDp, textSp = 17.5f))
        }
        r3.addView(makeBackspaceKey(weight = 1.45f, keyHeightDp = 50))
        container.addView(r3)
    }

    private fun buildProbhatRow(
        specs: List<BanglaKeySpec>,
        keyHeightDp: Int = 50,
        marginDp: Int = 1,
        textSp: Float = 17.5f
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(5) }
            specs.forEach { addView(makeProbhatKeyView(it, keyHeightDp, marginDp, textSp)) }
        }
    }

    private fun makeProbhatKeyView(
        spec: BanglaKeySpec,
        keyHeightDp: Int = 50,
        marginDp: Int = 1,
        textSp: Float = 17.5f
    ): View {
        val glyph = if (isShifted) spec.shift else spec.primary
        val container = FrameLayout(this).apply {
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_KEY,
                ImeUiDrawables.COLOR_KEY_LIP,
                ImeUiDrawables.COLOR_KEY_PRESS,
                cornerDp = 6
            )
            isClickable = true
            isFocusable = true
            isLongClickable = spec.alts.isNotEmpty()
            layoutParams = LinearLayout.LayoutParams(0, dp(keyHeightDp), 1f).apply {
                setMargins(dp(marginDp), 0, dp(marginDp), 0)
            }
        }

        val mainLabel = TextView(this).apply {
            text = glyph
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (glyph.length > 1) textSp - 2f else textSp)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ImeUiDrawables.COLOR_INK)
            setPadding(0, dp(6), 0, dp(1))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        container.addView(mainLabel)

        val cornerHint = if (isShifted) spec.primary else spec.hint
        if (!cornerHint.isNullOrBlank()) {
            val hintView = TextView(this).apply {
                text = cornerHint
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
                setTextColor(ImeUiDrawables.withAlpha(ImeUiDrawables.COLOR_MUTED, 195))
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    topMargin = dp(2)
                    marginEnd = dp(3)
                }
            }
            container.addView(hintView)
        }

        container.setOnClickListener { view ->
            triggerTapFeedback(view)
            if (keyPopupEnabled) {
                popupHelper?.showKeyPreview(view, glyph)
            }
            currentInputConnection?.commitText(glyph, 1)
            updatePhoneticSuggestions()
            if (isShifted) {
                isShifted = false
                rebuildPanel()
            }
        }

        if (spec.alts.isNotEmpty()) {
            container.setOnLongClickListener { view ->
                triggerTapFeedback(view)
                val fullAlts = (listOf(spec.shift) + spec.alts).distinct().filter { it != glyph }
                popupHelper?.showAlternateStrip(view, fullAlts) { picked ->
                    triggerTapFeedback(view)
                    currentInputConnection?.commitText(picked, 1)
                    updatePhoneticSuggestions()
                    if (isShifted) {
                        isShifted = false
                        rebuildPanel()
                    }
                }
                true
            }
        }

        return container
    }

    private fun buildSymbolKeys(container: LinearLayout) {
        val digits = if (langMode == KeyboardLangMode.EN) {
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        } else {
            listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০")
        }
        container.addView(buildCharRow(digits, phoneticMode = false))
        container.addView(buildCharRow(listOf("@", "#", "৳", "$", "%", "&", "-", "+", "(", ")"), phoneticMode = false))

        val r3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        listOf("*", "\"", "'", ":", ";", "!", "?", "/").forEach {
            r3.addView(makeCharKey(it, phoneticMode = false))
        }
        r3.addView(makeBackspaceKey(weight = 1.4f))
        container.addView(r3)
    }

    private fun buildCharRow(
        chars: List<String>,
        phoneticMode: Boolean,
        fontSp: Float = 18.5f,
        keyHeightDp: Int = 46,
        cornerHints: List<String>? = null
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            chars.forEachIndexed { idx, ch ->
                val hint = cornerHints?.getOrNull(idx)
                addView(makeCharKey(ch, phoneticMode, fontSp, keyHeightDp, hint))
            }
        }
    }

    private fun makeCharKey(
        rawChar: String,
        phoneticMode: Boolean,
        fontSp: Float = 18.5f,
        keyHeightDp: Int = 46,
        cornerHint: String? = null
    ): View {
        val display = if (!isSymbolsMode && !langMode.isDirectBangla && isShifted) {
            rawChar.uppercase()
        } else {
            rawChar
        }
        val frame = FrameLayout(this).apply {
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_KEY,
                ImeUiDrawables.COLOR_KEY_LIP,
                ImeUiDrawables.COLOR_KEY_PRESS,
                cornerDp = 6
            )
            isClickable = true
            isFocusable = true
            isLongClickable = !cornerHint.isNullOrBlank()
            layoutParams = LinearLayout.LayoutParams(0, dp(keyHeightDp), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
        }
        val label = TextView(this).apply {
            text = display
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ImeUiDrawables.COLOR_INK)
            setPadding(0, dp(2), 0, dp(2))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        frame.addView(label)

        if (!cornerHint.isNullOrBlank()) {
            val hintTv = TextView(this).apply {
                text = cornerHint
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                setTextColor(ImeUiDrawables.withAlpha(ImeUiDrawables.COLOR_MUTED, 185))
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    topMargin = dp(2)
                    marginEnd = dp(4)
                }
            }
            frame.addView(hintTv)
            frame.setOnLongClickListener { view ->
                triggerTapFeedback(view)
                if (keyPopupEnabled) {
                    popupHelper?.showKeyPreview(view, cornerHint)
                }
                commitPhoneticIfActive(addSpace = false)
                currentInputConnection?.commitText(cornerHint, 1)
                updatePhoneticSuggestions()
                true
            }
        }

        frame.setOnClickListener { view ->
            triggerTapFeedback(view)
            if (keyPopupEnabled) {
                popupHelper?.showKeyPreview(view, display)
            }
            if (phoneticMode && !isSymbolsMode) {
                phoneticBuffer += display
                val preview = BanglaPhoneticEngine.transliterate(phoneticBuffer)
                currentInputConnection?.setComposingText(preview, 1)
            } else {
                currentInputConnection?.commitText(display, 1)
            }
            updatePhoneticSuggestions()
            if (isShifted && !langMode.isDirectBangla) {
                isShifted = false
                rebuildPanel()
            }
        }
        return frame
    }

    private fun buildBottomControlRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            // Symbols toggle
            addView(
                makeTextActionKey(
                    label = if (isSymbolsMode) "ABC" else "?123",
                    weight = 1.35f,
                    topColor = ImeUiDrawables.COLOR_KEY_ALT,
                    lipColor = ImeUiDrawables.COLOR_KEY_ALT_LIP,
                    fg = ImeUiDrawables.COLOR_INK,
                    keyHeightDp = 48
                ) {
                    commitPhoneticIfActive(addSpace = false)
                    isSymbolsMode = !isSymbolsMode
                    rebuildPanel()
                }
            )

            // Emoji shortcut key (exact Ridmik position beside ?123)
            addView(
                makeIconActionKey(
                    iconRes = R.drawable.ic_kb_emoji,
                    weight = 0.95f,
                    topColor = ImeUiDrawables.COLOR_KEY_ALT,
                    lipColor = ImeUiDrawables.COLOR_KEY_ALT_LIP,
                    tint = ImeUiDrawables.COLOR_INK,
                    desc = "Emoji Picker",
                    keyHeightDp = 48
                ) {
                    activePanel = if (activePanel == KeyboardPanel.EMOJI) KeyboardPanel.KEYS else KeyboardPanel.EMOJI
                    refreshToolbarHighlights()
                    rebuildPanel()
                }
            )

            // Comma key with subtle Ridmik bottom-right dots + long-press alternates
            addView(
                makePunctKeyWithDots(
                    label = ",",
                    alts = ProbhatKeymap.commaAlts,
                    weight = 0.92f,
                    keyHeightDp = 48
                )
            )

            // Ridmik-style slideable Spacebar: drag ◄ ► to switch EN / অভ্র / প্রভাত
            addView(makeSlideableSpacebar(weight = 3.55f))

            // Period / Dari key with subtle Ridmik bottom-right dots + long-press alternates
            val punctLabel = if (langMode == KeyboardLangMode.EN) "." else ProbhatKeymap.banglaPunctuationKeyLabel
            val punctAlts = if (langMode == KeyboardLangMode.EN) ProbhatKeymap.periodAlts else ProbhatKeymap.banglaPeriodAlts
            addView(
                makePunctKeyWithDots(
                    label = punctLabel,
                    alts = punctAlts,
                    weight = 0.92f,
                    keyHeightDp = 48
                )
            )

            // Ridmik matte Enter Key (with subtle bottom-right ••• cue matching screenshot)
            val enterFrame = FrameLayout(this@VibeKeyInputMethodService).apply {
                isClickable = true
                isFocusable = true
                contentDescription = "Enter"
                background = ImeUiDrawables.ridmikKey(
                    this@VibeKeyInputMethodService,
                    ImeUiDrawables.COLOR_KEY_ALT,
                    ImeUiDrawables.COLOR_KEY_ALT_LIP,
                    ImeUiDrawables.COLOR_KEY_PRESS,
                    cornerDp = 6
                )
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1.40f).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
                addView(
                    ImageView(this@VibeKeyInputMethodService).apply {
                        setImageResource(R.drawable.ic_kb_enter)
                        setColorFilter(ImeUiDrawables.COLOR_INK)
                        scaleType = ImageView.ScaleType.CENTER_INSIDE
                        layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
                    }
                )
                addView(
                    TextView(this@VibeKeyInputMethodService).apply {
                        text = "•••"
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 6.5f)
                        setTextColor(ImeUiDrawables.withAlpha(ImeUiDrawables.COLOR_MUTED, 190))
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM or Gravity.END
                        ).apply {
                            bottomMargin = dp(2)
                            marginEnd = dp(4)
                        }
                    }
                )
                setOnClickListener { v ->
                    triggerTapFeedback(v)
                    performEnterAction()
                }
            }
            addView(enterFrame)
        }
    }

    private fun performEnterAction() {
        recordPrecedingWordBeforeBoundary()
        commitPhoneticIfActive(addSpace = false)
        val ic = currentInputConnection ?: return
        val action = currentInputEditorInfo?.imeOptions ?: EditorInfo.IME_ACTION_NONE
        val masked = action and EditorInfo.IME_MASK_ACTION
        if (masked != EditorInfo.IME_ACTION_NONE && masked != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(masked)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    private fun makePunctKeyWithDots(
        label: String,
        alts: List<String>,
        weight: Float,
        keyHeightDp: Int = 48
    ): View {
        val frame = FrameLayout(this).apply {
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_KEY_ALT,
                ImeUiDrawables.COLOR_KEY_ALT_LIP,
                ImeUiDrawables.COLOR_KEY_PRESS,
                cornerDp = 6
            )
            isClickable = true
            isFocusable = true
            isLongClickable = true
            layoutParams = LinearLayout.LayoutParams(0, dp(keyHeightDp), weight).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
        }
        val mainTv = TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ImeUiDrawables.COLOR_INK)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        frame.addView(mainTv)

        val dotsTv = TextView(this).apply {
            text = "•••"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 6.5f)
            setTextColor(ImeUiDrawables.withAlpha(ImeUiDrawables.COLOR_MUTED, 190))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                bottomMargin = dp(2)
                marginEnd = dp(4)
            }
        }
        frame.addView(dotsTv)

        frame.setOnClickListener { v ->
            triggerTapFeedback(v)
            commitPhoneticIfActive(addSpace = false)
            currentInputConnection?.commitText(label, 1)
            updatePhoneticSuggestions()
        }
        frame.setOnLongClickListener { v ->
            triggerTapFeedback(v)
            popupHelper?.showAlternateStrip(v, alts) { picked ->
                triggerTapFeedback(v)
                commitPhoneticIfActive(addSpace = false)
                currentInputConnection?.commitText(picked, 1)
                updatePhoneticSuggestions()
            }
            true
        }
        return frame
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeSlideableSpacebar(weight: Float): Button {
        val orderedModes = activeBoardModes()
        return Button(this).apply {
            text = "◄   ${langMode.shortLabel}   ►"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(
                if (langMode == KeyboardLangMode.EN) ImeUiDrawables.COLOR_MUTED
                else ImeUiDrawables.COLOR_INK
            )
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_KEY,
                ImeUiDrawables.COLOR_KEY_LIP,
                ImeUiDrawables.COLOR_KEY_PRESS,
                cornerDp = 6
            )
            setPadding(0, 0, 0, dp(2))
            minWidth = 0
            minimumWidth = 0
            minHeight = dp(48)
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }

            var downX = 0f
            var slid = false
            var longPressOpened = false
            val slideThresholdPx = dp(30).toFloat()

            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        slid = false
                        longPressOpened = false
                        v.isPressed = true
                        spaceLongPressJob?.cancel()
                        spaceLongPressJob = serviceScope.launch {
                            delay(420L)
                            if (!slid && v.isAttachedToWindow) {
                                longPressOpened = true
                                v.isPressed = false
                                triggerTapFeedback(v)
                                popupHelper?.showLayoutPicker(
                                    anchor = v,
                                    modes = orderedModes.map { it.shortLabel to (it == langMode) }
                                ) { pickedIndex ->
                                    val chosen = orderedModes[pickedIndex]
                                    triggerTapFeedback(v)
                                    if (chosen != langMode) {
                                        switchLangMode(chosen)
                                    }
                                }
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downX
                        if (!longPressOpened && abs(dx) >= slideThresholdPx) {
                            spaceLongPressJob?.cancel()
                            val idx = orderedModes.indexOf(langMode).coerceAtLeast(0)
                            val nextIdx = if (dx > 0) {
                                (idx + 1) % orderedModes.size
                            } else {
                                (idx - 1 + orderedModes.size) % orderedModes.size
                            }
                            downX = event.rawX
                            slid = true
                            val targetMode = orderedModes[nextIdx]
                            triggerTapFeedback(v)
                            text = "◄   ${targetMode.shortLabel}   ►"
                            setTextColor(
                                if (targetMode == KeyboardLangMode.EN) ImeUiDrawables.COLOR_MUTED
                                else ImeUiDrawables.COLOR_LIME
                            )
                            langMode = targetMode
                            isSymbolsMode = false
                            isShifted = false
                            setStatus(
                                when (targetMode) {
                                    KeyboardLangMode.EN -> "English (QWERTY)"
                                    KeyboardLangMode.BANGLA_PHONETIC -> "Avro (Phonetic) • ami → আমি"
                                    KeyboardLangMode.BANGLA_DIRECT -> "Probhat (প্রভাত) • Direct Bangla keys"
                                    KeyboardLangMode.BANGLA_JATIYO -> "Jatiyo (জাতীয়) • National layout"
                                },
                                if (targetMode == KeyboardLangMode.EN) ImeUiDrawables.COLOR_MUTED
                                else ImeUiDrawables.COLOR_LIME
                            )
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        spaceLongPressJob?.cancel()
                        spaceLongPressJob = null
                        v.isPressed = false
                        if (longPressOpened) {
                            longPressOpened = false
                        } else if (slid) {
                            commitPhoneticIfActive(addSpace = false)
                            rebuildPanel()
                        } else {
                            triggerTapFeedback(v)
                            if (phoneticBuffer.isNotEmpty()) {
                                commitPhoneticIfActive(addSpace = true)
                            } else {
                                recordPrecedingWordBeforeBoundary()
                                currentInputConnection?.commitText(" ", 1)
                                updatePhoneticSuggestions()
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        spaceLongPressJob?.cancel()
                        spaceLongPressJob = null
                        v.isPressed = false
                        if (slid && !longPressOpened) {
                            commitPhoneticIfActive(addSpace = false)
                            rebuildPanel()
                        }
                        true
                    }
                    else -> false
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeBackspaceKey(weight: Float, keyHeightDp: Int = 46): ImageButton =
        ImageButton(this).apply {
            setImageResource(R.drawable.ic_kb_backspace)
            setColorFilter(ImeUiDrawables.COLOR_INK)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = "Backspace"
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_KEY_ALT,
                ImeUiDrawables.COLOR_KEY_ALT_LIP,
                ImeUiDrawables.COLOR_KEY_PRESS,
                cornerDp = 6
            )
            setPadding(dp(10), dp(10), dp(10), dp(12))
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(0, dp(keyHeightDp), weight).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.isPressed = true
                        triggerTapFeedback(v)
                        performSingleBackspace()
                        backspaceRepeatJob?.cancel()
                        backspaceRepeatJob = serviceScope.launch {
                            delay(360L)
                            var ticks = 0
                            while (v.isAttachedToWindow) {
                                if (ticks < 22 || phoneticBuffer.isNotEmpty()) {
                                    performSingleBackspace()
                                    if (ticks % 2 == 0) {
                                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                    delay(55L)
                                } else {
                                    deleteLastWord()
                                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    delay(110L)
                                }
                                ticks++
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.isPressed = false
                        backspaceRepeatJob?.cancel()
                        backspaceRepeatJob = null
                        updatePhoneticSuggestions()
                        true
                    }
                    else -> false
                }
            }
        }

    private fun performSingleBackspace() {
        if (phoneticBuffer.isNotEmpty()) {
            phoneticBuffer = phoneticBuffer.dropLast(1)
            val ic = currentInputConnection
            if (phoneticBuffer.isEmpty()) {
                ic?.setComposingText("", 1)
            } else {
                ic?.setComposingText(BanglaPhoneticEngine.transliterate(phoneticBuffer), 1)
            }
            updatePhoneticSuggestions()
            return
        }
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        deleteLastGrapheme(ic)
    }

    /**
     * Deletes one complete visual grapheme cluster (handles full surrogate-pair emojis,
     * skin-tone modifiers, flags, variation selectors, and ZWJ emojis in a single tap!).
     */
    private fun deleteLastGrapheme(ic: android.view.inputmethod.InputConnection) {
        val before = ic.getTextBeforeCursor(32, 0)?.toString()
        if (before.isNullOrEmpty()) {
            ic.deleteSurroundingText(1, 0)
            return
        }
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(before)
        val end = iterator.last()
        val prev = iterator.previous()
        val deleteCount = if (prev != BreakIterator.DONE && end > prev) {
            (end - prev).coerceAtLeast(1)
        } else if (before.length >= 2 && Character.isLowSurrogate(before.last())) {
            2
        } else {
            1
        }
        ic.deleteSurroundingText(deleteCount, 0)
    }

    private fun deleteLastWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        val trimmedLen = before.trimEnd().length
        val searchFrom = if (trimmedLen > 0) trimmedLen else before.length
        val spaceIdx = before.lastIndexOf(' ', searchFrom - 1)
        val count = if (spaceIdx == -1) before.length else (before.length - spaceIdx - 1).coerceAtLeast(1)
        ic.deleteSurroundingText(count, 0)
    }

    private fun makeTextActionKey(
        label: String,
        weight: Float,
        topColor: Int,
        lipColor: Int,
        fg: Int,
        textSp: Float = 12.5f,
        keyHeightDp: Int = 46,
        onClick: () -> Unit
    ): Button = Button(this).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp)
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(fg)
        background = ImeUiDrawables.ridmikKey(
            this@VibeKeyInputMethodService,
            topColor,
            lipColor,
            ImeUiDrawables.COLOR_KEY_PRESS,
            cornerDp = 6
        )
        setPadding(0, 0, 0, dp(2))
        minWidth = 0
        minimumWidth = 0
        minHeight = dp(keyHeightDp)
        stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(0, dp(keyHeightDp), weight).apply {
            setMargins(dp(2), 0, dp(2), 0)
        }
        setOnClickListener {
            triggerTapFeedback(it)
            onClick()
        }
    }

    private fun makeIconActionKey(
        iconRes: Int,
        weight: Float,
        topColor: Int,
        lipColor: Int,
        tint: Int,
        desc: String,
        keyHeightDp: Int = 46,
        onClick: () -> Unit
    ): ImageButton = ImageButton(this).apply {
        setImageResource(iconRes)
        setColorFilter(tint)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = desc
        background = ImeUiDrawables.ridmikKey(
            this@VibeKeyInputMethodService,
            topColor,
            lipColor,
            ImeUiDrawables.COLOR_KEY_PRESS,
            cornerDp = 6
        )
        setPadding(dp(10), dp(10), dp(10), dp(12))
        stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(0, dp(keyHeightDp), weight).apply {
            setMargins(dp(2), 0, dp(2), 0)
        }
        setOnClickListener {
            triggerTapFeedback(it)
            onClick()
        }
    }

    /**
     * Defers suggestion-bar mutations safely outside touch/click/draw traversal.
     */
    private fun updatePhoneticSuggestions() {
        val row = suggestionRow ?: return
        if (suggestionsPending) return
        suggestionsPending = true
        row.post {
            suggestionsPending = false
            if (suggestionRow === row) {
                updatePhoneticSuggestionsNow()
            }
        }
    }

    private fun showIdleToolbar() {
        if (statusFlashActive) return
        if (activePanel != KeyboardPanel.EMOJI) {
            topSuggestionFrame?.visibility = View.VISIBLE
        }
        suggestionRow?.visibility = View.INVISIBLE
        statusView?.visibility = View.GONE
    }

    private fun updatePhoneticSuggestionsNow() {
        val row = suggestionRow ?: return
        if (statusFlashActive) return

        // Only show the 3-word plain-text suggestion bar when actively typing a word!
        if (activePanel != KeyboardPanel.KEYS || isSymbolsMode) {
            lastSuggestionSignature = "IDLE_TOOLBAR"
            showIdleToolbar()
            return
        }

        // Case 1: Active Avro Phonetic buffer -> max 3 live predictive transliteration suggestions
        if (phoneticBuffer.isNotEmpty()) {
            val beforeForPrev = currentInputConnection?.getTextBeforeCursor(48, 0)?.toString().orEmpty()
            val suggestions = BanglaPhoneticEngine.suggestions(phoneticBuffer).take(3)
            renderTopWordSuggestions(
                sigPrefix = "AVRO_BUF",
                words = suggestions,
                onPick = { cand ->
                    val prevWord = KeyboardSuggestionEngine.extractPreviousWord(beforeForPrev)
                    PersonalDictionaryStore.recordWord(cand, prevWord, isLearningAllowed())
                    currentInputConnection?.commitText("$cand ", 1)
                    phoneticBuffer = ""
                    updatePhoneticSuggestions()
                }
            )
            return
        }

        val before = currentInputConnection?.getTextBeforeCursor(48, 0)?.toString().orEmpty()

        // Case 2: Active partial word in Direct Bangla (Probhat / Jatiyo)
        if (langMode.isDirectBangla) {
            val result = KeyboardSuggestionEngine.suggestBangla(before)
            if (result.prefixLength > 0 && result.candidates.isNotEmpty()) {
                renderTopWordSuggestions(
                    sigPrefix = "DIRECT_${langMode.name}_${result.prefixLength}",
                    words = result.candidates.take(3),
                    onPick = { cand ->
                        val ic = currentInputConnection ?: return@renderTopWordSuggestions
                        val prefixStripped = before.dropLast(result.prefixLength.coerceAtMost(before.length))
                        val prevWord = KeyboardSuggestionEngine.extractPreviousWord(prefixStripped)
                        PersonalDictionaryStore.recordWord(cand, prevWord, isLearningAllowed())
                        ic.deleteSurroundingText(result.prefixLength, 0)
                        ic.commitText("$cand ", 1)
                        updatePhoneticSuggestions()
                    }
                )
            } else {
                lastSuggestionSignature = "IDLE_TOOLBAR"
                showIdleToolbar()
            }
            return
        }

        // Case 3: Active partial word in English
        if (langMode == KeyboardLangMode.EN) {
            val result = KeyboardSuggestionEngine.suggestEnglish(before)
            if (result.prefixLength > 0 && result.candidates.isNotEmpty()) {
                renderTopWordSuggestions(
                    sigPrefix = "EN_${result.prefixLength}",
                    words = result.candidates.take(3),
                    onPick = { word ->
                        val ic = currentInputConnection ?: return@renderTopWordSuggestions
                        val prefixStripped = before.dropLast(result.prefixLength.coerceAtMost(before.length))
                        val prevWord = KeyboardSuggestionEngine.extractPreviousWord(prefixStripped)
                        PersonalDictionaryStore.recordWord(word, prevWord, isLearningAllowed())
                        ic.deleteSurroundingText(result.prefixLength, 0)
                        ic.commitText("$word ", 1)
                        updatePhoneticSuggestions()
                    }
                )
            } else {
                lastSuggestionSignature = "IDLE_TOOLBAR"
                showIdleToolbar()
            }
            return
        }

        // Idle -> show Ridmik single top icon toolbar (no kar pills, no idle words!)
        lastSuggestionSignature = "IDLE_TOOLBAR"
        showIdleToolbar()
    }

    /**
     * Renders EXACTLY up to 3 plain-text Ridmik word suggestions separated by subtle 1dp hairlines
     * inside the very top bar while the user is actively typing.
     */
    private fun renderTopWordSuggestions(
        sigPrefix: String,
        words: List<String>,
        onPick: (String) -> Unit
    ) {
        val row = suggestionRow ?: return
        val topThree = words.take(3)
        if (topThree.isEmpty()) {
            lastSuggestionSignature = "IDLE_TOOLBAR"
            showIdleToolbar()
            return
        }

        if (activePanel == KeyboardPanel.EMOJI) return
        topSuggestionFrame?.visibility = View.VISIBLE
        statusView?.visibility = View.GONE
        row.visibility = View.VISIBLE

        val sig = "$sigPrefix|${topThree.joinToString(",")}|${ImeUiDrawables.COLOR_LIME}|${ImeUiDrawables.COLOR_INK}"
        if (sig == lastSuggestionSignature) return
        lastSuggestionSignature = sig
        row.removeAllViews()

        topThree.forEachIndexed { idx, word ->
            val isPrimary = idx == 0
            val cell = TextView(this).apply {
                text = word
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isPrimary) 15.5f else 15f)
                typeface = if (isPrimary) Typeface.DEFAULT_BOLD else Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (isPrimary) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_INK)
                background = ImeUiDrawables.ridmikToolbarButtonBg(this@VibeKeyInputMethodService)
                setPadding(dp(8), 0, dp(8), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { v ->
                    triggerTapFeedback(v)
                    onPick(word)
                }
            }
            row.addView(cell)

            if (idx < topThree.lastIndex) {
                row.addView(
                    View(this).apply {
                        setBackgroundColor(Color.parseColor("#2A2A2A"))
                        layoutParams = LinearLayout.LayoutParams(dp(1), dp(22)).apply {
                            gravity = Gravity.CENTER_VERTICAL
                        }
                    }
                )
            }
        }
    }

    private fun isLearningAllowed(): Boolean {
        val info = currentInputEditorInfo ?: return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        ) {
            return false
        }
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        if (cls == InputType.TYPE_CLASS_TEXT) {
            if (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            ) {
                return false
            }
        } else if (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
            return false
        }
        return true
    }

    private fun recordPrecedingWordBeforeBoundary() {
        if (!isLearningAllowed()) return
        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        if (before.isEmpty() || before.last().isWhitespace()) return
        val lastWord = KeyboardSuggestionEngine.extractPreviousWord(before) ?: return
        val idx = before.lastIndexOf(lastWord)
        val prevWord = if (idx > 0) KeyboardSuggestionEngine.extractPreviousWord(before.substring(0, idx)) else null
        PersonalDictionaryStore.recordWord(lastWord, prevWord, allowLearning = true)
    }

    private fun commitPhoneticIfActive(addSpace: Boolean) {
        if (phoneticBuffer.isEmpty()) return
        val before = currentInputConnection?.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        val prevWord = KeyboardSuggestionEngine.extractPreviousWord(before)
        // Always commit the exact transliterated text shown in the editor (Ridmik/Avro behavior),
        // never silently replace it with an unrelated fuzzy/prefix guess on Space!
        val committed = BanglaPhoneticEngine.transliterate(phoneticBuffer)
        PersonalDictionaryStore.recordWord(committed, prevWord, isLearningAllowed())
        currentInputConnection?.commitText(if (addSpace) "$committed " else committed, 1)
        phoneticBuffer = ""
        updatePhoneticSuggestions()
    }

    // -------------------------------------------------------------------------
    // COPY / PASTE / CUT / SELECT ALL + CLIPBOARD HISTORY DRAWER
    // -------------------------------------------------------------------------
    private fun rebuildClipboardPanel(container: LinearLayout) {
        // Top header with back-to-keys pill
        container.addView(buildDrawerHeader("Copy, Paste & Clipboard"))

        // Quick Edit Action Row (all custom vector icons!)
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        actions.addView(makeEditActionTile(R.drawable.ic_kb_copy, "Copy") { performCopy() })
        actions.addView(makeEditActionTile(R.drawable.ic_kb_paste, "Paste") { performPaste() })
        actions.addView(makeEditActionTile(R.drawable.ic_kb_cut, "Cut") { performCut() })
        actions.addView(makeEditActionTile(R.drawable.ic_kb_select_all, "Select All") { performSelectAll() })
        container.addView(actions)

        // Scrollable recent copied clips
        recordCurrentClipboard()
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(146)
            )
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        if (clipboardHistory.isEmpty()) {
            list.addView(
                TextView(this).apply {
                    text = "No copied items yet. Copy any text to see it here."
                    setTextColor(ImeUiDrawables.COLOR_MUTED)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    gravity = Gravity.CENTER
                    setPadding(dp(16), dp(28), dp(16), dp(28))
                }
            )
        } else {
            clipboardHistory.forEach { clip ->
                val itemView = TextView(this).apply {
                    text = clip
                    maxLines = 2
                    setTextColor(ImeUiDrawables.COLOR_INK)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    background = ImeUiDrawables.ridmikKey(this@VibeKeyInputMethodService, ImeUiDrawables.COLOR_KEY, cornerDp = 8)
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                    setOnClickListener {
                        triggerTapFeedback(it)
                        currentInputConnection?.commitText(clip, 1)
                        setStatus("Pasted from clipboard", ImeUiDrawables.COLOR_LIME)
                    }
                }
                list.addView(itemView)
            }
        }
        scroll.addView(list)
        container.addView(scroll)
    }

    private fun makeEditActionTile(iconRes: Int, label: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = ImeUiDrawables.ridmikKey(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_KEY_ALT,
                ImeUiDrawables.COLOR_KEY_ALT_LIP,
                ImeUiDrawables.COLOR_KEY_PRESS,
                cornerDp = 8
            )
            setPadding(dp(6), dp(10), dp(6), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f).apply {
                setMargins(dp(3), 0, dp(3), 0)
            }
            addView(
                ImageView(this@VibeKeyInputMethodService).apply {
                    setImageResource(iconRes)
                    setColorFilter(ImeUiDrawables.COLOR_CYAN)
                    layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { bottomMargin = dp(4) }
                }
            )
            addView(
                TextView(this@VibeKeyInputMethodService).apply {
                    text = label
                    setTextColor(ImeUiDrawables.COLOR_INK)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    typeface = Typeface.DEFAULT_BOLD
                    maxLines = 1
                }
            )
            setOnClickListener {
                triggerTapFeedback(it)
                onClick()
            }
        }
    }

    private fun performCopy() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        val textToCopy = if (selected.isNotBlank()) {
            selected
        } else {
            ic.getTextBeforeCursor(200, 0)?.toString().orEmpty().trim()
        }
        if (textToCopy.isBlank()) {
            setStatus("Select or type text to copy", ImeUiDrawables.COLOR_MAGENTA)
            return
        }
        clipboardManager?.setPrimaryClip(ClipData.newPlainText("TransKey Clip", textToCopy))
        pushClipboardHistory(textToCopy)
        setStatus("Copied to clipboard", ImeUiDrawables.COLOR_LIME)
        rebuildPanel()
    }

    private fun performPaste() {
        val text = clipboardManager?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        if (text.isNullOrEmpty()) {
            setStatus("Clipboard is empty", ImeUiDrawables.COLOR_MAGENTA)
            return
        }
        currentInputConnection?.commitText(text, 1)
        setStatus("Pasted", ImeUiDrawables.COLOR_LIME)
    }

    private fun performCut() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        if (selected.isBlank()) {
            setStatus("Select text first to cut", ImeUiDrawables.COLOR_MAGENTA)
            return
        }
        clipboardManager?.setPrimaryClip(ClipData.newPlainText("TransKey Cut", selected))
        pushClipboardHistory(selected)
        ic.commitText("", 1)
        setStatus("Cut to clipboard", ImeUiDrawables.COLOR_LIME)
        rebuildPanel()
    }

    private fun performSelectAll() {
        currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
        setStatus("Selected all text", ImeUiDrawables.COLOR_CYAN)
    }

    private fun recordCurrentClipboard() {
        val text = try {
            clipboardManager?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
        } catch (_: Exception) {
            null
        }
        if (!text.isNullOrEmpty()) pushClipboardHistory(text)
    }

    private fun pushClipboardHistory(item: String) {
        clipboardHistory.remove(item)
        clipboardHistory.add(0, item)
        if (clipboardHistory.size > 15) clipboardHistory.removeAt(clipboardHistory.lastIndex)
    }

    private fun buildDrawerHeader(title: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(34)
        ).apply { bottomMargin = dp(6) }
        addView(
            TextView(this@VibeKeyInputMethodService).apply {
                text = title
                setTextColor(ImeUiDrawables.COLOR_INK)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(6), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        addView(
            ImageButton(this@VibeKeyInputMethodService).apply {
                setImageResource(R.drawable.ic_kb_close)
                setColorFilter(ImeUiDrawables.COLOR_MUTED)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                contentDescription = "Back to keys"
                background = ImeUiDrawables.ridmikToolbarButtonBg(this@VibeKeyInputMethodService)
                setPadding(dp(7), dp(7), dp(7), dp(7))
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                setOnClickListener {
                    activePanel = KeyboardPanel.KEYS
                    refreshToolbarHighlights()
                    rebuildPanel()
                }
            }
        )
    }

    // -------------------------------------------------------------------------
    // VOICE TYPING (Bangla bn-BD / English en-US via Android SpeechRecognizer)
    // -------------------------------------------------------------------------
    private fun toggleVoiceTyping() {
        if (isListening) {
            stopVoiceTyping()
            setStatus("Voice typing stopped", ImeUiDrawables.COLOR_MUTED)
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            setStatus("Allow Microphone in TransKey app first", ImeUiDrawables.COLOR_MAGENTA)
            try {
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        putExtra(EXTRA_REQUEST_MIC, true)
                    }
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed to open MainActivity for mic permission", e)
            }
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            setStatus("Voice typing not available on this device", ImeUiDrawables.COLOR_MAGENTA)
            return
        }

        val localeTag = if (langMode == KeyboardLangMode.EN) "en-US" else "bn-BD"
        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
            }
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    refreshToolbarHighlights()
                    setStatus(
                        if (localeTag == "bn-BD") "Listening বাংলা… Speak now" else "Listening English… Speak now",
                        ImeUiDrawables.COLOR_MAGENTA
                    )
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    setStatus("Processing speech…", ImeUiDrawables.COLOR_CYAN)
                }

                override fun onError(error: Int) {
                    isListening = false
                    refreshToolbarHighlights()
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Didn't hear clearly — tap mic to retry"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network issue — check internet for voice typing"
                        SpeechRecognizer.ERROR_AUDIO ->
                            "Microphone busy — close other audio apps"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Allow Microphone permission in TransKey app"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            "Voice engine busy — wait a moment & retry"
                        else -> "Voice typing failed — tap mic to retry"
                    }
                    setStatus(msg, ImeUiDrawables.COLOR_MAGENTA)
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    refreshToolbarHighlights()
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!spoken.isNullOrEmpty()) {
                        currentInputConnection?.commitText("$spoken ", 1)
                        setStatus("Inserted: \"$spoken\"", ImeUiDrawables.COLOR_LIME)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        setStatus("“$partial”", ImeUiDrawables.COLOR_CYAN)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            isListening = false
            refreshToolbarHighlights()
            Log.e(TAG, "Voice typing failed", e)
            setStatus("Voice typing error", ImeUiDrawables.COLOR_MAGENTA)
        }
    }

    private fun stopVoiceTyping() {
        if (isListening) {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
        }
        isListening = false
        refreshToolbarHighlights()
    }

    // -------------------------------------------------------------------------
    // LENS & AI TRANSFORM
    // -------------------------------------------------------------------------
    private fun handleLensToggle() {
        val toggled = VibeKeyLensAccessibilityService.toggleOverlayIfConnected()
        if (toggled) {
            val showing = VibeKeyLensAccessibilityService.isOverlayVisible.value
            refreshToolbarHighlights()
            setStatus(
                if (showing) "Drag the Lens over any chat message to see বাংলা" else "Lens hidden",
                if (showing) ImeUiDrawables.COLOR_CYAN else ImeUiDrawables.COLOR_MUTED
            )
        } else {
            setStatus("Enable TransKey Screen Lens in Accessibility Settings", ImeUiDrawables.COLOR_MAGENTA)
            try {
                startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) {
                Log.w(TAG, "Unable to open Accessibility settings", e)
            }
        }
    }

    private fun triggerTransform(requestedStyle: TranslateStyle? = null) {
        if (requestedStyle != null) {
            activeStyle = requestedStyle
        }
        val ic = currentInputConnection ?: return
        val pendingPhonetic = if (phoneticBuffer.isNotEmpty()) {
            BanglaPhoneticEngine.transliterate(phoneticBuffer)
        } else {
            ""
        }
        commitPhoneticIfActive(addSpace = false)

        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        val before = ic.getTextBeforeCursor(500, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(100, 0)?.toString().orEmpty()
        val pendingMissing = pendingPhonetic.isNotEmpty() && !before.endsWith(pendingPhonetic)
        val effectiveBefore = if (pendingMissing) before + pendingPhonetic else before
        val rawCombined = if (selected.isNotBlank()) selected else (effectiveBefore + after).trim()
        val targetText = rawCombined

        if (targetText.isBlank()) {
            setStatus("Type text first, then tap Gen-Z or Normal AI", ImeUiDrawables.COLOR_MAGENTA, 2600L)
            return
        }

        transformJob?.cancel()
        isTranslating = true
        refreshToolbarHighlights()
        val styleLabel = if (activeStyle == TranslateStyle.GEN_Z) "Gen-Z" else "Normal"
        setStatus("Translating ($styleLabel)…", ImeUiDrawables.COLOR_LIME, 12000L)

        val useSelection = selected.isNotBlank()
        val beforeLen = effectiveBefore.length
        val afterLen = after.length

        transformJob = serviceScope.launch {
            try {
                val result = repository.transformAndRecord(targetText, activeStyle)
                val currentIc = currentInputConnection ?: return@launch
                currentIc.beginBatchEdit()
                if (useSelection) {
                    currentIc.commitText(result.output, 1)
                } else {
                    currentIc.deleteSurroundingText(beforeLen, afterLen)
                    currentIc.commitText(result.output, 1)
                }
                currentIc.endBatchEdit()

                lastUndoBefore = targetText
                lastUndoAfter = result.output

                val modeLabel = when (result.mode) {
                    TransformMode.BN_TO_GENZ_EN -> "BN → GEN-Z"
                    TransformMode.BN_TO_NORMAL_EN -> "BN → EN"
                    TransformMode.EN_TO_BN -> "EN → বাংলা"
                }
                val speedText = if (result.latencyMs == 0L) "instant" else "${result.latencyMs} ms"
                setStatus("$modeLabel • $speedText", ImeUiDrawables.COLOR_LIME, 2000L)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "IME transform timed out", e)
                setStatus("Timed out. Try again.", ImeUiDrawables.COLOR_MAGENTA, 3500L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "IME transform failed", e)
                setStatus(e.localizedMessage ?: "Translate failed", ImeUiDrawables.COLOR_MAGENTA, 3800L)
            } finally {
                isTranslating = false
                refreshToolbarHighlights()
            }
        }
    }

    private fun performUndo() {
        val original = lastUndoBefore ?: return
        val replaced = lastUndoAfter ?: return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(replaced.length, 0)?.toString().orEmpty()
        ic.beginBatchEdit()
        if (before == replaced) {
            ic.deleteSurroundingText(replaced.length, 0)
            ic.commitText(original, 1)
            setStatus("Reverted original text", ImeUiDrawables.COLOR_INK)
        } else {
            setStatus("Text changed — undo cleared", ImeUiDrawables.COLOR_MUTED)
        }
        ic.endBatchEdit()
        lastUndoBefore = null
        lastUndoAfter = null
        refreshToolbarHighlights()
    }

    private fun switchToOtherKeyboard() {
        val switched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            switchToPreviousInputMethod()
        } else {
            false
        }
        if (!switched) {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
    }

    private fun setStatus(text: String, color: Int, durationMs: Long = 1600L) {
        val sv = statusView ?: return
        if (activePanel == KeyboardPanel.EMOJI) return
        statusFlashJob?.cancel()
        statusFlashActive = true
        topSuggestionFrame?.visibility = View.VISIBLE
        suggestionRow?.visibility = View.GONE
        sv.text = text
        sv.setTextColor(color)
        sv.visibility = View.VISIBLE
        statusFlashJob = serviceScope.launch {
            delay(durationMs)
            statusFlashActive = false
            sv.visibility = View.GONE
            lastSuggestionSignature = ""
            updatePhoneticSuggestions()
        }
    }

    private fun dp(value: Int): Int = ImeUiDrawables.dp(this, value)
}
