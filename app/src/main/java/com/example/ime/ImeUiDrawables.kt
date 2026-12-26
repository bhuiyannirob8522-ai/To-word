package com.example.ime

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue

/**
 * Shared native View drawable factory for clean, calm minimal Clay + Glass surfaces
 * inside VibeKey's IME keyboard and floating Screen Lens.
 */
object ImeUiDrawables {

    val COLOR_BG_TOP = Color.parseColor("#14171D")
    val COLOR_BG_BOTTOM = Color.parseColor("#0F1217")
    val COLOR_GLASS_TRAY = Color.parseColor("#CC1A1E26")
    val COLOR_GLASS_RIM = Color.parseColor("#24FFFFFF")
    val COLOR_GLASS_SUBTLE = Color.parseColor("#16FFFFFF")

    val COLOR_KEY = Color.parseColor("#262B35")
    val COLOR_KEY_LIP = Color.parseColor("#14171E")
    val COLOR_KEY_ALT = Color.parseColor("#1C2029")
    val COLOR_KEY_ALT_LIP = Color.parseColor("#101319")
    val COLOR_KEY_PRESS = Color.parseColor("#353C4B")

    // Single calm accent (Soft Blue) instead of loud neon lime/cyan/magenta
    val COLOR_LIME = Color.parseColor("#60A5FA")
    val COLOR_LIME_LIP = Color.parseColor("#2B5C9E")
    val COLOR_LIME_PRESS = Color.parseColor("#7FB6FC")

    val COLOR_CYAN = Color.parseColor("#94A3B8")
    val COLOR_CYAN_LIP = Color.parseColor("#475569")
    val COLOR_CYAN_PRESS = Color.parseColor("#B0BCCB")

    val COLOR_MAGENTA = Color.parseColor("#EF6C6C")
    val COLOR_MAGENTA_LIP = Color.parseColor("#A13E3E")

    val COLOR_INK = Color.parseColor("#F3F5F8")
    val COLOR_MUTED = Color.parseColor("#9BA3B4")
    val COLOR_DARK_TEXT = Color.parseColor("#0A192F")

    fun dp(ctx: Context, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            ctx.resources.displayMetrics
        ).toInt()

    /**
     * Clean understated frosted glass container tray with subtle monochrome rim.
     */
    fun glassTray(
        ctx: Context,
        cornerDp: Int = 18,
        fillColor: Int = COLOR_GLASS_TRAY,
        borderColor: Int = COLOR_GLASS_RIM
    ): Drawable {
        val radius = dp(ctx, cornerDp).toFloat()
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(adjustBrightness(fillColor, 1.08f), fillColor)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setStroke(dp(ctx, 1), borderColor)
        }
    }

    /**
     * Minimal soft Clay + Glass keycap with gentle convex face, subtle rim, and clean press state.
     */
    fun clayGlassKey(
        ctx: Context,
        topColor: Int,
        lipColor: Int,
        pressedColor: Int,
        cornerDp: Int = 11,
        rimColor: Int = Color.parseColor("#1DFFFFFF")
    ): Drawable {
        val radius = dp(ctx, cornerDp).toFloat()

        val normalLip = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(lipColor)
        }
        val normalCap = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(adjustBrightness(topColor, 1.08f), topColor)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setStroke(dp(ctx, 1), rimColor)
        }
        val normal = LayerDrawable(arrayOf(normalLip, normalCap)).apply {
            setLayerInset(1, 0, 0, 0, dp(ctx, 2))
        }

        val pressedCap = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(pressedColor)
            setStroke(dp(ctx, 1), Color.parseColor("#4D60A5FA"))
        }
        val pressed = LayerDrawable(arrayOf(normalLip, pressedCap)).apply {
            setLayerInset(1, 0, dp(ctx, 1), 0, dp(ctx, 1))
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    /**
     * Clean soft clay pill button.
     */
    fun clayPill(
        ctx: Context,
        baseColor: Int,
        pressedColor: Int,
        strokeColor: Int = Color.parseColor("#24FFFFFF")
    ): Drawable {
        val radius = dp(ctx, 999).toFloat()

        val normalBase = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(adjustBrightness(baseColor, 1.08f), adjustBrightness(baseColor, 0.94f))
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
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

    /**
     * Minimal frosted circular magnifying glass bubble with clean calm blue ring.
     */
    fun liquidGlassLensBubble(ctx: Context): Drawable {
        val outerGlow = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#2460A5FA"))
        }
        val calmRing = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#CC60A5FA"), Color.parseColor("#8860A5FA"))
        ).apply {
            shape = GradientDrawable.OVAL
        }
        val smokedCore = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#EE1F2430"), Color.parseColor("#F514171F"))
        ).apply {
            shape = GradientDrawable.OVAL
        }
        return LayerDrawable(arrayOf(outerGlow, calmRing, smokedCore)).apply {
            setLayerInset(1, dp(ctx, 2), dp(ctx, 2), dp(ctx, 2), dp(ctx, 2))
            setLayerInset(2, dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4))
        }
    }

    fun adjustBrightness(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }
}
