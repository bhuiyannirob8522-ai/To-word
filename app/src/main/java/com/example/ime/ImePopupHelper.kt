package com.example.ime

import android.content.Context
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

/**
 * Lightweight floating frosted-glass popups for VibeKey IME:
 * 1) Key tap preview bubble positioned above the pressed key.
 * 2) Ridmik-style long-press alternate character & juktoborno picker strip.
 */
class ImePopupHelper(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private var previewPopup: PopupWindow? = null
    private var altPopup: PopupWindow? = null

    private val dismissPreviewRunnable = Runnable {
        dismissPreview()
    }

    fun showKeyPreview(anchor: View, label: String) {
        if (label.isBlank() || anchor.windowToken == null) return
        handler.removeCallbacks(dismissPreviewRunnable)
        dismissPreview()

        val density = context.resources.displayMetrics.density
        val sizePx = (52 * density).toInt()
        val tv = TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (label.length > 1) 20f else 24f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(ImeUiDrawables.COLOR_INK)
            background = ImeUiDrawables.keyPreviewPopup(context)
            elevation = 8 * density
        }

        val popup = PopupWindow(tv, sizePx, sizePx, false).apply {
            isTouchable = false
            isFocusable = false
            isClippingEnabled = false
        }

        val xOff = (anchor.width - sizePx) / 2
        val yOff = -(anchor.height + sizePx + (6 * density).toInt())
        try {
            popup.showAsDropDown(anchor, xOff, yOff)
            previewPopup = popup
            handler.postDelayed(dismissPreviewRunnable, 170L)
        } catch (_: Exception) {
            // Anchor detached before popup could attach
        }
    }

    fun showAlternateStrip(
        anchor: View,
        options: List<String>,
        onPick: (String) -> Unit
    ) {
        if (options.isEmpty() || anchor.windowToken == null) return
        dismissPreview()
        dismissAlternates()

        val density = context.resources.displayMetrics.density
        val padH = (8 * density).toInt()
        val padV = (6 * density).toInt()
        val itemSize = (40 * density).toInt()

        val strip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ImeUiDrawables.longPressStrip(context)
            setPadding(padH, padV, padH, padV)
            elevation = 12 * density
        }

        options.take(7).forEach { glyph ->
            val btn = TextView(context).apply {
                text = glyph
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (glyph.length > 1) 16f else 19f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(ImeUiDrawables.COLOR_INK)
                background = ImeUiDrawables.clayGlassKey(
                    context,
                    ImeUiDrawables.COLOR_KEY,
                    ImeUiDrawables.COLOR_KEY_LIP,
                    ImeUiDrawables.COLOR_KEY_PRESS,
                    cornerDp = 10
                )
                layoutParams = LinearLayout.LayoutParams(itemSize, itemSize).apply {
                    marginStart = (2 * density).toInt()
                    marginEnd = (2 * density).toInt()
                }
                setOnClickListener {
                    dismissAlternates()
                    onPick(glyph)
                }
            }
            strip.addView(btn)
        }

        strip.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupWidth = strip.measuredWidth
        val popupHeight = strip.measuredHeight

        val popup = PopupWindow(strip, popupWidth, popupHeight, true).apply {
            isOutsideTouchable = true
            isFocusable = false
            isClippingEnabled = true
        }

        val screenWidth = context.resources.displayMetrics.widthPixels
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        var xOff = (anchor.width - popupWidth) / 2
        if (loc[0] + xOff < (8 * density).toInt()) {
            xOff = (8 * density).toInt() - loc[0]
        } else if (loc[0] + xOff + popupWidth > screenWidth - (8 * density).toInt()) {
            xOff = (screenWidth - (8 * density).toInt() - popupWidth) - loc[0]
        }
        val yOff = -(anchor.height + popupHeight + (8 * density).toInt())

        try {
            popup.showAsDropDown(anchor, xOff, yOff)
            altPopup = popup
        } catch (_: Exception) {
            // Safe ignore if window detached
        }
    }

    fun showLayoutPicker(
        anchor: View,
        modes: List<Pair<String, Boolean>>,
        onPickIndex: (Int) -> Unit
    ) {
        if (modes.isEmpty() || anchor.windowToken == null) return
        dismissPreview()
        dismissAlternates()

        val density = context.resources.displayMetrics.density
        val padH = (6 * density).toInt()
        val padV = (6 * density).toInt()
        val chipPadH = (11 * density).toInt()
        val chipHeight = (38 * density).toInt()

        val strip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ImeUiDrawables.longPressStrip(context)
            setPadding(padH, padV, padH, padV)
            elevation = 12 * density
        }

        modes.forEachIndexed { idx, (label, isSelected) ->
            val btn = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(if (isSelected) ImeUiDrawables.COLOR_DARK_TEXT else ImeUiDrawables.COLOR_INK)
                setPadding(chipPadH, 0, chipPadH, 0)
                background = if (isSelected) {
                    ImeUiDrawables.clayPill(context, ImeUiDrawables.COLOR_LIME, ImeUiDrawables.COLOR_LIME_PRESS)
                } else {
                    ImeUiDrawables.clayGlassKey(
                        context,
                        ImeUiDrawables.COLOR_KEY,
                        ImeUiDrawables.COLOR_KEY_LIP,
                        ImeUiDrawables.COLOR_KEY_PRESS,
                        cornerDp = 12
                    )
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    chipHeight
                ).apply {
                    marginStart = (2 * density).toInt()
                    marginEnd = (2 * density).toInt()
                }
                setOnClickListener {
                    dismissAlternates()
                    onPickIndex(idx)
                }
            }
            strip.addView(btn)
        }

        strip.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupWidth = strip.measuredWidth
        val popupHeight = strip.measuredHeight

        val popup = PopupWindow(strip, popupWidth, popupHeight, true).apply {
            isOutsideTouchable = true
            isFocusable = false
            isClippingEnabled = true
        }

        val screenWidth = context.resources.displayMetrics.widthPixels
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        var xOff = (anchor.width - popupWidth) / 2
        if (loc[0] + xOff < (8 * density).toInt()) {
            xOff = (8 * density).toInt() - loc[0]
        } else if (loc[0] + xOff + popupWidth > screenWidth - (8 * density).toInt()) {
            xOff = (screenWidth - (8 * density).toInt() - popupWidth) - loc[0]
        }
        val yOff = -(anchor.height + popupHeight + (8 * density).toInt())

        try {
            popup.showAsDropDown(anchor, xOff, yOff)
            altPopup = popup
        } catch (_: Exception) {
            // Safe ignore if window detached
        }
    }

    fun dismissPreview() {
        handler.removeCallbacks(dismissPreviewRunnable)
        try {
            previewPopup?.dismiss()
        } catch (_: Exception) {
        }
        previewPopup = null
    }

    fun dismissAlternates() {
        try {
            altPopup?.dismiss()
        } catch (_: Exception) {
        }
        altPopup = null
    }

    fun release() {
        dismissPreview()
        dismissAlternates()
    }
}
