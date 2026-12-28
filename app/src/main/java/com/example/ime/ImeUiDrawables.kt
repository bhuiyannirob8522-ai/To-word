package com.example.ime

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import com.example.ui.theme.VibeAccent
import com.example.ui.theme.VibeThemeCatalog
import com.example.ui.theme.VibeThemePreset

/**
 * Crisp, zero-blur Ridmik pure-black drawable factory for TransKey IME
 * and floating Screen Lens. Locked to OLED #000000 + #29B6F6 cyan accent.
 */
object ImeUiDrawables {

    var isDarkTheme: Boolean = true
        private set

    var COLOR_BG_TOP: Int = Color.parseColor("#000000")
        private set
    var COLOR_BG_BOTTOM: Int = Color.parseColor("#000000")
        private set
    var COLOR_GLASS_TRAY: Int = Color.parseColor("#0C0C0C")
        private set
    var COLOR_GLASS_RIM: Int = Color.parseColor("#262626")
        private set
    var COLOR_GLASS_SUBTLE: Int = Color.parseColor("#181818")
        private set

    var COLOR_KEY: Int = Color.parseColor("#222222")
        private set
    var COLOR_KEY_LIP: Int = Color.parseColor("#0A0A0A")
        private set
    var COLOR_KEY_ALT: Int = Color.parseColor("#151515")
        private set
    var COLOR_KEY_ALT_LIP: Int = Color.parseColor("#050505")
        private set
    var COLOR_KEY_PRESS: Int = Color.parseColor("#343434")
        private set

    // Fixed Ridmik Cyan Accent (#29B6F6)
    var COLOR_LIME: Int = Color.parseColor("#29B6F6")
        private set
    var COLOR_LIME_LIP: Int = Color.parseColor("#156590")
        private set
    var COLOR_LIME_PRESS: Int = Color.parseColor("#4FC3F7")
        private set

    var COLOR_CYAN: Int = Color.parseColor("#9E9E9E")
        private set
    var COLOR_CYAN_LIP: Int = Color.parseColor("#3A3A3A")
        private set
    var COLOR_CYAN_PRESS: Int = Color.parseColor("#BDBDBD")
        private set

    var COLOR_MAGENTA: Int = Color.parseColor("#FF5252")
        private set
    var COLOR_MAGENTA_LIP: Int = Color.parseColor("#8A1C1C")
        private set

    var COLOR_INK: Int = Color.parseColor("#FFFFFF")
        private set
    var COLOR_MUTED: Int = Color.parseColor("#9E9E9E")
        private set
    var COLOR_DARK_TEXT: Int = Color.parseColor("#001926")
        private set

    fun applyTheme(presetId: String, accentId: String) {
        applyTheme(
            preset = VibeThemeCatalog.ridmikBlack,
            accent = VibeThemeCatalog.ridmikCyan
        )
    }

    fun applyTheme(preset: VibeThemePreset, accent: VibeAccent) {
        isDarkTheme = true
        COLOR_BG_TOP = Color.parseColor("#000000")
        COLOR_BG_BOTTOM = Color.parseColor("#000000")
        COLOR_GLASS_TRAY = Color.parseColor("#0C0C0C")
        COLOR_GLASS_RIM = Color.parseColor("#262626")
        COLOR_GLASS_SUBTLE = Color.parseColor("#181818")

        COLOR_KEY = Color.parseColor("#222222")
        COLOR_KEY_LIP = Color.parseColor("#0A0A0A")
        COLOR_KEY_ALT = Color.parseColor("#151515")
        COLOR_KEY_ALT_LIP = Color.parseColor("#050505")
        COLOR_KEY_PRESS = Color.parseColor("#343434")

        COLOR_LIME = Color.parseColor("#29B6F6")
        COLOR_LIME_LIP = Color.parseColor("#156590")
        COLOR_LIME_PRESS = Color.parseColor("#4FC3F7")
        COLOR_DARK_TEXT = Color.parseColor("#001926")

        COLOR_INK = Color.parseColor("#FFFFFF")
        COLOR_MUTED = Color.parseColor("#9E9E9E")
        COLOR_CYAN = Color.parseColor("#9E9E9E")
        COLOR_CYAN_LIP = Color.parseColor("#3A3A3A")
        COLOR_CYAN_PRESS = Color.parseColor("#BDBDBD")

        COLOR_MAGENTA = Color.parseColor("#FF5252")
        COLOR_MAGENTA_LIP = Color.parseColor("#8A1C1C")
    }

