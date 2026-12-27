package com.vibekey.desktop.model

import kotlinx.serialization.Serializable

@Serializable
enum class TransformMode(val wireValue: String, val badgeLabel: String) {
    BN_TO_GENZ_EN("bn_to_genz_en", "BN → Gen-Z EN"),
    BN_TO_NORMAL_EN("bn_to_normal_en", "BN → Normal EN"),
    EN_TO_BN("en_to_bn", "EN → বাংলা");

    companion object {
        fun fromWire(value: String): TransformMode = when (value) {
            EN_TO_BN.wireValue -> EN_TO_BN
            BN_TO_NORMAL_EN.wireValue -> BN_TO_NORMAL_EN
            else -> BN_TO_GENZ_EN
        }
    }
}

@Serializable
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

@Serializable
enum class ThemeMode {
    DARK,
    LIGHT
}

enum class DesktopTab(val label: String) {
    STUDIO("Studio"),
    HISTORY("History"),
    EMOJI("Emoji"),
    SETTINGS("Settings")
}

enum class HistoryFilter(val label: String) {
    ALL("All"),
    GEN_Z("Gen-Z"),
    NORMAL("Normal"),
    EN_TO_BN("EN → বাংলা")
}

@Serializable
data class TransformResult(
    val mode: TransformMode,
    val output: String,
    val rawJson: String,
    val latencyMs: Long = 0L,
    val modelUsed: String = ""
)

sealed interface TransformUiState {
    data object Idle : TransformUiState
    data object Loading : TransformUiState
    data class Success(val result: TransformResult) : TransformUiState
    data class Error(
        val message: String,
        val missingApiKey: Boolean = false
    ) : TransformUiState
}

@Serializable
data class HistoryEntry(
    val id: String,
    val input: String,
    val output: String,
    val mode: TransformMode,
    val rawJson: String,
    val latencyMs: Long = 0L,
    val modelUsed: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
data class DesktopSettings(
    val defaultStyle: TranslateStyle = TranslateStyle.GEN_Z,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val avroEnabledByDefault: Boolean = true,
    val showJsonPreview: Boolean = false,
    val geminiApiKey: String = ""
)

data class AvroComposerState(
    val enabled: Boolean = true,
    val activeWord: String = "",
    val tokenStart: Int = 0,
    val tokenEnd: Int = 0,
    val suggestions: List<String> = emptyList(),
    val selectedIndex: Int = 0
)

data class StarterPhrase(
    val id: String,
    val text: String,
    val tag: String
)

val DESKTOP_STARTER_PHRASES = listOf(
    StarterPhrase(
        id = "banglish_class",
        text = "bhai ajke class e jamu na, onek ghum pacche",
        tag = "Banglish"
    ),
    StarterPhrase(
        id = "banglish_tea",
        text = "tumi je kotha ta bolla, ami ekdom shock hoye gesi",
        tag = "Banglish"
    ),
    StarterPhrase(
        id = "bangla_script",
        text = "আজকে সন্ধ্যা ৭টায় রহিমের সাথে চা খেতে যাবো",
        tag = "বাংলা"
    ),
    StarterPhrase(
        id = "english_movie",
        text = "No way we just missed the last bus by 2 minutes!",
        tag = "English"
    ),
    StarterPhrase(
        id = "english_hangout",
        text = "Bro, let's grab coffee at 5 and talk about the trip.",
        tag = "English"
    )
)
