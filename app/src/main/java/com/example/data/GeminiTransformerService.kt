package com.example.data

import android.os.SystemClock
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiTransformer"

// Ultra-fast primary model for real-time keyboard latency; Hydrogen as failover.
private const val FAST_MODEL = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL = "gemini-4-hydrogen"
private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val FALLBACK_TIMEOUT_MS = 32_000L
private const val MAX_CACHE_SIZE = 80

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val TRANSFORMER_SYSTEM_INSTRUCTION = """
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

private const val EXPLAIN_BANGLA_SYSTEM_INSTRUCTION = """
You are TransKey Lens, a super fast chat message translator and explainer for Bengali users reading messages from apps like Instagram, WhatsApp, or Messenger.
Given a chat message (which may contain English, Gen-Z slang, abbreviations like "fr/ngl/wyd/tbvh/lowkey", Banglish, or mixed text), return ONLY valid JSON:
{"translation_bn":"...","explanation_bn":"..."}

Rules:
- "translation_bn": Natural, accurate, everyday conversational Bangla translation (Bengali script). Keep names and numbers intact.
- "explanation_bn": A very short, crystal-clear 1-sentence explanation in friendly everyday Bangla explaining the exact meaning, vibe, or any slang/short form used (e.g., tone, joke, sarcasm, or shortcut). If already straightforward, briefly clarify the sender's intent in one short Bangla sentence.
- Keep both fields concise and instant to read inside a tiny floating chat bubble.
- No markdown fences, no extra keys.
"""

class GeminiTransformerService {

    private val cacheLock = Any()
    private val transformCache = object : LinkedHashMap<String, TransformResult>(MAX_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TransformResult>?): Boolean =
            size > MAX_CACHE_SIZE
    }
    private val explainCache = object : LinkedHashMap<String, BanglaExplainResult>(MAX_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BanglaExplainResult>?): Boolean =
            size > MAX_CACHE_SIZE
    }

    private val transformSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "mode" to Schema.enumeration(
                    values = listOf(
                        TransformMode.BN_TO_GENZ_EN.wireValue,
                        TransformMode.BN_TO_NORMAL_EN.wireValue,
                        TransformMode.EN_TO_BN.wireValue
                    ),
                    description = "Detected translation direction and style"
                ),
                "output" to Schema.string(
                    description = "Ready-to-send translated text"
                )
            )
        )
    }

    private val explainSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "translation_bn" to Schema.string(
                    description = "Natural everyday Bangla translation"
                ),
                "explanation_bn" to Schema.string(
                    description = "Short 1-sentence friendly Bangla explanation of the meaning or slang"
                )
            )
        )
    }

    private val transformSystemContent by lazy {
        content { text(TRANSFORMER_SYSTEM_INSTRUCTION.trimIndent()) }
    }

    private val explainSystemContent by lazy {
        content { text(EXPLAIN_BANGLA_SYSTEM_INSTRUCTION.trimIndent()) }
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        sysContent: com.google.firebase.ai.type.Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = sysContent
    )

    private val fastTransformModel by lazy {
        buildModel(FAST_MODEL, ThinkingLevel.MINIMAL, transformSchema, transformSystemContent)
    }

    private val fallbackTransformModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
        buildModel(FALLBACK_MODEL, ThinkingLevel.LOW, transformSchema, transformSystemContent)
    }

    private val fastExplainModel by lazy {
        buildModel(FAST_MODEL, ThinkingLevel.MINIMAL, explainSchema, explainSystemContent)
    }

    private val fallbackExplainModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.LOW, explainSchema, explainSystemContent)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, FAST_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast model ($FAST_MODEL) timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Fast model ($FAST_MODEL) hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
    }

    suspend fun transform(
        inputText: String,
        style: TranslateStyle
    ): TransformResult {
        val trimmed = inputText.trim()
        require(trimmed.isNotEmpty()) { "Input text cannot be empty." }

        val cacheKey = "${style.wireValue}::$trimmed"
        synchronized(cacheLock) {
            transformCache[cacheKey]?.let { cached ->
                return cached.copy(latencyMs = 0L)
            }
        }

        val startedAt = SystemClock.elapsedRealtime()
        val prompt = JSONObject()
            .put("style", style.wireValue)
            .put("input", trimmed)
            .toString()

        val (jsonString, modelUsed) = runWithFallback(
            primary = fastTransformModel,
            fallback = fallbackTransformModel
        ) { model, name ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString() to name
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model returned an empty JSON response.")
        }

        val json = JSONObject(jsonString)
        val rawMode = json.getString("mode")
        val mode = when (rawMode) {
            TransformMode.BN_TO_GENZ_EN.wireValue -> TransformMode.BN_TO_GENZ_EN
            TransformMode.BN_TO_NORMAL_EN.wireValue -> TransformMode.BN_TO_NORMAL_EN
            TransformMode.EN_TO_BN.wireValue -> TransformMode.EN_TO_BN
            else -> throw IllegalStateException("Unexpected mode returned: $rawMode")
        }
        val output = json.getString("output").trim()
        if (output.isEmpty()) {
            throw IllegalStateException("Model returned an empty translated output.")
        }

        val elapsedMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
        val result = TransformResult(
            mode = mode,
            output = output,
            rawJson = TransformResult.formatJson(mode, output),
            latencyMs = elapsedMs,
            modelUsed = modelUsed
        )
        synchronized(cacheLock) {
            transformCache[cacheKey] = result
        }
        return result
    }

    suspend fun explainInBangla(inputText: String): BanglaExplainResult {
        val trimmed = inputText.trim()
        require(trimmed.isNotEmpty()) { "No text detected under the lens." }

        synchronized(cacheLock) {
            explainCache[trimmed]?.let { cached ->
                return cached.copy(latencyMs = 0L)
            }
        }

        val startedAt = SystemClock.elapsedRealtime()
        val (jsonString, _) = runWithFallback(
            primary = fastExplainModel,
            fallback = fallbackExplainModel
        ) { model, name ->
            val buffer = StringBuilder()
            model.generateContentStream(trimmed).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString() to name
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model returned an empty explanation.")
        }

        val json = JSONObject(jsonString)
        val translationBn = json.getString("translation_bn").trim()
        val explanationBn = json.getString("explanation_bn").trim()
        if (translationBn.isEmpty()) {
            throw IllegalStateException("Model returned an empty Bangla translation.")
        }

        val elapsedMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
        val result = BanglaExplainResult(
            original = trimmed,
            translationBn = translationBn,
            explanationBn = explanationBn,
            latencyMs = elapsedMs
        )
        synchronized(cacheLock) {
            explainCache[trimmed] = result
        }
        return result
    }
}
