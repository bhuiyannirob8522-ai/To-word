package com.example.data

import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "GeminiDirectRest"
private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
private const val PRIMARY_MODEL = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL = "gemini-4-hydrogen"
private const val CONNECT_TIMEOUT_MS = 10_000
private const val READ_TIMEOUT_PRIMARY_MS = 18_000
private const val READ_TIMEOUT_FALLBACK_MS = 28_000

internal const val DIRECT_TRANSFORM_SYSTEM_INSTRUCTION = """
You are TransKey, an instant two-way keyboard translator for Banglish, Bengali, and English.
Input JSON: {"style":"gen_z|normal","input":"..."}
Return ONLY valid JSON: {"mode":"bn_to_genz_en|bn_to_normal_en|en_to_bn","output":"..."}

Rules:
- Auto-detect input language/script. Preserve meaning, names, numbers, and dates.
- No slurs, no explanations, no markdown fences, no extra keys.
- Banglish / বাংলা + style "gen_z": mode="bn_to_genz_en", output in crisp, natural Gen-Z English (light modern slang like ngl, lowkey, fr, no shot, cooked — never cringe).
- Banglish / বাংলা + style "normal": mode="bn_to_normal_en", output in clean, everyday standard English (no slang).
- English + style "gen_z": mode="en_to_bn", output in lively casual Gen-Z conversational Bangla (Bengali script).
- English + style "normal": mode="en_to_bn", output in natural everyday spoken Bangla (Bengali script, not textbook Bangla).
"""

internal const val DIRECT_EXPLAIN_SYSTEM_INSTRUCTION = """
You are TransKey Lens, a super fast chat message translator and explainer for Bengali users reading messages from apps like Instagram, WhatsApp, or Messenger.
Given a chat message (which may contain English, Gen-Z slang, abbreviations like "fr/ngl/wyd/tbvh/lowkey", Banglish, or mixed text), return ONLY valid JSON:
{"translation_bn":"...","explanation_bn":"..."}

Rules:
- "translation_bn": Natural, accurate, everyday conversational Bangla translation (Bengali script). Keep names and numbers intact.
- "explanation_bn": A very short, crystal-clear 1-sentence explanation in friendly everyday Bangla explaining the exact meaning, vibe, or any slang/short form used (e.g., tone, joke, sarcasm, or shortcut). If already straightforward, briefly clarify the sender's intent in one short Bangla sentence.
- Keep both fields concise and instant to read inside a tiny floating chat bubble.
- No markdown fences, no extra keys.
"""

/**
 * Lightweight HTTPS REST client for the user's optional personal Gemini API key.
 * Uses Android's built-in HttpURLConnection (zero extra APK dependencies) and sends
 * the key strictly via the x-goog-api-key header. Never logs key material.
 */
class GeminiDirectRestClient {

    private class TransientHttpException(message: String) : IOException(message)

