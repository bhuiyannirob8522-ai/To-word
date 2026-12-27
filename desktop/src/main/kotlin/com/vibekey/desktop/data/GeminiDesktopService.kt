package com.vibekey.desktop.data

import com.vibekey.desktop.BuildConfig
import com.vibekey.desktop.model.TransformMode
import com.vibekey.desktop.model.TransformResult
import com.vibekey.desktop.model.TranslateStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class MissingApiKeyException :
    IllegalStateException("Add a Gemini API key in Settings to enable AI translation.")

/**
 * Lightweight Gemini REST client for Windows Desktop using JDK 17+ HttpClient.
 * Never hardcodes API keys — reads from Settings, GEMINI_API_KEY env var, or optional build-time secret.
 */
class GeminiDesktopService {

    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, TransformResult>(MAX_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TransformResult>?): Boolean =
            size > MAX_CACHE_SIZE
    }

    fun resolveApiKey(settingsKey: String): String {
        val local = settingsKey.trim()
        if (local.isNotEmpty()) return local
        val env = System.getenv("GEMINI_API_KEY")?.trim().orEmpty()
        if (env.isNotEmpty()) return env
        return BuildConfig.DEFAULT_GEMINI_API_KEY.trim()
    }

    suspend fun transform(
        inputText: String,
        style: TranslateStyle,
        settingsApiKey: String
    ): TransformResult = withContext(Dispatchers.IO) {
        val trimmed = inputText.trim()
        require(trimmed.isNotEmpty()) { "Type or paste something first." }

        val apiKey = resolveApiKey(settingsApiKey)
        if (apiKey.isEmpty()) {
            throw MissingApiKeyException()
        }

        val cacheKey = "${style.wireValue}::$trimmed"
        synchronized(cacheLock) {
            cache[cacheKey]?.let { return@withContext it.copy(latencyMs = 0L) }
        }

        val startedNs = System.nanoTime()
        val userPayload = buildJsonObject {
            put("style", style.wireValue)
            put("input", trimmed)
        }.toString()

        val (rawResponse, modelUsed) = callWithFallback(
            apiKey = apiKey,
            userPrompt = userPayload
        )

        val result = parseTransformResponse(
            rawResponse = rawResponse,
            fallbackStyle = style,
            latencyMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L),
            modelUsed = modelUsed
        )

        synchronized(cacheLock) {
            cache[cacheKey] = result
        }
        result
    }

    suspend fun testApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty()) {
            return@withContext Result.failure(MissingApiKeyException())
        }
        try {
            val res = callModel(
                model = PRIMARY_MODEL,
                apiKey = cleaned,
                userPrompt = buildJsonObject {
                    put("style", TranslateStyle.NORMAL.wireValue)
                    put("input", "ami valo achi")
                }.toString(),
                timeoutSeconds = 12L
            )
            val parsed = parseTransformResponse(res, TranslateStyle.NORMAL, 0L, PRIMARY_MODEL)
            Result.success("Connected! Sample output: \"${parsed.output}\"")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun callWithFallback(apiKey: String, userPrompt: String): Pair<String, String> {
        var lastError: Exception? = null
        for (model in listOf(PRIMARY_MODEL, FALLBACK_MODEL)) {
            try {
                val body = callModel(
                    model = model,
                    apiKey = apiKey,
                    userPrompt = userPrompt,
                    timeoutSeconds = if (model == PRIMARY_MODEL) 15L else 25L
                )
                return body to model
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiHttpException) {
                lastError = e
                if (e.statusCode in listOf(400, 401, 403)) {
                    throw e
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Translation failed. Please try again.")
    }

    private fun callModel(
        model: String,
        apiKey: String,
        userPrompt: String,
        timeoutSeconds: Long
    ): String {
        val requestBody = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", TRANSFORMER_SYSTEM_INSTRUCTION.trimIndent()) })
                }
            }
            putJsonArray("contents") {
                add(buildJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        add(buildJsonObject { put("text", userPrompt) })
                    }
                })
            }
            putJsonObject("generationConfig") {
                put("responseMimeType", "application/json")
                putJsonObject("responseSchema") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("mode") {
                            put("type", "STRING")
                            putJsonArray("enum") {
                                add(TransformMode.BN_TO_GENZ_EN.wireValue)
                                add(TransformMode.BN_TO_NORMAL_EN.wireValue)
                                add(TransformMode.EN_TO_BN.wireValue)
                            }
                        }
                        putJsonObject("output") {
                            put("type", "STRING")
                        }
                    }
                    putJsonArray("required") {
                        add("mode")
                        add("output")
                    }
                }
                put("maxOutputTokens", 1024)
            }
        }.toString()

        val request = HttpRequest.newBuilder()
            .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"))
            .timeout(Duration.ofSeconds(timeoutSeconds))
            .header("Content-Type", "application/json; charset=UTF-8")
            .header("x-goog-api-key", apiKey)
            .POST(HttpRequest.BodyPublishers.ofString(requestBody, Charsets.UTF_8))
            .build()

        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(Charsets.UTF_8))
        val status = response.statusCode()
        if (status !in 200..299) {
            val message = extractErrorMessage(response.body(), status)
            throw ApiHttpException(status, message)
        }
        return response.body()
    }

    private fun extractErrorMessage(body: String, status: Int): String {
        val parsedMsg = runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        return when (status) {
            400 -> parsedMsg ?: "Invalid request or API key format."
            401, 403 -> "API key rejected ($status). Please verify it in Settings."
            429 -> "Rate limit reached. Please wait a few seconds and retry."
            else -> parsedMsg ?: "Gemini request failed (HTTP $status)."
        }
    }

    internal fun parseTransformResponse(
        rawResponse: String,
        fallbackStyle: TranslateStyle,
        latencyMs: Long,
        modelUsed: String
    ): TransformResult {
        val root = json.parseToJsonElement(rawResponse).jsonObject
        val textContent = root["candidates"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?: throw IllegalStateException("Gemini returned an empty response.")

        val cleaned = textContent
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val payload: JsonObject = json.parseToJsonElement(cleaned).jsonObject
        val rawMode = payload["mode"]?.jsonPrimitive?.contentOrNull
            ?: if (fallbackStyle == TranslateStyle.GEN_Z) {
                TransformMode.BN_TO_GENZ_EN.wireValue
            } else {
                TransformMode.BN_TO_NORMAL_EN.wireValue
            }
        val mode = TransformMode.fromWire(rawMode)
        val output = payload["output"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (output.isEmpty()) {
            throw IllegalStateException("Model returned an empty translation.")
        }
        val formattedJson = buildJsonObject {
            put("mode", mode.wireValue)
            put("output", output)
        }.toString()

        return TransformResult(
            mode = mode,
            output = output,
            rawJson = formattedJson,
            latencyMs = latencyMs,
            modelUsed = modelUsed
        )
    }

    private class ApiHttpException(val statusCode: Int, message: String) : RuntimeException(message)

    companion object {
        private const val PRIMARY_MODEL = "gemini-3.5-flash-lite"
        private const val FALLBACK_MODEL = "gemini-4-hydrogen"
        private const val MAX_CACHE_SIZE = 80

        private const val TRANSFORMER_SYSTEM_INSTRUCTION = """
You are VibeKey, an instant two-way keyboard translator for Banglish, Bengali, and English.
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
    }
}
