// Top-level build file
plugins {
    // AGP 9 compiles Kotlin itself, so there is no org.jetbrains.kotlin.android plugin. The Kotlin version
    // is the one shared by the Compose and serialization compiler plugins below.
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
    id("com.google.dagger.hilt.android") version "2.61" apply false
}
