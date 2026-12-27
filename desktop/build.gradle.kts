import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.2.20"
    kotlin("plugin.compose") version "2.2.20"
    kotlin("plugin.serialization") version "2.2.20"
    id("org.jetbrains.compose") version "1.9.3"
}

group = "com.vibekey.desktop"
version = "1.0.0"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}

// Optional build-time Gemini key from GitHub Actions Secret or local env (never hardcoded).
val injectedGeminiKey: String = System.getenv("GEMINI_API_KEY")?.trim().orEmpty()
val generatedConfigDir = layout.buildDirectory.dir("generated/source/vibekeyConfig")

val generateBuildConfig by tasks.registering {
    val outFile = generatedConfigDir.map { it.file("com/vibekey/desktop/BuildConfig.kt") }
    inputs.property("hasKey", injectedGeminiKey.isNotEmpty())
    outputs.file(outFile)
    doLast {
        val escaped = injectedGeminiKey
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        val target = outFile.get().asFile
        target.parentFile.mkdirs()
        target.writeText(
            """
            package com.vibekey.desktop

            internal object BuildConfig {
                const val APP_VERSION: String = "${project.version}"
                const val DEFAULT_GEMINI_API_KEY: String = "$escaped"
            }
            """.trimIndent() + "\n"
        )
    }
}

sourceSets.named("main") {
    kotlin.srcDir(generatedConfigDir)
}

tasks.named("compileKotlin") {
    dependsOn(generateBuildConfig)
}

compose.desktop {
    application {
        mainClass = "com.vibekey.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "VibeKey"
            packageVersion = "1.0.0"
            description = "Calm Clay & Glass Banglish/Bengali AI Translator with Live Avro Phonetic Typing"
            vendor = "VibeKey"
            copyright = "© 2026 VibeKey"

            // Needed for java.net.http.HttpClient & TLS on jpackaged JVM runtime
            modules("java.net.http", "java.logging", "jdk.crypto.ec")

            windows {
                menu = true
                shortcut = true
                dirChooser = true
                perUserInstall = true
                menuGroup = "VibeKey"
                upgradeUuid = "9d4c6f4a-5e2b-4d7c-9a1b-7c8e6f0a2b3c"
                val icoFile = file("src/main/resources/vibekey.ico")
                if (icoFile.exists()) {
                    iconFile.set(icoFile)
                }
            }
        }
    }
}
