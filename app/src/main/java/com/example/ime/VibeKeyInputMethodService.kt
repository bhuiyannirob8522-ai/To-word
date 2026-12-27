package com.example.ime

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "VibeKeyIME"
const val EXTRA_REQUEST_MIC = "extra_request_mic_permission"

enum class KeyboardLangMode(val shortLabel: String) {
    EN("EN"),
    BANGLA_PHONETIC("অভ্র"),
    BANGLA_DIRECT("বাংলা")
}

private enum class KeyboardPanel {
    KEYS,
    CLIPBOARD,
    EMOJI
}

class VibeKeyInputMethodService : InputMethodService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: VibeKeyRepository
    private var clipboardManager: ClipboardManager? = null
    private var speechRecognizer: SpeechRecognizer? = null

    private var activeStyle: TranslateStyle = TranslateStyle.GEN_Z
    private var langMode: KeyboardLangMode = KeyboardLangMode.EN
    private var activePanel: KeyboardPanel = KeyboardPanel.KEYS
    private var activeEmojiCategory: EmojiCatalog.Category = EmojiCatalog.Category.SMILEYS
    private var isShifted: Boolean = false
    private var isSymbolsMode: Boolean = false
    private var isListening: Boolean = false

    // Live Avro/Ridmik phonetic word buffer
    private var phoneticBuffer: String = ""

    private var transformJob: Job? = null
    private var lastUndoBefore: String? = null
    private var lastUndoAfter: String? = null

    // In-session clipboard history & recent emojis
    private val clipboardHistory = mutableListOf<String>()
    private val recentEmojis = EmojiCatalog.defaultRecent.toMutableList()

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        recordCurrentClipboard()
        if (activePanel == KeyboardPanel.CLIPBOARD) rebuildPanel()
    }

    // Dynamic View references
    private var suggestionRow: LinearLayout? = null
    private var statusView: TextView? = null
    private var transformButton: Button? = null
    private var lensButton: ImageButton? = null
    private var micButton: ImageButton? = null
    private var clipButton: ImageButton? = null
    private var emojiButton: ImageButton? = null
    private var undoButton: ImageButton? = null
    private var panelContainer: LinearLayout? = null
    private val styleButtons = mutableMapOf<TranslateStyle, Button>()

    override fun onCreate() {
        super.onCreate()
        ensureFirebaseInitialized(this)
        ensureReleaseAppCheckInstalled(this)
        repository = VibeKeyRepository.getInstance(this)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboardManager?.addPrimaryClipChangedListener(clipListener)
        recordCurrentClipboard()

        serviceScope.launch {
            try {
                activeStyle = repository.settingsFlow.first().defaultStyle
                refreshStyleButtons()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load default style", e)
            }
        }
    }

    override fun onDestroy() {
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        stopVoiceTyping()
        speechRecognizer?.destroy()
        speechRecognizer = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onFinishInput() {
        stopVoiceTyping()
        phoneticBuffer = ""
        super.onFinishInput()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopVoiceTyping()
        super.onFinishInputView(finishingInput)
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
            updatePhoneticSuggestions()
        }
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(ImeUiDrawables.COLOR_BG_TOP, ImeUiDrawables.COLOR_BG_BOTTOM)
            )
            setPadding(dp(5), 0, dp(5), dp(14))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Subtle clean top hairline divider
        root.addView(
            View(this).apply {
                setBackgroundColor(Color.parseColor("#1FFFFFFF"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(1)
                ).apply { bottomMargin = dp(7) }
            }
        )

        // Frosted Glass Top Toolbar Tray (all custom vector icons — ZERO emoji buttons!)
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ImeUiDrawables.glassTray(this@VibeKeyInputMethodService, cornerDp = 999)
            setPadding(dp(5), dp(4), dp(5), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
                bottomMargin = dp(5)
            }
        }

        // Custom Lens Icon Button
        val lBtn = createToolbarIconButton(R.drawable.ic_kb_lens, "Screen Lens", ImeUiDrawables.COLOR_CYAN) {
            handleLensToggle()
        }
        lensButton = lBtn
        toolbar.addView(lBtn)

        // Custom Mic Voice Typing Button
        val mBtn = createToolbarIconButton(R.drawable.ic_kb_mic, "Voice Typing", ImeUiDrawables.COLOR_INK) {
            toggleVoiceTyping()
        }
        micButton = mBtn
        toolbar.addView(mBtn)

        // Custom Clipboard / Copy-Paste Drawer Button
        val cBtn = createToolbarIconButton(R.drawable.ic_kb_clipboard_bar, "Copy & Paste", ImeUiDrawables.COLOR_INK) {
            activePanel = if (activePanel == KeyboardPanel.CLIPBOARD) KeyboardPanel.KEYS else KeyboardPanel.CLIPBOARD
            refreshToolbarHighlights()
            rebuildPanel()
        }
        clipButton = cBtn
        toolbar.addView(cBtn)

        // Custom Emoji Picker Button
        val eBtn = createToolbarIconButton(R.drawable.ic_kb_emoji, "Emoji Picker", ImeUiDrawables.COLOR_INK) {
            activePanel = if (activePanel == KeyboardPanel.EMOJI) KeyboardPanel.KEYS else KeyboardPanel.EMOJI
            refreshToolbarHighlights()
            rebuildPanel()
        }
        emojiButton = eBtn
        toolbar.addView(eBtn)

        // Gen-Z / Normal compact pill switcher
        val pillGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#880B0E17"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(2), dp(2), dp(2), dp(2))
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(4)
            }
        }
        styleButtons.clear()
        TranslateStyle.entries.forEach { style ->
            val btn = Button(this).apply {
                text = if (style == TranslateStyle.NORMAL) "Normal" else "Gen-Z"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(4), 0, dp(4), 0)
                minWidth = 0
                minimumWidth = 0
                minHeight = dp(32)
                minimumHeight = dp(32)
                stateListAnimator = null
                layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f)
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    activeStyle = style
                    refreshStyleButtons()
                    setStatus(
                        "Style: ${if (style == TranslateStyle.GEN_Z) "Gen-Z" else "Normal English"} • Tap Translate",
                        ImeUiDrawables.COLOR_MUTED
                    )
                }
            }
            styleButtons[style] = btn
            pillGroup.addView(btn)
        }
        toolbar.addView(pillGroup)

        // Undo button (hidden until transform/paste)
        val uBtn = createToolbarIconButton(R.drawable.ic_kb_undo, "Undo", ImeUiDrawables.COLOR_INK) {
            performUndo()
        }.apply {
            visibility = View.GONE
        }
        undoButton = uBtn
        toolbar.addView(uBtn)

        // Glossy 3D Clay Translate pill
        val xformBtn = Button(this).apply {
            text = "AI"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ImeUiDrawables.COLOR_DARK_TEXT)
            background = ImeUiDrawables.clayPill(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_LIME,
                ImeUiDrawables.COLOR_LIME_PRESS
            )
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(12), 0, dp(12), 0)
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(36)
            )
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                triggerTransform()
            }
        }
        transformButton = xformBtn
        toolbar.addView(xformBtn)
        root.addView(toolbar)

        // Live Ridmik/Avro Phonetic Suggestions Row (visible when composing Banglish)
        val sRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(4), dp(1), dp(4), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(36)
            )
        }
        suggestionRow = sRow
        root.addView(sRow)

        // Subtle Status Strip
        val status = TextView(this).apply {
            text = "VibeKey • ${langMode.shortLabel} • Tap mic for voice or clipboard for copy/paste"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(ImeUiDrawables.COLOR_MUTED)
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(dp(6), dp(1), dp(6), dp(6))
        }
        statusView = status
        root.addView(status)

        // Main Panel Container (Keys / Clipboard Drawer / iOS-style Emoji Picker)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        panelContainer = container
        root.addView(container)

        refreshStyleButtons()
        refreshToolbarHighlights()
        rebuildPanel()
        return root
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
        background = ImeUiDrawables.clayGlassKey(
            this@VibeKeyInputMethodService,
            Color.parseColor("#1D2336"),
            Color.parseColor("#0D101B"),
            ImeUiDrawables.COLOR_KEY_PRESS,
            cornerDp = 999
        )
        setPadding(dp(7), dp(7), dp(7), dp(7))
        layoutParams = LinearLayout.LayoutParams(dp(35), dp(35)).apply {
            marginEnd = dp(3)
        }
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        }
    }

    private fun refreshToolbarHighlights() {
        val lensShowing = VibeKeyLensAccessibilityService.isOverlayVisible.value
        lensButton?.setColorFilter(if (lensShowing) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_CYAN)

        micButton?.apply {
            setColorFilter(if (isListening) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK)
            background = if (isListening) {
                ImeUiDrawables.clayPill(this@VibeKeyInputMethodService, ImeUiDrawables.COLOR_MAGENTA, ImeUiDrawables.COLOR_MAGENTA_LIP)
            } else {
                ImeUiDrawables.clayGlassKey(
                    this@VibeKeyInputMethodService,
                    Color.parseColor("#1D2336"),
                    Color.parseColor("#0D101B"),
                    ImeUiDrawables.COLOR_KEY_PRESS,
                    cornerDp = 999
                )
            }
        }

        clipButton?.setColorFilter(
            if (activePanel == KeyboardPanel.CLIPBOARD) ImeUiDrawables.COLOR_CYAN else ImeUiDrawables.COLOR_INK
        )
        emojiButton?.setColorFilter(
            if (activePanel == KeyboardPanel.EMOJI) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_INK
        )
    }

    private fun refreshStyleButtons() {
        styleButtons.forEach { (style, button) ->
            val selected = style == activeStyle
            val bg = if (!selected) {
                GradientDrawable().apply { setColor(Color.TRANSPARENT) }
            } else {
                ImeUiDrawables.clayPill(
                    this,
                    if (style == TranslateStyle.GEN_Z) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_CYAN,
                    if (style == TranslateStyle.GEN_Z) ImeUiDrawables.COLOR_LIME_PRESS else ImeUiDrawables.COLOR_CYAN_PRESS
                )
            }
            button.background = bg
            button.setTextColor(if (selected) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_MUTED)
        }
    }

    private fun rebuildPanel() {
        val container = panelContainer ?: return
        container.removeAllViews()
        when (activePanel) {
            KeyboardPanel.KEYS -> rebuildKeys(container)
            KeyboardPanel.CLIPBOARD -> rebuildClipboardPanel(container)
            KeyboardPanel.EMOJI -> rebuildEmojiPanel(container)
        }
        updatePhoneticSuggestions()
    }

    // -------------------------------------------------------------------------
    // KEYBOARD LAYOUTS (EN / Ridmik Avro Phonetic / Direct বাংলা)
    // -------------------------------------------------------------------------
    private fun rebuildKeys(container: LinearLayout) {
        when {
            isSymbolsMode -> buildSymbolKeys(container)
            langMode == KeyboardLangMode.BANGLA_DIRECT -> buildDirectBanglaKeys(container)
            else -> buildQwertyKeys(container, phoneticMode = langMode == KeyboardLangMode.BANGLA_PHONETIC)
        }
        container.addView(buildBottomControlRow())
    }

    private fun buildQwertyKeys(container: LinearLayout, phoneticMode: Boolean) {
        val row1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
        val row2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
        val row3 = listOf("z", "x", "c", "v", "b", "n", "m")

        container.addView(buildCharRow(row1, phoneticMode))
        val r2 = buildCharRow(row2, phoneticMode)
        r2.setPadding(dp(15), 0, dp(15), 0)
        container.addView(r2)

        val r3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        r3.addView(
            makeIconActionKey(
                iconRes = if (isShifted) R.drawable.ic_kb_shift_filled else R.drawable.ic_kb_shift,
                weight = 1.45f,
                topColor = if (isShifted) ImeUiDrawables.COLOR_CYAN else ImeUiDrawables.COLOR_KEY_ALT,
                lipColor = if (isShifted) ImeUiDrawables.COLOR_CYAN_LIP else ImeUiDrawables.COLOR_KEY_ALT_LIP,
                tint = if (isShifted) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK,
                desc = "Shift"
            ) {
                isShifted = !isShifted
                rebuildPanel()
            }
        )
        row3.forEach { r3.addView(makeCharKey(it, phoneticMode)) }
        r3.addView(makeBackspaceKey(weight = 1.45f))
        container.addView(r3)
    }

    private fun buildDirectBanglaKeys(container: LinearLayout) {
        val row1 = if (isShifted) {
            listOf("অ", "আ", "ই", "ঈ", "উ", "ঊ", "ঋ", "এ", "ঐ", "ও")
        } else {
            listOf("ক", "খ", "গ", "ঘ", "ঙ", "চ", "ছ", "জ", "ঝ", "ঞ")
        }
        val row2 = if (isShifted) {
            listOf("ঔ", "া", "ি", "ী", "ু", "ূ", "ৃ", "ে", "ৈ", "ো")
        } else {
            listOf("ট", "ঠ", "ড", "ঢ", "ণ", "ত", "থ", "দ", "ধ", "ন")
        }
        val row3 = if (isShifted) {
            listOf("ৌ", "্", "ং", "ঃ", "ঁ", "ড়", "ঢ়", "য়")
        } else {
            listOf("প", "ফ", "ব", "ভ", "ম", "য", "র", "ল")
        }
        val row4 = if (isShifted) {
            listOf("ৎ", "ক্ষ", "জ্ঞ", "শ্র", "।", "?", "!")
        } else {
            listOf("শ", "ষ", "স", "হ", "া", "ি", "ে")
        }

        container.addView(buildCharRow(row1, phoneticMode = false, fontSp = 17f, keyHeightDp = 42))
        container.addView(buildCharRow(row2, phoneticMode = false, fontSp = 17f, keyHeightDp = 42))
        container.addView(buildCharRow(row3, phoneticMode = false, fontSp = 17f, keyHeightDp = 42))

        val r4 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        r4.addView(
            makeIconActionKey(
                iconRes = if (isShifted) R.drawable.ic_kb_shift_filled else R.drawable.ic_kb_shift,
                weight = 1.35f,
                topColor = if (isShifted) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_KEY_ALT,
                lipColor = if (isShifted) ImeUiDrawables.COLOR_LIME_LIP else ImeUiDrawables.COLOR_KEY_ALT_LIP,
                tint = if (isShifted) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK,
                desc = "Bangla Layer",
                keyHeightDp = 42
            ) {
                isShifted = !isShifted
                rebuildPanel()
            }
        )
        row4.forEach { r4.addView(makeCharKey(it, phoneticMode = false, fontSp = 16.5f, keyHeightDp = 42)) }
        r4.addView(makeBackspaceKey(weight = 1.35f, keyHeightDp = 42))
        container.addView(r4)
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
        keyHeightDp: Int = 46
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            chars.forEach { addView(makeCharKey(it, phoneticMode, fontSp, keyHeightDp)) }
        }
    }

    private fun makeCharKey(
        rawChar: String,
        phoneticMode: Boolean,
        fontSp: Float = 18.5f,
        keyHeightDp: Int = 46
    ): Button {
        val display = if (!isSymbolsMode && langMode != KeyboardLangMode.BANGLA_DIRECT && isShifted) {
            rawChar.uppercase()
        } else {
            rawChar
        }
        return Button(this).apply {
            text = display
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSp)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ImeUiDrawables.COLOR_INK)
            background = ImeUiDrawables.clayGlassKey(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_KEY,
                ImeUiDrawables.COLOR_KEY_LIP,
                ImeUiDrawables.COLOR_KEY_PRESS
            )
            setPadding(0, 0, 0, dp(2))
            minWidth = 0
            minimumWidth = 0
            minHeight = dp(keyHeightDp)
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(0, dp(keyHeightDp), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
            setOnClickListener { view ->
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                if (phoneticMode && !isSymbolsMode) {
                    phoneticBuffer += display
                    updatePhoneticSuggestions()
                    val preview = BanglaPhoneticEngine.transliterate(phoneticBuffer)
                    currentInputConnection?.setComposingText(preview, 1)
                } else {
                    currentInputConnection?.commitText(display, 1)
                }
                if (isShifted && langMode != KeyboardLangMode.BANGLA_DIRECT) {
                    isShifted = false
                    rebuildPanel()
                }
            }
        }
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
                    weight = 1.3f,
                    topColor = ImeUiDrawables.COLOR_KEY_ALT,
                    lipColor = ImeUiDrawables.COLOR_KEY_ALT_LIP,
                    fg = ImeUiDrawables.COLOR_INK
                ) {
                    commitPhoneticIfActive(addSpace = false)
                    isSymbolsMode = !isSymbolsMode
                    rebuildPanel()
                }
            )

            // Language cycle pill (Ridmik style: EN -> অভ্র -> বাংলা)
            addView(
                makeTextActionKey(
                    label = langMode.shortLabel,
                    weight = 1.2f,
                    topColor = when (langMode) {
                        KeyboardLangMode.EN -> ImeUiDrawables.COLOR_KEY_ALT
                        KeyboardLangMode.BANGLA_PHONETIC -> Color.parseColor("#22324A")
                        KeyboardLangMode.BANGLA_DIRECT -> Color.parseColor("#22324A")
                    },
                    lipColor = when (langMode) {
                        KeyboardLangMode.EN -> ImeUiDrawables.COLOR_KEY_ALT_LIP
                        KeyboardLangMode.BANGLA_PHONETIC -> Color.parseColor("#131E2E")
                        KeyboardLangMode.BANGLA_DIRECT -> Color.parseColor("#131E2E")
                    },
                    fg = when (langMode) {
                        KeyboardLangMode.EN -> ImeUiDrawables.COLOR_INK
                        KeyboardLangMode.BANGLA_PHONETIC -> ImeUiDrawables.COLOR_LIME
                        KeyboardLangMode.BANGLA_DIRECT -> ImeUiDrawables.COLOR_LIME
                    },
                    textSp = 12f
                ) {
                    commitPhoneticIfActive(addSpace = false)
                    isSymbolsMode = false
                    isShifted = false
                    langMode = when (langMode) {
                        KeyboardLangMode.EN -> KeyboardLangMode.BANGLA_PHONETIC
                        KeyboardLangMode.BANGLA_PHONETIC -> KeyboardLangMode.BANGLA_DIRECT
                        KeyboardLangMode.BANGLA_DIRECT -> KeyboardLangMode.EN
                    }
                    setStatus(
                        when (langMode) {
                            KeyboardLangMode.EN -> "English QWERTY"
                            KeyboardLangMode.BANGLA_PHONETIC -> "অভ্র Phonetic • Type Banglish (e.g. ami) → আমি"
                            KeyboardLangMode.BANGLA_DIRECT -> "বাংলা Direct • Tap shift for স্বরবর্ণ & কার"
                        },
                        when (langMode) {
                            KeyboardLangMode.EN -> ImeUiDrawables.COLOR_MUTED
                            KeyboardLangMode.BANGLA_PHONETIC -> ImeUiDrawables.COLOR_CYAN
                            KeyboardLangMode.BANGLA_DIRECT -> ImeUiDrawables.COLOR_LIME
                        }
                    )
                    rebuildPanel()
                }
            )

            // Globe system keyboard switch
            addView(
                makeIconActionKey(
                    iconRes = R.drawable.ic_kb_globe,
                    weight = 0.95f,
                    topColor = ImeUiDrawables.COLOR_KEY_ALT,
                    lipColor = ImeUiDrawables.COLOR_KEY_ALT_LIP,
                    tint = ImeUiDrawables.COLOR_INK,
                    desc = "Switch keyboard"
                ) {
                    switchToOtherKeyboard()
                }
            )

            // Spacebar displaying active mode cleanly
            addView(
                makeTextActionKey(
                    label = when (langMode) {
                        KeyboardLangMode.EN -> "VibeKey"
                        KeyboardLangMode.BANGLA_PHONETIC -> "অভ্র · Space"
                        KeyboardLangMode.BANGLA_DIRECT -> "বাংলা · Space"
                    },
                    weight = 3.2f,
                    topColor = ImeUiDrawables.COLOR_KEY,
                    lipColor = ImeUiDrawables.COLOR_KEY_LIP,
                    fg = ImeUiDrawables.COLOR_MUTED,
                    textSp = 12f
                ) {
                    if (phoneticBuffer.isNotEmpty()) {
                        commitPhoneticIfActive(addSpace = true)
                    } else {
                        currentInputConnection?.commitText(" ", 1)
                    }
                }
            )

            // Period / Dari
            addView(
                makeTextActionKey(
                    label = if (langMode == KeyboardLangMode.EN) "." else "।",
                    weight = 0.85f,
                    topColor = ImeUiDrawables.COLOR_KEY,
                    lipColor = ImeUiDrawables.COLOR_KEY_LIP,
                    fg = ImeUiDrawables.COLOR_INK,
                    textSp = 17f
                ) {
                    commitPhoneticIfActive(addSpace = false)
                    currentInputConnection?.commitText(if (langMode == KeyboardLangMode.EN) "." else "।", 1)
                }
            )

            // Custom Vector Enter Key
            addView(
                makeIconActionKey(
                    iconRes = R.drawable.ic_kb_enter,
                    weight = 1.45f,
                    topColor = ImeUiDrawables.COLOR_LIME,
                    lipColor = ImeUiDrawables.COLOR_LIME_LIP,
                    tint = ImeUiDrawables.COLOR_DARK_TEXT,
                    desc = "Enter"
                ) {
                    commitPhoneticIfActive(addSpace = false)
                    val ic = currentInputConnection ?: return@makeIconActionKey
                    val action = currentInputEditorInfo?.imeOptions ?: EditorInfo.IME_ACTION_NONE
                    val masked = action and EditorInfo.IME_MASK_ACTION
                    if (masked != EditorInfo.IME_ACTION_NONE && masked != EditorInfo.IME_ACTION_UNSPECIFIED) {
                        ic.performEditorAction(masked)
                    } else {
                        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
                        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
                    }
                }
            )
        }
    }

    private fun makeBackspaceKey(weight: Float, keyHeightDp: Int = 46): ImageButton =
        makeIconActionKey(
            iconRes = R.drawable.ic_kb_backspace,
            weight = weight,
            topColor = ImeUiDrawables.COLOR_KEY_ALT,
            lipColor = ImeUiDrawables.COLOR_KEY_ALT_LIP,
            tint = ImeUiDrawables.COLOR_INK,
            desc = "Backspace",
            keyHeightDp = keyHeightDp
        ) {
            if (phoneticBuffer.isNotEmpty()) {
                phoneticBuffer = phoneticBuffer.dropLast(1)
                val ic = currentInputConnection
                if (phoneticBuffer.isEmpty()) {
                    ic?.setComposingText("", 1)
                } else {
                    ic?.setComposingText(BanglaPhoneticEngine.transliterate(phoneticBuffer), 1)
                }
                updatePhoneticSuggestions()
            } else {
                val ic = currentInputConnection ?: return@makeIconActionKey
                val selected = ic.getSelectedText(0)
                if (selected.isNullOrEmpty()) {
                    ic.deleteSurroundingText(1, 0)
                } else {
                    ic.commitText("", 1)
                }
            }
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
        background = ImeUiDrawables.clayGlassKey(
            this@VibeKeyInputMethodService,
            topColor,
            lipColor,
            ImeUiDrawables.COLOR_KEY_PRESS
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
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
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
        background = ImeUiDrawables.clayGlassKey(
            this@VibeKeyInputMethodService,
            topColor,
            lipColor,
            ImeUiDrawables.COLOR_KEY_PRESS
        )
        setPadding(dp(10), dp(10), dp(10), dp(12))
        stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(0, dp(keyHeightDp), weight).apply {
            setMargins(dp(2), 0, dp(2), 0)
        }
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        }
    }

    private fun updatePhoneticSuggestions() {
        val row = suggestionRow ?: return
        row.removeAllViews()
        if (phoneticBuffer.isEmpty() || activePanel != KeyboardPanel.KEYS) {
            row.visibility = View.GONE
            return
        }
        row.visibility = View.VISIBLE
        val suggestions = BanglaPhoneticEngine.suggestions(phoneticBuffer)
        suggestions.forEachIndexed { idx, cand ->
            val chip = Button(this).apply {
                text = cand
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = if (idx == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (idx == 0) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK)
                background = if (idx == 0) {
                    ImeUiDrawables.clayPill(this@VibeKeyInputMethodService, ImeUiDrawables.COLOR_LIME, ImeUiDrawables.COLOR_LIME_PRESS)
                } else {
                    ImeUiDrawables.glassTray(this@VibeKeyInputMethodService, cornerDp = 999)
                }
                minHeight = dp(30)
                minimumHeight = dp(30)
                setPadding(dp(12), 0, dp(12), 0)
                stateListAnimator = null
                layoutParams = LinearLayout.LayoutParams(0, dp(30), 1f).apply {
                    marginEnd = if (idx < suggestions.lastIndex) dp(5) else 0
                }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    currentInputConnection?.commitText("$cand ", 1)
                    phoneticBuffer = ""
                    updatePhoneticSuggestions()
                }
            }
            row.addView(chip)
        }
    }

    private fun commitPhoneticIfActive(addSpace: Boolean) {
        if (phoneticBuffer.isEmpty()) return
        val top = BanglaPhoneticEngine.suggestions(phoneticBuffer).firstOrNull() ?: phoneticBuffer
        currentInputConnection?.commitText(if (addSpace) "$top " else top, 1)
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
                    background = ImeUiDrawables.glassTray(this@VibeKeyInputMethodService, cornerDp = 14)
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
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
            background = ImeUiDrawables.clayGlassKey(
                this@VibeKeyInputMethodService,
                ImeUiDrawables.COLOR_KEY,
                ImeUiDrawables.COLOR_KEY_LIP,
                ImeUiDrawables.COLOR_KEY_PRESS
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
                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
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
        clipboardManager?.setPrimaryClip(ClipData.newPlainText("VibeKey Clip", textToCopy))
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
        clipboardManager?.setPrimaryClip(ClipData.newPlainText("VibeKey Cut", selected))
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

    // -------------------------------------------------------------------------
    // iOS-STYLE EMOJI PICKER DRAWER (custom vector category icons!)
    // -------------------------------------------------------------------------
    private fun rebuildEmojiPanel(container: LinearLayout) {
        val emojis = if (activeEmojiCategory == EmojiCatalog.Category.RECENT) {
            recentEmojis
        } else {
            EmojiCatalog.byCategory[activeEmojiCategory].orEmpty()
        }

        val scroll = ScrollView(this).apply {
            background = ImeUiDrawables.glassTray(this@VibeKeyInputMethodService, cornerDp = 18)
            setPadding(dp(4), dp(6), dp(4), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(194)
            ).apply { bottomMargin = dp(6) }
        }

        val grid = GridLayout(this).apply {
            columnCount = 7
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        emojis.forEach { emoji ->
            val cell = TextView(this).apply {
                text = emoji
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 25f)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(44)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    currentInputConnection?.commitText(emoji, 1)
                    recentEmojis.remove(emoji)
                    recentEmojis.add(0, emoji)
                    if (recentEmojis.size > 28) recentEmojis.removeAt(recentEmojis.lastIndex)
                }
            }
            grid.addView(cell)
        }
        scroll.addView(grid)
        container.addView(scroll)

        // iPhone-inspired bottom category bar: [ABC] [custom icon tabs...] [Backspace]
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(42)
            )
        }
        tabBar.addView(
            makeTextActionKey(
                label = "ABC",
                weight = 1.4f,
                topColor = ImeUiDrawables.COLOR_KEY_ALT,
                lipColor = ImeUiDrawables.COLOR_KEY_ALT_LIP,
                fg = ImeUiDrawables.COLOR_INK,
                keyHeightDp = 40
            ) {
                activePanel = KeyboardPanel.KEYS
                refreshToolbarHighlights()
                rebuildPanel()
            }
        )
        EmojiCatalog.Category.entries.forEach { cat ->
            val selected = cat == activeEmojiCategory
            tabBar.addView(
                ImageButton(this).apply {
                    setImageResource(cat.iconRes)
                    setColorFilter(if (selected) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_MUTED)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    contentDescription = cat.label
                    background = if (selected) {
                        ImeUiDrawables.glassTray(this@VibeKeyInputMethodService, cornerDp = 12)
                    } else {
                        null
                    }
                    setPadding(dp(7), dp(7), dp(7), dp(7))
                    layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        activeEmojiCategory = cat
                        rebuildPanel()
                    }
                }
            )
        }
        tabBar.addView(makeBackspaceKey(weight = 1.3f, keyHeightDp = 40))
        container.addView(tabBar)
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
                background = ImeUiDrawables.glassTray(this@VibeKeyInputMethodService, cornerDp = 999)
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
            setStatus("Allow Microphone in VibeKey app first", ImeUiDrawables.COLOR_MAGENTA)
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
                            "Allow Microphone permission in VibeKey app"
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
            setStatus("Enable VibeKey Screen Lens in Accessibility Settings", ImeUiDrawables.COLOR_MAGENTA)
            try {
                startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) {
                Log.w(TAG, "Unable to open Accessibility settings", e)
            }
        }
    }

    private fun triggerTransform() {
        commitPhoneticIfActive(addSpace = false)
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        val before = ic.getTextBeforeCursor(500, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(100, 0)?.toString().orEmpty()
        val targetText = if (selected.isNotBlank()) selected else (before + after).trim()

        if (targetText.isBlank()) {
            setStatus("Type text first, then tap AI", ImeUiDrawables.COLOR_MAGENTA)
            return
        }

        if (!ensureFirebaseInitialized(this)) {
            setStatus("Firebase config missing in this APK build", ImeUiDrawables.COLOR_MAGENTA)
            return
        }

        transformJob?.cancel()
        transformButton?.isEnabled = false
        transformButton?.text = "…"
        val styleLabel = if (activeStyle == TranslateStyle.GEN_Z) "Gen-Z" else "Normal"
        setStatus("Translating ($styleLabel)…", ImeUiDrawables.COLOR_CYAN)

        val useSelection = selected.isNotBlank()
        val beforeLen = before.length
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
                undoButton?.visibility = View.VISIBLE

                val modeLabel = when (result.mode) {
                    TransformMode.BN_TO_GENZ_EN -> "BN → GEN-Z"
                    TransformMode.BN_TO_NORMAL_EN -> "BN → EN"
                    TransformMode.EN_TO_BN -> "EN → বাংলা"
                }
                val speedText = if (result.latencyMs == 0L) "instant" else "${result.latencyMs} ms"
                setStatus("$modeLabel • $speedText", ImeUiDrawables.COLOR_LIME)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "IME transform timed out", e)
                setStatus("Timed out. Try again.", ImeUiDrawables.COLOR_MAGENTA)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "IME transform failed", e)
                setStatus(e.localizedMessage ?: "Translate failed", ImeUiDrawables.COLOR_MAGENTA)
            } finally {
                transformButton?.isEnabled = true
                transformButton?.text = "AI"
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
            setStatus("Reverted original text", ImeUiDrawables.COLOR_MUTED)
        } else {
            setStatus("Text changed — undo cleared", ImeUiDrawables.COLOR_MUTED)
        }
        ic.endBatchEdit()
        lastUndoBefore = null
        lastUndoAfter = null
        undoButton?.visibility = View.GONE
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

    private fun setStatus(text: String, color: Int) {
        statusView?.text = text
        statusView?.setTextColor(color)
    }

    private fun dp(value: Int): Int = ImeUiDrawables.dp(this, value)
}
