package com.vibekey.desktop

import com.vibekey.desktop.data.DesktopStorage
import com.vibekey.desktop.data.GeminiDesktopService
import com.vibekey.desktop.engine.BanglaPhoneticEngine
import com.vibekey.desktop.model.DesktopSettings
import com.vibekey.desktop.model.HistoryEntry
import com.vibekey.desktop.model.ThemeMode
import com.vibekey.desktop.model.TransformMode
import com.vibekey.desktop.model.TranslateStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class AvroAndModelTest {

    @Test
    fun commonWordsTransliterateAccurately() {
        assertEquals("আমি", BanglaPhoneticEngine.transliterate("ami"))
        assertEquals("ভালোবাসি", BanglaPhoneticEngine.transliterate("bhalobashi"))
        assertEquals("বাংলাদেশ", BanglaPhoneticEngine.transliterate("bangladesh"))
        assertEquals("কেমন", BanglaPhoneticEngine.transliterate("kemon"))
    }

    @Test
    fun suggestionsIncludeBanglaAndRawFallback() {
        val list = BanglaPhoneticEngine.suggestions("ami")
        assertTrue(list.isNotEmpty())
        assertEquals("আমি", list.first())
        assertTrue(list.contains("ami"))
    }

    @Test
    fun activeTokenExtractionAndReplacementWork() {
        val text = "hello ami"
        val token = BanglaPhoneticEngine.extractActiveToken(text, text.length)
        assertNotNull(token)
        assertEquals("ami", token!!.word)
        assertEquals(6, token.start)
        assertEquals(9, token.end)

        val (updated, cursor) = BanglaPhoneticEngine.replaceToken(
            text = text,
            start = token.start,
            end = token.end,
            replacement = "আমি",
            appendSpace = true
        )
        assertEquals("hello আমি ", updated)
        assertEquals(updated.length, cursor)
    }

    @Test
    fun parsesGeminiStructuredJsonCleanly() {
        val service = GeminiDesktopService()
        val sampleResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"mode\":\"bn_to_genz_en\",\"output\":\"I'm literally not going to class today, too sleepy fr\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val result = service.parseTransformResponse(
            rawResponse = sampleResponse,
            fallbackStyle = TranslateStyle.GEN_Z,
            latencyMs = 240L,
            modelUsed = "gemini-2.5-flash-lite"
        )
        assertEquals(TransformMode.BN_TO_GENZ_EN, result.mode)
        assertEquals("I'm literally not going to class today, too sleepy fr", result.output)
        assertEquals(240L, result.latencyMs)
    }

    @Test
    fun desktopStorageRoundTripsSettingsAndHistory() {
        val tempDir = Files.createTempDirectory("vibekey_desktop_test").toFile()
        try {
            val storage = DesktopStorage(tempDir)
            val savedSettings = DesktopSettings(
                defaultStyle = TranslateStyle.NORMAL,
                themeMode = ThemeMode.LIGHT,
                avroEnabledByDefault = false,
                showJsonPreview = true
            )
            storage.saveSettings(savedSettings)
            assertEquals(savedSettings, storage.loadSettings())

            val entry = HistoryEntry(
                id = "1",
                input = "ami valo achi",
                output = "I am doing well.",
                mode = TransformMode.BN_TO_NORMAL_EN,
                rawJson = """{"mode":"bn_to_normal_en","output":"I am doing well."}""",
                latencyMs = 150L,
                modelUsed = "gemini-2.5-flash-lite",
                timestampMs = 123456L
            )
            storage.saveHistory(listOf(entry))
            assertEquals(listOf(entry), storage.loadHistory())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
