package com.example.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color

enum class HapticStrength(val wireValue: String, val label: String) {
    OFF("off", "Off"),
    LIGHT("light", "Light"),
    STRONG("strong", "Strong");

    companion object {
        fun fromWire(value: String): HapticStrength = entries.firstOrNull {
            it.wireValue.equals(value, ignoreCase = true)
        } ?: LIGHT
    }
}

enum class DefaultBanglaMode(val wireValue: String, val shortLabel: String) {
    PROBHAT("probhat", "প্রভাত"),
    JATIYO("jatiyo", "জাতীয়");

    companion object {
        fun fromWire(value: String): DefaultBanglaMode = entries.firstOrNull {
            it.wireValue.equals(value, ignoreCase = true)
        } ?: PROBHAT
    }
}

data class VibeAccent(
    val id: String,
    val label: String,
    val darkHex: String,
    val lightHex: String,
    val onDarkHex: String = "#001926",
    val onLightHex: String = "#001926"
) {
    val darkColor: Color get() = Color(AndroidColor.parseColor(darkHex))
    val lightColor: Color get() = Color(AndroidColor.parseColor(lightHex))
    val onDarkColor: Color get() = Color(AndroidColor.parseColor(onDarkHex))
    val onLightColor: Color get() = Color(AndroidColor.parseColor(onLightHex))
    val darkInt: Int get() = AndroidColor.parseColor(darkHex)
    val lightInt: Int get() = AndroidColor.parseColor(lightHex)
    val onDarkInt: Int get() = AndroidColor.parseColor(onDarkHex)
    val onLightInt: Int get() = AndroidColor.parseColor(onLightHex)
}

data class VibeThemePreset(
    val id: String,
    val label: String,
    val isDark: Boolean,
    val canvasHex: String,
    val surfaceHex: String,
    val elevatedHex: String,
    val highHex: String,
    val borderHex: String,
    val inkHex: String,
    val inkMutedHex: String,
    val glassTrayHex: String,
    val glassRimHex: String,
    val keyHex: String,
    val keyLipHex: String,
    val keyAltHex: String,
    val keyAltLipHex: String,
    val keyPressHex: String
) {
    val canvas: Color get() = Color(AndroidColor.parseColor(canvasHex))
    val surface: Color get() = Color(AndroidColor.parseColor(surfaceHex))
    val elevated: Color get() = Color(AndroidColor.parseColor(elevatedHex))
    val high: Color get() = Color(AndroidColor.parseColor(highHex))
    val border: Color get() = Color(AndroidColor.parseColor(borderHex))
    val ink: Color get() = Color(AndroidColor.parseColor(inkHex))
    val inkMuted: Color get() = Color(AndroidColor.parseColor(inkMutedHex))
}

/**
 * Single locked Ridmik-style pure OLED black theme with fixed cyan accent (#29B6F6).
 * All washed-out slate, frosted light, and translucent color presets are intentionally removed.
 */
object VibeThemeCatalog {

    val ridmikBlack: VibeThemePreset = VibeThemePreset(
        id = "black",
        label = "Black",
        isDark = true,
        canvasHex = "#000000",
        surfaceHex = "#0E0E0E",
        elevatedHex = "#141414",
        highHex = "#1F1F1F",
        borderHex = "#2A2A2A",
        inkHex = "#FFFFFF",
        inkMutedHex = "#9E9E9E",
        glassTrayHex = "#FF0C0C0C",
        glassRimHex = "#FF262626",
        keyHex = "#222222",
        keyLipHex = "#0A0A0A",
        keyAltHex = "#151515",
        keyAltLipHex = "#050505",
        keyPressHex = "#343434"
    )

    val ridmikCyan: VibeAccent = VibeAccent(
        id = "cyan",
        label = "Cyan",
        darkHex = "#29B6F6",
        lightHex = "#29B6F6",
        onDarkHex = "#001926",
        onLightHex = "#001926"
    )

    val presets: List<VibeThemePreset> = listOf(ridmikBlack)
    val accents: List<VibeAccent> = listOf(ridmikCyan)

    fun presetById(id: String): VibeThemePreset = ridmikBlack

    fun accentById(id: String): VibeAccent = ridmikCyan
}
