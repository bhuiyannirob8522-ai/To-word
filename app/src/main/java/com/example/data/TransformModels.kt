package com.example.data

import com.example.ui.theme.DefaultBanglaMode
import com.example.ui.theme.HapticStrength
import com.example.ui.theme.ThemePreference
import org.json.JSONObject

enum class TransformMode(val wireValue: String) {
    BN_TO_GENZ_EN("bn_to_genz_en"),
    BN_TO_NORMAL_EN("bn_to_normal_en"),
    EN_TO_BN("en_to_bn");

    companion object {
        fun fromWire(value: String): TransformMode = when (value) {
            EN_TO_BN.wireValue -> EN_TO_BN
            BN_TO_NORMAL_EN.wireValue -> BN_TO_NORMAL_EN
            else -> BN_TO_GENZ_EN
        }
    }
}

enum class TranslateStyle(val wireValue: String, val label: String) {
    GEN_Z("gen_z", "Gen-Z"),
    NORMAL("normal", "Normal");

    companion object {
        fun fromWire(value: String): TranslateStyle = when (value.lowercase()) {
            GEN_Z.wireValue, "chaotic", "genz" -> GEN_Z
            else -> NORMAL
        }
    }
}

data class TransformResult(
    val mode: TransformMode,
    val output: String,
    val rawJson: String,
    val latencyMs: Long = 0L,
    val modelUsed: String = ""
) {
    companion object {
        fun formatJson(mode: TransformMode, output: String): String =
            JSONObject()
                .put("mode", mode.wireValue)
                .put("output", output)
                .toString()
    }
}

sealed interface TransformUiState {
    data object Idle : TransformUiState
    data object Loading : TransformUiState
    data class Success(val result: TransformResult) : TransformUiState
    data class Error(val message: String, val isTimeout: Boolean = false) : TransformUiState
}

data class BanglaExplainResult(
    val original: String,
    val translationBn: String,
    val explanationBn: String,
    val latencyMs: Long = 0L
)

sealed interface ExplainUiState {
    data object Idle : ExplainUiState
    data object Loading : ExplainUiState
    data class Success(val result: BanglaExplainResult) : ExplainUiState
    data class Error(val message: String) : ExplainUiState
}

data class AppSettings(
    val defaultStyle: TranslateStyle = TranslateStyle.GEN_Z,
    val autoTransform: Boolean = false,
    val showJsonPreview: Boolean = false,
    val debounceMs: Long = 650L,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val themePresetId: String = "obsidian",
    val accentId: String = "sky",
    val hapticStrength: HapticStrength = HapticStrength.LIGHT,
    val keySoundEnabled: Boolean = false,
    val keyPopupEnabled: Boolean = true,
    val defaultBanglaMode: DefaultBanglaMode = DefaultBanglaMode.PROBHAT,
    val hasPersonalApiKey: Boolean = false,
    val personalApiKeyMask: String = ""
)

data class StarterPhrase(
    val id: String,
    val text: String,
    val scriptTag: String,
    val isEnglishInput: Boolean
)

val DEFAULT_STARTER_PHRASES = listOf(
    StarterPhrase(
        id = "banglish_class",
        text = "bhai ajke class e jamu na, onek ghum pacche",
        scriptTag = "Banglish",
        isEnglishInput = false
    ),
    StarterPhrase(
        id = "banglish_tea",
        text = "tumi je kotha ta bolla, ami ekdom shock hoye gesi",
        scriptTag = "Banglish",
        isEnglishInput = false
    ),
    StarterPhrase(
        id = "bangla_script",
        text = "আজকে সন্ধ্যা ৭টায় রহিমের সাথে চা খেতে যাবো",
        scriptTag = "বাংলা",
        isEnglishInput = false
    ),
    StarterPhrase(
        id = "english_movie",
        text = "No way we just missed the last bus by 2 minutes!",
        scriptTag = "English",
        isEnglishInput = true
    ),
    StarterPhrase(
        id = "english_hangout",
        text = "Bro, let's grab coffee at 5 and talk about the trip.",
        scriptTag = "English",
        isEnglishInput = true
    ),
    StarterPhrase(
        id = "english_mood",
        text = "I am super tired today but I still need to finish my assignment.",
        scriptTag = "English",
        isEnglishInput = true
    )
)