    fun dp(ctx: Context, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            ctx.resources.displayMetrics
        ).toInt()

    fun keyboardBackdrop(): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(Color.parseColor("#000000"))
    }

    fun glassTray(
        ctx: Context,
        cornerDp: Int = 12,
        fillColor: Int = COLOR_GLASS_TRAY,
        borderColor: Int = COLOR_GLASS_RIM
    ): Drawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, cornerDp).toFloat()
            setColor(fillColor)
            setStroke(dp(ctx, 1), borderColor)
        }
    }

    fun clayGlassKey(
        ctx: Context,
        topColor: Int,
        lipColor: Int,
        pressedColor: Int,
        cornerDp: Int = 6,
        rimColor: Int = Color.parseColor("#262626")
    ): Drawable = ridmikKey(ctx, topColor, lipColor, pressedColor, cornerDp)

    /**
     * Razor-sharp matte Ridmik black keycap: solid flat surface, crisp 6dp corners,
     * tight 1dp bottom lip, zero blur or gradient haze.
     */
    fun ridmikKey(
        ctx: Context,
        fillColor: Int,
        lipColor: Int = if (fillColor == COLOR_LIME) COLOR_LIME_LIP else COLOR_KEY_LIP,
        pressedColor: Int = if (fillColor == COLOR_LIME) COLOR_LIME_PRESS else COLOR_KEY_PRESS,
        cornerDp: Int = 6
    ): Drawable {
        val radius = dp(ctx, cornerDp).toFloat()
        val lip = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(lipColor)
        }
        val cap = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(fillColor)
        }
        val normal = LayerDrawable(arrayOf(lip, cap)).apply {
            setLayerInset(1, 0, 0, 0, dp(ctx, 1))
        }

        val pressCap = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(pressedColor)
        }
        val pressed = LayerDrawable(arrayOf(lip, pressCap)).apply {
            setLayerInset(1, 0, dp(ctx, 1), 0, 0)
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    fun ridmikToolbarBg(): Drawable {
        val line = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#1C1C1C"))
        }
        val surface = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#0B0B0B"))
        }
        return LayerDrawable(arrayOf(line, surface)).apply {
            setLayerInset(1, 0, 0, 0, 1)
        }
    }

    fun ridmikToolbarButtonBg(ctx: Context): Drawable {
        val radius = dp(ctx, 6).toFloat()
        val normal = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.TRANSPARENT)
        }
        val pressed = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.parseColor("#2A2A2A"))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    fun ridmikSmallBadge(
        ctx: Context,
        bgColor: Int,
        cornerDp: Int = 6
    ): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(ctx, cornerDp).toFloat()
        setColor(bgColor)
    }

    fun clayPill(
        ctx: Context,
        baseColor: Int,
        pressedColor: Int,
        strokeColor: Int = Color.parseColor("#2A2A2A")
    ): Drawable {
        val radius = dp(ctx, 999).toFloat()
        val normalBase = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(baseColor)
            if (strokeColor != 0) setStroke(dp(ctx, 1), strokeColor)
        }
        val pressedBase = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(pressedColor)
            if (strokeColor != 0) setStroke(dp(ctx, 1), strokeColor)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressedBase)
            addState(intArrayOf(), normalBase)
        }
    }

    fun keyPreviewPopup(ctx: Context): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(ctx, 10).toFloat()
        setColor(Color.parseColor("#2A2A2A"))
        setStroke(dp(ctx, 1), COLOR_LIME)
    }

    fun longPressStrip(ctx: Context): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(ctx, 10).toFloat()
        setColor(Color.parseColor("#141414"))
        setStroke(dp(ctx, 1), COLOR_LIME)
    }

    fun liquidGlassLensBubble(ctx: Context): Drawable {
        val ring = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(COLOR_LIME)
        }
        val core = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#0E0E0E"))
        }
        return LayerDrawable(arrayOf(ring, core)).apply {
            setLayerInset(1, dp(ctx, 2), dp(ctx, 2), dp(ctx, 2), dp(ctx, 2))
        }
    }

    fun liquidGlassEdgePill(ctx: Context, dockRight: Boolean): Drawable {
        val r = dp(ctx, 14).toFloat()
        val radii = if (dockRight) {
            floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
        } else {
            floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
        }
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = radii
            setColor(COLOR_LIME)
        }
    }

    fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    fun adjustBrightness(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }
}
