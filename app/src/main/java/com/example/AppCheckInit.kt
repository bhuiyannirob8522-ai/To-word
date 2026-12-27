package com.example

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.AppDiagnostics
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

/**
 * Safely ensures the default FirebaseApp is initialized for the application process.
 * Returns true if FirebaseApp is ready, or false if google-services.json resources are missing.
 */
fun ensureFirebaseInitialized(context: Context): Boolean {
    val appCtx = context.applicationContext ?: context
    AppDiagnostics.refreshSigningFingerprint(appCtx)
    return try {
        val ready = if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
            true
        } else {
            val initialized = FirebaseApp.initializeApp(appCtx)
            if (initialized != null) {
                true
            } else {
                val options = FirebaseOptions.fromResource(appCtx)
                if (options != null) {
                    FirebaseApp.initializeApp(appCtx, options)
                    true
                } else {
                    Log.e(TAG, "FirebaseOptions.fromResource returned null — verify app/google-services.json is present at build time.")
                    false
                }
            }
        }
        AppDiagnostics.updateFirebaseStatus(ready)
        ready
    } catch (e: Exception) {
        Log.e(TAG, "ensureFirebaseInitialized failed", e)
        AppDiagnostics.updateFirebaseStatus(false)
        false
    }
}

@Volatile
private var appCheckInstalled = false

/**
 * Release-only helper for background entry points (IME / Accessibility Lens) so
 * reCAPTCHA App Check is still installed even if the user launches them before MainActivity.
 * Never runs in debug builds to avoid overriding MainActivity's launch-intent debug token.
 */
fun ensureReleaseAppCheckInstalled(context: Context) {
    if (!BuildConfig.DEBUG && !appCheckInstalled) {
        configureAppCheck(context, null)
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext ?: context
    AppDiagnostics.refreshSigningFingerprint(appCtx)
    try {
        if (!ensureFirebaseInitialized(appCtx)) {
            Log.e(TAG, "Skipping App Check setup because default FirebaseApp could not be initialized.")
            AppDiagnostics.updateAppCheckStatus(
                provider = "Unavailable",
                recaptchaKeyResolved = false,
                statusMessage = "FirebaseApp missing (google-services.json not bundled)"
            )
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = appCtx.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() is required so the secret is stored before
                // DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            if (!appCheckInstalled) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                appCheckInstalled = true
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            }
            AppDiagnostics.updateAppCheckStatus(
                provider = "Debug",
                recaptchaKeyResolved = false,
                statusMessage = if (!debugToken.isNullOrEmpty()) {
                    "Debug provider active with launch token"
                } else {
                    "Debug provider active (no launch token passed)"
                }
            )
        } else {
            val resId = appCtx.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appCtx.packageName
            )
            if (resId != 0) {
                val siteKey = appCtx.getString(resId)
                if (siteKey.isNotBlank()) {
                    if (!appCheckInstalled) {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        )
                        appCheckInstalled = true
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    }
                    AppDiagnostics.updateAppCheckStatus(
                        provider = "reCAPTCHA",
                        recaptchaKeyResolved = true,
                        statusMessage = "reCAPTCHA Enterprise provider installed (key ${siteKey.take(6)}…)"
                    )
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                    AppDiagnostics.updateAppCheckStatus(
                        provider = "Unavailable",
                        recaptchaKeyResolved = false,
                        statusMessage = "recaptcha_site_key resource is blank"
                    )
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
                AppDiagnostics.updateAppCheckStatus(
                    provider = "Unavailable",
                    recaptchaKeyResolved = false,
                    statusMessage = "recaptcha_site_key resource not found in APK"
                )
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        AppDiagnostics.updateAppCheckStatus(
            provider = "Error",
            recaptchaKeyResolved = false,
            statusMessage = e.localizedMessage ?: "App Check initialization exception"
        )
    }
}
