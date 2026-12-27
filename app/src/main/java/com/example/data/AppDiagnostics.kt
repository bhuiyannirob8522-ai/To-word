package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest

data class AiDiagnosticsSnapshot(
    val isReleaseBuild: Boolean = !BuildConfig.DEBUG,
    val firebaseInitialized: Boolean = false,
    val appCheckProvider: String = "Pending",
    val recaptchaKeyResolved: Boolean = false,
    val appCheckStatus: String = "Not initialized yet",
    val signingSha256: String = "",
    val lastEngineUsed: String = "",
    val lastLatencyMs: Long = 0L,
    val lastErrorSummary: String = "",
    val lastErrorHint: String = "",
    val lastErrorTimeMs: Long = 0L
)

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(
        val sampleOutput: String,
        val latencyMs: Long,
        val engineLabel: String
    ) : ConnectionTestState

    data class Failure(
        val message: String,
        val hint: String
    ) : ConnectionTestState
}

/**
 * In-memory snapshot of Firebase App Check initialization, app signing fingerprint,
 * and recent AI call health. Never stores raw API keys.
 */
object AppDiagnostics {
    private val _state = MutableStateFlow(AiDiagnosticsSnapshot())
    val state: StateFlow<AiDiagnosticsSnapshot> = _state.asStateFlow()

    fun updateFirebaseStatus(initialized: Boolean) {
        _state.update { it.copy(firebaseInitialized = initialized) }
    }

    fun updateAppCheckStatus(
        provider: String,
        recaptchaKeyResolved: Boolean,
        statusMessage: String
    ) {
        _state.update {
            it.copy(
                appCheckProvider = provider,
                recaptchaKeyResolved = recaptchaKeyResolved,
                appCheckStatus = statusMessage
            )
        }
    }

    fun recordSuccess(engineLabel: String, latencyMs: Long) {
        _state.update {
            it.copy(
                lastEngineUsed = engineLabel,
                lastLatencyMs = latencyMs,
                lastErrorSummary = "",
                lastErrorHint = "",
                lastErrorTimeMs = 0L
            )
        }
    }

    fun recordError(engineLabel: String, rawMessage: String, usingPersonalKey: Boolean) {
        val summary = rawMessage.ifBlank { "Unknown AI error" }
        _state.update {
            it.copy(
                lastEngineUsed = engineLabel,
                lastErrorSummary = summary,
                lastErrorHint = friendlyErrorHint(summary, usingPersonalKey),
                lastErrorTimeMs = System.currentTimeMillis()
            )
        }
    }

    fun refreshSigningFingerprint(context: Context) {
        val fingerprint = readSigningSha256(context)
        if (fingerprint.isNotBlank()) {
            _state.update { it.copy(signingSha256 = fingerprint) }
        }
    }

    fun isAppCheckErrorMessage(message: String): Boolean {
        val lower = message.lowercase()
        return "app check" in lower ||
            "attestation" in lower ||
            "recaptcha" in lower ||
            "403" in lower && "permission" in lower
    }

    fun friendlyErrorHint(rawMessage: String, usingPersonalKey: Boolean): String {
        val lower = rawMessage.lowercase()
        return when {
            isAppCheckErrorMessage(rawMessage) && !usingPersonalKey ->
                "Emulators like BlueStacks and random GitHub signing keys often fail reCAPTCHA App Check. Add a personal Gemini API key above or test on a real Android phone."
            "api key" in lower || "api_key_invalid" in lower || "401" in lower ->
                "Check that your Gemini API key from Google AI Studio is pasted completely without extra spaces."
            "403" in lower || "permission_denied" in lower ->
                "Your key may be restricted or missing Gemini API access. Create or verify the key in Google AI Studio."
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "Rate limit reached. Wait a few seconds and try again."
            "unknownhost" in lower || "unable to resolve" in lower || "network" in lower || "timeout" in lower ->
                "Network connection failed or timed out. Check internet access in Android / BlueStacks."
            "google_services_json" in lower || "config missing" in lower ->
                "Firebase config is missing from this APK. Enter a personal Gemini API key above to translate right away."
            else ->
                if (usingPersonalKey) {
                    "Personal API Key request failed. Tap Test Connection above to inspect the status."
                } else {
                    "If you are using BlueStacks or a GitHub-built APK, adding a personal Gemini API key above usually fixes this immediately."
                }
        }
    }

    @Suppress("DEPRECATION")
    private fun readSigningSha256(context: Context): String {
        return try {
            val pm = context.packageManager
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo ?: return ""
                val sigs = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                sigs.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES
                )
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return ""

            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString(":") { byte -> "%02X".format(byte) }
        } catch (_: Exception) {
            ""
        }
    }
}