    suspend fun transform(
        inputText: String,
        style: TranslateStyle,
        apiKey: String
    ): TransformResult = withContext(Dispatchers.IO) {
        val cleanedKey = apiKey.trim()
        require(cleanedKey.isNotEmpty()) { "Personal Gemini API key is missing." }
        val trimmed = inputText.trim()
        require(trimmed.isNotEmpty()) { "Input text cannot be empty." }

        val startedAt = SystemClock.elapsedRealtime()
        val prompt = JSONObject()
            .put("style", style.wireValue)
            .put("input", trimmed)
            .toString()

        val schema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "mode",
                        JSONObject()
                            .put("type", "STRING")
                            .put(
                                "enum",
                                JSONArray(
                                    listOf(
                                        TransformMode.BN_TO_GENZ_EN.wireValue,
                                        TransformMode.BN_TO_NORMAL_EN.wireValue,
                                        TransformMode.EN_TO_BN.wireValue
                                    )
                                )
                            )
                    )
                    .put("output", JSONObject().put("type", "STRING"))
            )
            .put("required", JSONArray(listOf("mode", "output")))

        val (rawJsonText, modelUsed) = callWithFallback(
            apiKey = cleanedKey,
            systemInstruction = DIRECT_TRANSFORM_SYSTEM_INSTRUCTION.trimIndent(),
            userText = prompt,
            responseSchema = schema
        )

        val json = JSONObject(stripMarkdownFences(rawJsonText))
        val mode = TransformMode.fromWire(json.optString("mode"))
        val output = json.optString("output").trim()
        if (output.isEmpty()) {
            throw IllegalStateException("Model returned an empty translated output.")
        }

        val elapsedMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
        TransformResult(
            mode = mode,
            output = output,
            rawJson = TransformResult.formatJson(mode, output),
            latencyMs = elapsedMs,
            modelUsed = modelUsed
        )
    }

    suspend fun explainInBangla(
        inputText: String,
        apiKey: String
    ): BanglaExplainResult = withContext(Dispatchers.IO) {
        val cleanedKey = apiKey.trim()
        require(cleanedKey.isNotEmpty()) { "Personal Gemini API key is missing." }
        val trimmed = inputText.trim()
        require(trimmed.isNotEmpty()) { "No text detected under the lens." }

        val startedAt = SystemClock.elapsedRealtime()
        val schema = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put("translation_bn", JSONObject().put("type", "STRING"))
                    .put("explanation_bn", JSONObject().put("type", "STRING"))
            )
            .put("required", JSONArray(listOf("translation_bn", "explanation_bn")))

        val (rawJsonText, _) = callWithFallback(
            apiKey = cleanedKey,
            systemInstruction = DIRECT_EXPLAIN_SYSTEM_INSTRUCTION.trimIndent(),
            userText = trimmed,
            responseSchema = schema
        )

        val json = JSONObject(stripMarkdownFences(rawJsonText))
        val translationBn = json.optString("translation_bn").trim()
        val explanationBn = json.optString("explanation_bn").trim()
        if (translationBn.isEmpty()) {
            throw IllegalStateException("Model returned an empty Bangla translation.")
        }

        val elapsedMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
        BanglaExplainResult(
            original = trimmed,
            translationBn = translationBn,
            explanationBn = explanationBn,
            latencyMs = elapsedMs
        )
    }

    private fun callWithFallback(
        apiKey: String,
        systemInstruction: String,
        userText: String,
        responseSchema: JSONObject
    ): Pair<String, String> {
        return try {
            val text = executeRequest(
                model = PRIMARY_MODEL,
                apiKey = apiKey,
                systemInstruction = systemInstruction,
                userText = userText,
                responseSchema = responseSchema,
                readTimeoutMs = READ_TIMEOUT_PRIMARY_MS
            )
            text to PRIMARY_MODEL
        } catch (e: CancellationException) {
            throw e
        } catch (e: TransientHttpException) {
            Log.w(TAG, "Primary model ($PRIMARY_MODEL) hit transient error; falling back to $FALLBACK_MODEL")
            val text = executeRequest(
                model = FALLBACK_MODEL,
                apiKey = apiKey,
                systemInstruction = systemInstruction,
                userText = userText,
                responseSchema = responseSchema,
                readTimeoutMs = READ_TIMEOUT_FALLBACK_MS
            )
            text to FALLBACK_MODEL
        }
    }

    private fun executeRequest(
        model: String,
        apiKey: String,
        systemInstruction: String,
        userText: String,
        responseSchema: JSONObject,
        readTimeoutMs: Int
    ): String {
        val url = URL("$BASE_URL/$model:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        val body = JSONObject()
            .put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userText)))
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", responseSchema)
                    .put("temperature", 0.4)
            )
            .toString()

        try {
            conn.outputStream.use { out ->
                out.write(body.toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val apiError = parseErrorMessage(rawResponse, code)
                if (code == 404 || code == 429 || code == 500 || code == 502 || code == 503 || code == 504) {
                    throw TransientHttpException(apiError)
                }
                throw IOException(apiError)
            }

            val root = JSONObject(rawResponse)
            val candidates = root.optJSONArray("candidates")
            val text = candidates
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
                .trim()

            if (text.isEmpty()) {
                throw IllegalStateException("Gemini API returned an empty response.")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun parseErrorMessage(rawErrorBody: String, statusCode: Int): String {
        return try {
            val obj = JSONObject(rawErrorBody)
            val msg = obj.optJSONObject("error")?.optString("message").orEmpty().trim()
            if (msg.isNotEmpty()) "HTTP $statusCode: $msg" else "HTTP $statusCode request failed."
        } catch (_: Exception) {
            "HTTP $statusCode request failed."
        }
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}
