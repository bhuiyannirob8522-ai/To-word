package com.example.ime

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.R
import com.example.data.TranslateStyle

/**
 * Modular Ridmik-style panel builders for VibeKey IME:
 * - Calculator-style 123 Number Pad (with Bangla/English alternate digit strip)
 * - 8-column Emoji Picker with top category icon tabs & accent underline
 * - Compact ••• More menu (Gen-Z/Normal, Screen Lens, Undo, Quick Edit, 5 Layouts)
 */
internal object RidmikPanels {

    private val banglaDigits = listOf("১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০")
    private val englishDigits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    private fun dp(ctx: Context, v: Int): Int = ImeUiDrawables.dp(ctx, v)

    fun buildNumpadPanel(
        ctx: Context,
        container: LinearLayout,
        useBanglaMainDigits: Boolean,
        onToggleMainDigits: () -> Unit,
        onCommitText: (String) -> Unit,
        onLongPressAlternates: (View, List<String>) -> Unit,
        onReturnToKeys: () -> Unit,
        onEnter: () -> Unit,
        makeBackspaceKey: (Float, Int) -> ImageButton,
        onFeedback: (View) -> Unit
    ) {
        val topStripDigits = if (useBanglaMainDigits) englishDigits else banglaDigits
        val mainDigits = if (useBanglaMainDigits) banglaDigits else englishDigits

        // Top quick digit row (mirrors Ridmik screenshot: ১ ২ ৩ ৪ ৫ ৬ ৭ ৮ ৯ ০)
        val topRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 4) }
        }
        topStripDigits.forEach { d ->
            topRow.addView(
                makeMatteKey(
                    ctx = ctx,
                    label = d,
                    weight = 1f,
                    heightDp = 36,
                    fillColor = ImeUiDrawables.COLOR_KEY,
                    textColor = ImeUiDrawables.COLOR_INK,
                    textSp = 15.5f,
                    isBold = false,
                    marginDp = 1,
                    onFeedback = onFeedback,
                    onClick = { onCommitText(d) }
                )
            )
        }
        container.addView(topRow)

        val d = mainDigits // d[0]="1"/"১" .. d[9]="0"/"০"

        // Row 1: +  1  2  3  :
        val r1 = makeNumpadRow(ctx)
        r1.addView(makeNumpadKey(ctx, "+", listOf("+", "÷", "±", "="), 0.9f, ImeUiDrawables.COLOR_KEY_ALT, 18f, onCommitText, onLongPressAlternates, onFeedback))
        r1.addView(makeNumpadKey(ctx, d[0], listOf(topStripDigits[0]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r1.addView(makeNumpadKey(ctx, d[1], listOf(topStripDigits[1]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r1.addView(makeNumpadKey(ctx, d[2], listOf(topStripDigits[2]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r1.addView(makeNumpadKey(ctx, ":", listOf(":", ";", "!", "?"), 0.95f, ImeUiDrawables.COLOR_KEY_ALT, 19f, onCommitText, onLongPressAlternates, onFeedback))
        container.addView(r1)

        // Row 2: -  4  5  6  %
        val r2 = makeNumpadRow(ctx)
        r2.addView(makeNumpadKey(ctx, "-", listOf("-", "—", "৳", "$"), 0.9f, ImeUiDrawables.COLOR_KEY_ALT, 20f, onCommitText, onLongPressAlternates, onFeedback))
        r2.addView(makeNumpadKey(ctx, d[3], listOf(topStripDigits[3]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r2.addView(makeNumpadKey(ctx, d[4], listOf(topStripDigits[4]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r2.addView(makeNumpadKey(ctx, d[5], listOf(topStripDigits[5]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r2.addView(makeNumpadKey(ctx, "%", listOf("%", "^", "&", "#"), 0.95f, ImeUiDrawables.COLOR_KEY_ALT, 18f, onCommitText, onLongPressAlternates, onFeedback))
        container.addView(r2)

        // Row 3: *  7  8  9  ⌫
        val r3 = makeNumpadRow(ctx)
        r3.addView(makeNumpadKey(ctx, "*", listOf("*", "×", "•", "@", "/"), 0.9f, ImeUiDrawables.COLOR_KEY_ALT, 20f, onCommitText, onLongPressAlternates, onFeedback))
        r3.addView(makeNumpadKey(ctx, d[6], listOf(topStripDigits[6]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r3.addView(makeNumpadKey(ctx, d[7], listOf(topStripDigits[7]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r3.addView(makeNumpadKey(ctx, d[8], listOf(topStripDigits[8]), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r3.addView(makeBackspaceKey(0.95f, 52))
        container.addView(r3)

        // Row 4: ABC  ,/.  0  _ (toggle/space)  ↵
        val r4 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        r4.addView(
            makeMatteKey(
                ctx = ctx,
                label = "ABC",
                weight = 0.9f,
                heightDp = 48,
                fillColor = ImeUiDrawables.COLOR_KEY_ALT,
                textColor = ImeUiDrawables.COLOR_INK,
                textSp = 13f,
                isBold = true,
                marginDp = 2,
                onFeedback = onFeedback,
                onClick = onReturnToKeys
            )
        )
        r4.addView(makeNumpadKey(ctx, ",", listOf(",", ".", "।", "(", ")"), 1.15f, ImeUiDrawables.COLOR_KEY_ALT, 20f, onCommitText, onLongPressAlternates, onFeedback))
        r4.addView(makeNumpadKey(ctx, d[9], listOf(topStripDigits[9], "+", "."), 1.15f, ImeUiDrawables.COLOR_KEY, 21f, onCommitText, onLongPressAlternates, onFeedback))
        r4.addView(
            makeMatteKey(
                ctx = ctx,
                label = if (useBanglaMainDigits) "123" else "১২৩",
                weight = 1.15f,
                heightDp = 48,
                fillColor = ImeUiDrawables.COLOR_KEY_ALT,
                textColor = ImeUiDrawables.COLOR_LIME,
                textSp = 13.5f,
                isBold = true,
                marginDp = 2,
                onFeedback = onFeedback,
                onClick = onToggleMainDigits
            ).apply {
                setOnLongClickListener { v ->
                    onFeedback(v)
                    onCommitText(" ")
                    true
                }
            }
        )
        r4.addView(
            ImageButton(ctx).apply {
                setImageResource(R.drawable.ic_kb_enter)
                setColorFilter(ImeUiDrawables.COLOR_INK)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                contentDescription = "Enter"
                background = ImeUiDrawables.ridmikKey(ctx, ImeUiDrawables.COLOR_KEY_ALT, cornerDp = 6)
                setPadding(dp(ctx, 11), dp(ctx, 11), dp(ctx, 11), dp(ctx, 12))
                stateListAnimator = null
                layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 48), 0.95f).apply {
                    setMargins(dp(ctx, 2), 0, dp(ctx, 2), 0)
                }
                setOnClickListener { v ->
                    onFeedback(v)
                    onEnter()
                }
            }
        )
        container.addView(r4)
    }

    private fun makeNumpadRow(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(ctx, 4) }
    }

    private fun makeNumpadKey(
        ctx: Context,
        label: String,
        alts: List<String>,
        weight: Float,
        fillColor: Int,
        textSp: Float,
        onCommitText: (String) -> Unit,
        onLongPressAlternates: (View, List<String>) -> Unit,
        onFeedback: (View) -> Unit
    ): View {
        return makeMatteKey(
            ctx = ctx,
            label = label,
            weight = weight,
            heightDp = 52,
            fillColor = fillColor,
            textColor = ImeUiDrawables.COLOR_INK,
            textSp = textSp,
            isBold = false,
            marginDp = 2,
            onFeedback = onFeedback,
            onClick = { onCommitText(label) }
        ).apply {
            if (alts.isNotEmpty()) {
                isLongClickable = true
                setOnLongClickListener { v ->
                    onFeedback(v)
                    onLongPressAlternates(v, alts)
                    true
                }
            }
        }
    }

    /**
     * Exact Ridmik-style Sectioned Emoji Picker:
     * - Top 9 category icon tabs with accent bottom underline:
     *   Recent | Smileys | Nature/Flowers | Food | Sports | Travel/Cars | Objects | Symbols | Flags
     * - Named subsections inside each tab (e.g., Flowers & Plants, Animals, Cars & Vehicles, Countries)
     * - Dedicated Recent tab containing only emojis actually used by the user
     * - Compact bottom bar: ABC + Backspace
     */
    fun buildEmojiPanel(
        ctx: Context,
        container: LinearLayout,
        activeCategory: EmojiCatalog.Category,
        recentEmojis: List<String>,
        onSelectCategory: (EmojiCatalog.Category) -> Unit,
        onPickEmoji: (String) -> Unit,
        onReturnToKeys: () -> Unit,
        makeBackspaceKey: (Float, Int) -> ImageButton,
        onFeedback: (View) -> Unit
    ) {
        // Top 9 Category Tabs with crisp accent underline (exact Ridmik layout)
        val tabBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ImeUiDrawables.ridmikToolbarBg()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(ctx, 40)
            ).apply { bottomMargin = dp(ctx, 4) }
        }
        EmojiCatalog.Category.entries.forEach { cat ->
            val selected = cat == activeCategory
            val tabFrame = FrameLayout(ctx).apply {
                isClickable = true
                isFocusable = true
                contentDescription = cat.label
                background = ImeUiDrawables.ridmikToolbarButtonBg(ctx)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { v ->
                    onFeedback(v)
                    onSelectCategory(cat)
                }
            }
            tabFrame.addView(
                ImageView(ctx).apply {
                    setImageResource(cat.iconRes)
                    setColorFilter(if (selected) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_MUTED)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    layoutParams = FrameLayout.LayoutParams(dp(ctx, 19), dp(ctx, 19), Gravity.CENTER)
                }
            )
            if (selected) {
                tabFrame.addView(
                    View(ctx).apply {
                        setBackgroundColor(ImeUiDrawables.COLOR_LIME)
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            dp(ctx, 3),
                            Gravity.BOTTOM
                        ).apply {
                            marginStart = dp(ctx, 4)
                            marginEnd = dp(ctx, 4)
                        }
                    }
                )
            }
            tabBar.addView(tabFrame)
        }
        container.addView(tabBar)

        // Scrollable Sectioned 8-column Emoji Area
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(ctx, 196)
            ).apply { bottomMargin = dp(ctx, 4) }
        }
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val sections: List<EmojiCatalog.EmojiSection> = if (activeCategory == EmojiCatalog.Category.RECENT) {
            if (recentEmojis.isEmpty()) emptyList()
            else listOf(EmojiCatalog.EmojiSection("Recently Used", recentEmojis))
        } else {
            EmojiCatalog.sectionsByCategory[activeCategory].orEmpty()
        }

        if (sections.isEmpty()) {
            body.addView(
                TextView(ctx).apply {
                    text = "Recently used emojis will appear here.\nTap any emoji from the tabs above."
                    gravity = Gravity.CENTER
                    setTextColor(ImeUiDrawables.COLOR_MUTED)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setPadding(dp(ctx, 20), dp(ctx, 56), dp(ctx, 20), dp(ctx, 56))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
            )
        } else {
            sections.forEach { section ->
                // Clean Ridmik section label (e.g., Flowers & Plants, Animals, Cars & Vehicles, Countries)
                body.addView(
                    TextView(ctx).apply {
                        text = section.title
                        setTextColor(ImeUiDrawables.COLOR_MUTED)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setPadding(dp(ctx, 8), dp(ctx, 6), dp(ctx, 8), dp(ctx, 2))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    }
                )
                val grid = GridLayout(ctx).apply {
                    columnCount = 8
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(ctx, 4) }
                }
                section.emojis.forEach { emoji ->
                    val cell = TextView(ctx).apply {
                        text = emoji
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
                        background = ImeUiDrawables.ridmikToolbarButtonBg(ctx)
                        layoutParams = GridLayout.LayoutParams().apply {
                            width = 0
                            height = dp(ctx, 40)
                            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        }
                        setOnClickListener { v ->
                            onFeedback(v)
                            onPickEmoji(emoji)
                        }
                    }
                    grid.addView(cell)
                }
                body.addView(grid)
            }
        }
        scroll.addView(body)
        container.addView(scroll)

        // Compact Bottom Action Row: ABC | space | Backspace
        val bottomRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(ctx, 44)
            )
        }
        bottomRow.addView(
            makeMatteKey(
                ctx = ctx,
                label = "ABC",
                weight = 1.4f,
                heightDp = 42,
                fillColor = ImeUiDrawables.COLOR_KEY_ALT,
                textColor = ImeUiDrawables.COLOR_INK,
                textSp = 13f,
                isBold = true,
                marginDp = 2,
                onFeedback = onFeedback,
                onClick = onReturnToKeys
            )
        )
        bottomRow.addView(
            View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 42), 3.6f)
            }
        )
        bottomRow.addView(makeBackspaceKey(1.3f, 42))
        container.addView(bottomRow)
    }

    /**
     * Clean Ridmik ••• More Menu (NO Gen-Z/Normal/Lens here — those stay right on top!):
     * - Strictly 3 active keyboard boards (EN, অভ্র, Probhat OR Jatiyo)
     * - Quick Edit actions (Undo, Copy, Paste, Select All, Themes)
     */
    fun buildMorePanel(
        ctx: Context,
        container: LinearLayout,
        activeLang: KeyboardLangMode,
        availableModes: List<KeyboardLangMode>,
        canUndo: Boolean,
        onSelectLang: (KeyboardLangMode) -> Unit,
        onUndo: () -> Unit,
        onCopy: () -> Unit,
        onPaste: () -> Unit,
        onSelectAll: () -> Unit,
        onOpenApp: () -> Unit,
        onReturnToKeys: () -> Unit,
        onFeedback: (View) -> Unit
    ) {
        // Header row
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(ctx, 32)
            ).apply { bottomMargin = dp(ctx, 6) }
        }
        header.addView(
            TextView(ctx).apply {
                text = "Tools & Layouts"
                setTextColor(ImeUiDrawables.COLOR_INK)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(ctx, 6), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        header.addView(
            ImageButton(ctx).apply {
                setImageResource(R.drawable.ic_kb_close)
                setColorFilter(ImeUiDrawables.COLOR_MUTED)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                contentDescription = "Back to keys"
                background = ImeUiDrawables.ridmikToolbarButtonBg(ctx)
                setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6))
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 32), dp(ctx, 32))
                setOnClickListener { v ->
                    onFeedback(v)
                    onReturnToKeys()
                }
            }
        )
        container.addView(header)

        // Section Label: 3 Keyboard Layouts
        container.addView(
            TextView(ctx).apply {
                text = "Keyboard Layout"
                setTextColor(ImeUiDrawables.COLOR_MUTED)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                setPadding(dp(ctx, 6), 0, 0, dp(ctx, 4))
            }
        )

        // Row 1: Strictly 3 Boards (EN, অভ্র, Probhat OR Jatiyo)
        val layoutRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 10) }
        }
        availableModes.forEach { mode ->
            val selected = mode == activeLang
            layoutRow.addView(
                makeMatteKey(
                    ctx = ctx,
                    label = mode.shortLabel,
                    weight = 1f,
                    heightDp = 44,
                    fillColor = if (selected) ImeUiDrawables.COLOR_LIME else ImeUiDrawables.COLOR_KEY,
                    textColor = if (selected) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK,
                    textSp = 13.5f,
                    isBold = true,
                    marginDp = 2,
                    onFeedback = onFeedback,
                    onClick = {
                        onSelectLang(mode)
                        onReturnToKeys()
                    }
                )
            )
        }
        container.addView(layoutRow)

        // Row 2: Quick Actions (Undo, Copy, Paste, Select All, Themes)
        val actionRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 4) }
        }
        actionRow.addView(
            makeMoreActionTile(ctx, R.drawable.ic_kb_undo, "Undo", enabled = canUndo, onFeedback = onFeedback) {
                if (canUndo) onUndo()
            }
        )
        actionRow.addView(makeMoreActionTile(ctx, R.drawable.ic_kb_copy, "Copy", true, onFeedback, onCopy))
        actionRow.addView(makeMoreActionTile(ctx, R.drawable.ic_kb_paste, "Paste", true, onFeedback, onPaste))
        actionRow.addView(makeMoreActionTile(ctx, R.drawable.ic_kb_select_all, "Select", true, onFeedback, onSelectAll))
        actionRow.addView(makeMoreActionTile(ctx, R.drawable.ic_ui_tune, "Settings", true, onFeedback, onOpenApp))
        container.addView(actionRow)
    }

    private fun makeMoreActionTile(
        ctx: Context,
        iconRes: Int,
        label: String,
        enabled: Boolean,
        onFeedback: (View) -> Unit,
        onClick: () -> Unit
    ): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = ImeUiDrawables.ridmikKey(ctx, ImeUiDrawables.COLOR_KEY_ALT, cornerDp = 8)
        setPadding(dp(ctx, 4), dp(ctx, 9), dp(ctx, 4), dp(ctx, 9))
        alpha = if (enabled) 1f else 0.45f
        layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 58), 1f).apply {
            setMargins(dp(ctx, 2), 0, dp(ctx, 2), 0)
        }
        addView(
            ImageView(ctx).apply {
                setImageResource(iconRes)
                setColorFilter(ImeUiDrawables.COLOR_INK)
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 18), dp(ctx, 18)).apply { bottomMargin = dp(ctx, 4) }
            }
        )
        addView(
            TextView(ctx).apply {
                text = label
                setTextColor(ImeUiDrawables.COLOR_MUTED)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                maxLines = 1
            }
        )
        setOnClickListener { v ->
            if (enabled) {
                onFeedback(v)
                onClick()
            }
        }
    }

    private fun makeMatteKey(
        ctx: Context,
        label: String,
        weight: Float,
        heightDp: Int,
        fillColor: Int,
        textColor: Int,
        textSp: Float,
        isBold: Boolean,
        marginDp: Int,
        onFeedback: (View) -> Unit,
        onClick: () -> Unit
    ): Button = Button(ctx).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp)
        typeface = if (isBold) Typeface.DEFAULT_BOLD else Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(textColor)
        background = ImeUiDrawables.ridmikKey(ctx, fillColor, cornerDp = 6)
        setPadding(0, 0, 0, dp(ctx, 1))
        minWidth = 0
        minimumWidth = 0
        minHeight = dp(ctx, heightDp)
        stateListAnimator = null
        layoutParams = LinearLayout.LayoutParams(0, dp(ctx, heightDp), weight).apply {
            setMargins(dp(ctx, marginDp), 0, dp(ctx, marginDp), 0)
        }
        setOnClickListener { v ->
            onFeedback(v)
            onClick()
        }
    }
}
