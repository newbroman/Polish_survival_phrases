plugins {
    // AGP 9 compiles Kotlin itself (built-in Kotlin), as in Pocket Life; the Compose compiler plugin matches its Kotlin
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}
