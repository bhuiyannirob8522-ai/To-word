package com.vibekey.desktop.data

import com.vibekey.desktop.engine.EmojiCatalog
import com.vibekey.desktop.model.DesktopSettings
import com.vibekey.desktop.model.HistoryEntry
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Lightweight local JSON persistence stored under %APPDATA%\VibeKey on Windows
 * (or ~/.vibekey on Linux/macOS). Zero native database dependencies.
 */
class DesktopStorage(
    private val baseDir: File = resolveAppDataDir()
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val settingsFile: File get() = File(baseDir, "settings.json")
    private val historyFile: File get() = File(baseDir, "history.json")
    private val recentEmojiFile: File get() = File(baseDir, "recent_emojis.json")

    init {
        baseDir.mkdirs()
    }

    fun dataDirectoryPath(): String = baseDir.absolutePath

    fun loadSettings(): DesktopSettings {
        return runCatching {
            if (settingsFile.exists()) {
                json.decodeFromString<DesktopSettings>(settingsFile.readText(Charsets.UTF_8))
            } else {
                DesktopSettings()
            }
        }.getOrDefault(DesktopSettings())
    }

    fun saveSettings(settings: DesktopSettings) {
        runCatching {
            baseDir.mkdirs()
            settingsFile.writeText(json.encodeToString(settings), Charsets.UTF_8)
        }
    }

    fun loadHistory(): List<HistoryEntry> {
        return runCatching {
            if (historyFile.exists()) {
                json.decodeFromString<List<HistoryEntry>>(historyFile.readText(Charsets.UTF_8))
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(entries: List<HistoryEntry>) {
        runCatching {
            baseDir.mkdirs()
            historyFile.writeText(json.encodeToString(entries.take(MAX_HISTORY_ITEMS)), Charsets.UTF_8)
        }
    }

    fun loadRecentEmojis(): List<String> {
        return runCatching {
            if (recentEmojiFile.exists()) {
                val parsed = json.decodeFromString<List<String>>(recentEmojiFile.readText(Charsets.UTF_8))
                if (parsed.isNotEmpty()) parsed else EmojiCatalog.defaultRecent
            } else {
                EmojiCatalog.defaultRecent
            }
        }.getOrDefault(EmojiCatalog.defaultRecent)
    }

    fun saveRecentEmojis(emojis: List<String>) {
        runCatching {
            baseDir.mkdirs()
            recentEmojiFile.writeText(json.encodeToString(emojis.take(MAX_RECENT_EMOJIS)), Charsets.UTF_8)
        }
    }

    companion object {
        private const val MAX_HISTORY_ITEMS = 200
        private const val MAX_RECENT_EMOJIS = 32

        fun resolveAppDataDir(): File {
            val osName = System.getProperty("os.name").orEmpty().lowercase()
            return if ("win" in osName) {
                val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
                    ?: (System.getProperty("user.home") + File.separator + "AppData" + File.separator + "Roaming")
                File(appData, "VibeKey")
            } else {
                File(System.getProperty("user.home"), ".vibekey")
            }
        }
    }
}
