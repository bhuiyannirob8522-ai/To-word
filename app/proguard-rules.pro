# VibeKey R8 / ProGuard keep rules for safe shrinking

# Keep Android entry points & services
-keep class com.example.VibeKeyApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.ime.VibeKeyInputMethodService { *; }
-keep class com.example.ime.VibeKeyLensAccessibilityService { *; }

# Keep Room entities & generated databases
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Keep Firebase AI Logic / App Check / reCAPTCHA & kotlinx.serialization metadata
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.google.firebase.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.recaptcha.**
-dontwarn kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep class com.example.data.** { *; }
