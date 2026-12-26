package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

private const val TAG = "VibeKeyApplication"

/**
 * Ensures Firebase is initialized across ALL entry points in this process:
 * MainActivity, VibeKeyInputMethodService (keyboard), and VibeKeyLensAccessibilityService.
 */
class VibeKeyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val ready = ensureFirebaseInitialized(this)
        if (ready) {
            configureAppCheck(this, null)
        } else {
            Log.w(TAG, "Firebase resources not found at Application startup.")
        }
    }
}
