package com.example.ime

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.provider.Settings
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
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.TransformMode
import com.example.data.TranslateStyle
import com.example.data.VibeKeyRepository
import com.google.firebase.FirebaseApp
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

class VibeKeyInputMethodService : InputMethodService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: VibeKeyRepository

    private var activeStyle: TranslateStyle = TranslateStyle.GEN_Z
    private var isShifted: Boolean = false
    private var isSymbolsMode: Boolean = false
    private var transformJob: Job? = null
    private var lastUndoBefore: String? = null
    private var lastUndoAfter: String? = null

    private var statusView: TextView? = null
    private var transformButton: Button? = null
    private var lensButton: Button? = null
    private var undoButton: Button? = null
    private var keysContainer: LinearLayout? = null
    private val styleButtons = mutableMapOf<TranslateStyle, Button>()

    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            try {
                FirebaseApp.initializeApp(this)
            } catch (e: Exception) {
                Log.w(TAG, "FirebaseApp init inside IME failed", e)
            }
        }
        repository = VibeKeyRepository.getInstance(this)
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
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(COLOR_BG_TOP, COLOR_BG_BOTTOM)
            )
            setPadding(dp(5), 0, dp(5), dp(14))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Iridescent top hairline accent bar separating keyboard from chat app
        val glowDivider = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.TRANSPARENT,
                    COLOR_LIME,
                    COLOR_CYAN,
                    COLOR_MAGENTA,
                    Color.TRANSPARENT
                )
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(2)
            ).apply {
                bottomMargin = dp(8)
            }
        }
        root.addView(glowDivider)

        // Sleek Floating Top Toolbar: [ 🔍 ] [ Gen-Z | Normal ] [ Undo ] [ Translate ]
        val vibeBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
                bottomMargin = dp(5)
            }
        }

        // Magnifying Glass Screen Lens trigger button
        val lBtn = Button(this).apply {
            text = "🔍"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            background = pillButtonBg(COLOR_KEY_ALT, COLOR_KEY_PRESS, COLOR_CYAN_BORDER)
            setPadding(0, 0, 0, 0)
            minWidth = 0
            minimumWidth = 0
            minHeight = dp(40)
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(40)).apply {
                marginEnd = dp(5)
            }
            setOnClickListener { handleLensToggle() }
        }
        lensButton = lBtn
        vibeBar.addView(lBtn)

        // Pill wrapper for Gen-Z / Normal
        val pillGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(COLOR_PILL_TRACK)
                setStroke(dp(1), COLOR_BORDER)
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                marginEnd = dp(5)
            }
        }

        styleButtons.clear()
        TranslateStyle.entries.forEach { style ->
            val btn = Button(this).apply {
                text = if (style == TranslateStyle.NORMAL) "Normal" else "Gen-Z"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(6), 0, dp(6), 0)
                minWidth = 0
                minimumWidth = 0
                minHeight = dp(34)
                minimumHeight = dp(34)
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f)
                setOnClickListener {
                    activeStyle = style
                    refreshStyleButtons()
                    setStatus(
                        "Mode: ${if (style == TranslateStyle.GEN_Z) "Gen-Z" else "Normal English"} • Tap Translate",
                        COLOR_MUTED
                    )
                }
            }
            styleButtons[style] = btn
            pillGroup.addView(btn)
        }
        vibeBar.addView(pillGroup)

        val undoBtn = Button(this).apply {
            text = "↩"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(COLOR_INK)
            background = pillButtonBg(COLOR_KEY_ALT, COLOR_KEY_PRESS, COLOR_BORDER)
            visibility = View.GONE
            minWidth = 0
            minimumWidth = 0
            setPadding(0, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(40)).apply {
                marginEnd = dp(5)
            }
            setOnClickListener { performUndo() }
        }
        undoButton = undoBtn
        vibeBar.addView(undoBtn)

        val xformBtn = Button(this).apply {
            text = "Translate"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COLOR_LIME_TEXT)
            background = pillButtonBg(COLOR_LIME, COLOR_LIME_PRESS, 0)
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(12), 0, dp(12), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(40)
            )
            setOnClickListener { triggerTransform() }
        }
        transformButton = xformBtn
        vibeBar.addView(xformBtn)
        root.addView(vibeBar)

        // Subtle status strip
        val status = TextView(this).apply {
            text = "VibeKey • Tap 🔍 to drag-translate chats in বাংলা"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(COLOR_MUTED)
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(dp(6), dp(1), dp(6), dp(7))
        }
        statusView = status
        root.addView(status)

        // Key rows container
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        keysContainer = container
        root.addView(container)

        refreshStyleButtons()
        rebuildKeys()
        return root
    }

    private fun handleLensToggle() {
        val toggled = VibeKeyLensAccessibilityService.toggleOverlayIfConnected()
        if (toggled) {
            val showing = VibeKeyLensAccessibilityService.isOverlayVisible.value
            lensButton?.background = pillButtonBg(
                if (showing) COLOR_CYAN else COLOR_KEY_ALT,
                COLOR_KEY_PRESS,
                if (showing) 0 else COLOR_CYAN_BORDER
            )
            setStatus(
                if (showing) "🔍 Drag the lens over any message to see বাংলা" else "Lens hidden",
                if (showing) COLOR_CYAN else COLOR_MUTED
            )
        } else {
            setStatus("Enable VibeKey Screen Lens in Accessibility Settings", COLOR_MAGENTA)
            try {
                startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK
                    )
                )
            } catch (e: Exception) {
                Log.w(TAG, "Unable to open Accessibility settings", e)
            }
        }
    }

    private fun refreshStyleButtons() {
        styleButtons.forEach { (style, button) ->
            val selected = style == activeStyle
            val bg = when {
                !selected -> Color.TRANSPARENT
                style == TranslateStyle.GEN_Z -> COLOR_LIME
                else -> COLOR_CYAN
            }
            val fg = if (selected) COLOR_DARK_TEXT else COLOR_MUTED
            button.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(bg)
            }
            button.setTextColor(fg)
        }
    }

    private fun rebuildKeys() {
        val container = keysContainer ?: return
        container.removeAllViews()

        val rows = if (isSymbolsMode) {
            listOf(
                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
                listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/"),
                listOf("*", "\"", "'", ":", ";", "!", "?")
            )
        } else {
            listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m")
            )
        }

        // Row 1
        container.addView(buildCharRow(rows[0]))

        // Row 2
        val row2 = buildCharRow(rows[1])
        if (!isSymbolsMode) {
            row2.setPadding(dp(16), 0, dp(16), 0)
        }
        container.addView(row2)

        // Row 3 with Shift + Backspace
        val row3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(7)
            }
        }
        if (!isSymbolsMode) {
            row3.addView(
                makeActionKey(
                    label = if (isShifted) "⬆" else "⇧",
                    weight = 1.45f,
                    topColor = if (isShifted) COLOR_CYAN else COLOR_KEY_ALT,
                    lipColor = if (isShifted) COLOR_CYAN_LIP else COLOR_KEY_ALT_LIP,
                    pressColor = COLOR_KEY_PRESS,
                    fg = if (isShifted) COLOR_DARK_TEXT else COLOR_INK
                ) {
                    isShifted = !isShifted
                    rebuildKeys()
                }
            )
        }
        rows[2].forEach { ch ->
            row3.addView(makeCharKey(ch))
        }
        row3.addView(
            makeActionKey(
                label = "⌫",
                weight = 1.45f,
                topColor = COLOR_KEY_ALT,
                lipColor = COLOR_KEY_ALT_LIP,
                pressColor = COLOR_KEY_PRESS,
                fg = COLOR_INK
            ) {
                val ic = currentInputConnection ?: return@makeActionKey
                val selected = ic.getSelectedText(0)
                if (selected.isNullOrEmpty()) {
                    ic.deleteSurroundingText(1, 0)
                } else {
                    ic.commitText("", 1)
                }
            }
        )
        container.addView(row3)

        // Bottom control row
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        bottomRow.addView(
            makeActionKey(
                label = if (isSymbolsMode) "ABC" else "?123",
                weight = 1.45f,
                topColor = COLOR_KEY_ALT,
                lipColor = COLOR_KEY_ALT_LIP,
                pressColor = COLOR_KEY_PRESS,
                fg = COLOR_INK
            ) {
                isSymbolsMode = !isSymbolsMode
                rebuildKeys()
            }
        )
        bottomRow.addView(
            makeActionKey(
                label = "🌐",
                weight = 1.05f,
                topColor = COLOR_KEY_ALT,
                lipColor = COLOR_KEY_ALT_LIP,
                pressColor = COLOR_KEY_PRESS,
                fg = COLOR_INK
            ) {
                switchToOtherKeyboard()
            }
        )
        bottomRow.addView(
            makeActionKey(
                label = ",",
                weight = 0.85f,
                topColor = COLOR_KEY,
                lipColor = COLOR_KEY_LIP,
                pressColor = COLOR_KEY_PRESS,
                fg = COLOR_INK
            ) {
                currentInputConnection?.commitText(",", 1)
            }
        )
        bottomRow.addView(
            makeActionKey(
                label = "VibeKey",
                weight = 3.9f,
                topColor = COLOR_KEY,
                lipColor = COLOR_KEY_LIP,
                pressColor = COLOR_KEY_PRESS,
                fg = COLOR_MUTED,
                textSp = 13f
            ) {
                currentInputConnection?.commitText(" ", 1)
            }
        )
        bottomRow.addView(
            makeActionKey(
                label = ".",
                weight = 0.85f,
                topColor = COLOR_KEY,
                lipColor = COLOR_KEY_LIP,
                pressColor = COLOR_KEY_PRESS,
                fg = COLOR_INK
            ) {
                currentInputConnection?.commitText(".", 1)
            }
        )
        bottomRow.addView(
            makeActionKey(
                label = "↵",
                weight = 1.55f,
                topColor = COLOR_LIME,
                lipColor = COLOR_LIME_LIP,
                pressColor = COLOR_LIME_PRESS,
                fg = COLOR_DARK_TEXT,
                textSp = 16f
            ) {
                val ic = currentInputConnection ?: return@makeActionKey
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
        container.addView(bottomRow)
    }

    private fun buildCharRow(chars: List<String>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(7)
            }
            chars.forEach { addView(makeCharKey(it)) }
        }
    }

    private fun makeCharKey(rawChar: String): Button {
        val display = if (!isSymbolsMode && isShifted) rawChar.uppercase() else rawChar
        return Button(this).apply {
            text = display
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(COLOR_INK)
            background = tactileKeyBg(COLOR_KEY, COLOR_KEY_LIP, COLOR_KEY_PRESS)
            setPadding(0, 0, 0, dp(2))
            minWidth = 0
            minimumWidth = 0
            minHeight = dp(46)
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
            setOnClickListener { view ->
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                currentInputConnection?.commitText(display, 1)
                if (isShifted) {
                    isShifted = false
                    rebuildKeys()
                }
            }
        }
    }

    private fun makeActionKey(
        label: String,
        weight: Float,
        topColor: Int,
        lipColor: Int,
        pressColor: Int,
        fg: Int,
        textSp: Float = 13.5f,
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fg)
            background = tactileKeyBg(topColor, lipColor, pressColor)
            setPadding(0, 0, 0, dp(2))
            minWidth = 0
            minimumWidth = 0
            minHeight = dp(46)
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(0, dp(46), weight).apply {
                setMargins(dp(2), 0, dp(2), 0)
            }
            setOnClickListener { view ->
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
        }
    }

    private fun tactileKeyBg(topColor: Int, lipColor: Int, pressedColor: Int): Drawable {
        val radius = dp(11).toFloat()
        val normalLip = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(lipColor)
        }
        val topHighlight = adjustColorBrightness(topColor, 1.14f)
        val bottomShade = adjustColorBrightness(topColor, 0.90f)
        val normalTop = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(topHighlight, bottomShade)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setStroke(dp(1), Color.parseColor("#24FFFFFF"))
        }
        val normal = LayerDrawable(arrayOf(normalLip, normalTop)).apply {
            setLayerInset(1, 0, 0, 0, dp(3))
        }

        val pressedTop = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(pressedColor, topColor)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setStroke(dp(1), COLOR_LIME)
        }
        val pressed = LayerDrawable(arrayOf(normalLip, pressedTop)).apply {
            setLayerInset(1, 0, dp(2), 0, dp(1))
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun adjustColorBrightness(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    private fun pillButtonBg(normalColor: Int, pressedColor: Int, strokeColor: Int): Drawable {
        val radius = dp(999).toFloat()
        val normal = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(normalColor)
            if (strokeColor != 0) setStroke(dp(1), strokeColor)
        }
        val pressed = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(pressedColor)
            if (strokeColor != 0) setStroke(dp(1), strokeColor)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun triggerTransform() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        val before = ic.getTextBeforeCursor(500, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(100, 0)?.toString().orEmpty()
        val targetText = if (selected.isNotBlank()) selected else (before + after).trim()

        if (targetText.isBlank()) {
            setStatus("Type text first, then tap Translate", COLOR_MAGENTA)
            return
        }

        transformJob?.cancel()
        transformButton?.isEnabled = false
        transformButton?.text = "…"
        val styleLabel = if (activeStyle == TranslateStyle.GEN_Z) "Gen-Z" else "Normal"
        setStatus("Translating ($styleLabel)…", COLOR_CYAN)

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
                setStatus("$modeLabel • $speedText", COLOR_LIME)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "IME transform timed out", e)
                setStatus("Timed out. Try again.", COLOR_MAGENTA)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "IME transform failed", e)
                setStatus(e.localizedMessage ?: "Translate failed", COLOR_MAGENTA)
            } finally {
                transformButton?.isEnabled = true
                transformButton?.text = "Translate"
            }
        }
    }

    private fun performUndo() {
        val original = lastUndoBefore ?: return
        val replaced = lastUndoAfter ?: return
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(replaced.length, 0)
        ic.commitText(original, 1)
        ic.endBatchEdit()
        lastUndoBefore = null
        lastUndoAfter = null
        undoButton?.visibility = View.GONE
        setStatus("Reverted original text", COLOR_MUTED)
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

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    private companion object {
        val COLOR_BG_TOP = Color.parseColor("#0D0F17")
        val COLOR_BG_BOTTOM = Color.parseColor("#08090E")
        val COLOR_PILL_TRACK = Color.parseColor("#131620")
        val COLOR_KEY = Color.parseColor("#212636")
        val COLOR_KEY_LIP = Color.parseColor("#11141E")
        val COLOR_KEY_ALT = Color.parseColor("#161A26")
        val COLOR_KEY_ALT_LIP = Color.parseColor("#0B0D14")
        val COLOR_KEY_PRESS = Color.parseColor("#323A52")
        val COLOR_BORDER = Color.parseColor("#262C3E")
        val COLOR_CYAN_BORDER = Color.parseColor("#6642C5FF")
        val COLOR_LIME = Color.parseColor("#C9FF3B")
        val COLOR_LIME_LIP = Color.parseColor("#7AA318")
        val COLOR_LIME_PRESS = Color.parseColor("#D8FF70")
        val COLOR_LIME_TEXT = Color.parseColor("#141D00")
        val COLOR_CYAN = Color.parseColor("#42C5FF")
        val COLOR_CYAN_LIP = Color.parseColor("#1B7AA8")
        val COLOR_MAGENTA = Color.parseColor("#FF6492")
        val COLOR_INK = Color.parseColor("#F5F7FC")
        val COLOR_MUTED = Color.parseColor("#9AA3B8")
        val COLOR_DARK_TEXT = Color.parseColor("#090A0F")
    }
}
