// Top-level build file for DroidDM.
// Toolchain versions are pinned by Phase 0 (TECHNICAL_DECISIONS.md):
// Kotlin 2.4.21, AGP 9.5.0, Gradle 9.6.0, JDK 17.
plugins {
    id("com.android.application") version "9.5.0" apply false
    // No org.jetbrains.kotlin.android plugin: AGP 9.0+ has built-in Kotlin
    // support and rejects that plugin. Compose plugin still required.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
