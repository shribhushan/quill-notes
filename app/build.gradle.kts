import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Release signing credentials come from keystore.properties (git-ignored) or QUILL_* environment
// variables; they are never written in this file. Without them the release build is simply unsigned.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(propertyKey: String, envKey: String): String? =
    keystoreProperties.getProperty(propertyKey) ?: System.getenv(envKey)

android {
    namespace = "com.quillnotes"
    // Compose 1.13 needs API 37.1 to compile against. targetSdk is separate: raising it changes how the
    // system treats the app at runtime.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.quillnotes"
        minSdk = 31 // Android 12 — supports last 3 major versions (12, 13, 14/15)
        targetSdk = 36 // Google Play requires API 36 for new apps and updates since 31 August 2026
        versionCode = 7
        versionName = "2.5.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        // Room schema export
        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
        }
    }

    signingConfigs {
        // A fixed, checked-in debug-signing key (see app/ci-debug.keystore and
        // .gitignore for why it's committed) so every build — local, CI, or
        // handed to a tester — shares the same SHA-1 fingerprint. Without
        // this, Gradle's default debug signing config auto-generates a new
        // random key on any machine where ~/.android/debug.keystore doesn't
        // already exist (every fresh CI runner), making it impossible to
        // register a stable SHA-1 with Google/Microsoft OAuth clients.
        create("ciDebug") {
            storeFile = file("ci-debug.keystore")
            storePassword = "android"
            keyAlias = "quillnotes-ci-debug"
            keyPassword = "android"
        }

        // Play Store signing key: see PLAY_STORE_PUBLISHING_GUIDE.md, part 3.
        val releaseStoreFile = signingValue("storeFile", "QUILL_KEYSTORE_FILE")
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = signingValue("storePassword", "QUILL_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "QUILL_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "QUILL_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        debug {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("ciDebug")
        }
        // Debug-signed but minified/shrunk, purely so a sideload-sized APK
        // (the unminified debug build pulls in the full bytecode of every
        // dependency — Drive API, MSAL, Play Services Auth — at ~70MB) can be
        // installed for manual testing without a release signing setup.
        create("sideload") {
            initWith(getByName("debug"))
            matchingFallbacks += listOf("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Several transitive libraries (Apache HttpComponents pulled in via
            // the Google API client / MSAL, etc.) ship duplicate META-INF
            // metadata files that the resource merger can't reconcile on its own.
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE"
            excludes += "/META-INF/LICENSE.txt"
            excludes += "/META-INF/LICENSE.md"
            excludes += "/META-INF/NOTICE"
            excludes += "/META-INF/NOTICE.txt"
            excludes += "/META-INF/NOTICE.md"
            excludes += "/META-INF/ASL2.0"
            excludes += "/META-INF/*.kotlin_module"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // Core Android
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.fragment:fragment-ktx:1.6.2")

    // Compose BOM
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.10.2")

    // Room Database
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // Hilt DI
    implementation("com.google.dagger:hilt-android:2.61")
    ksp("com.google.dagger:hilt-compiler:2.61")
    implementation("androidx.hilt:hilt-navigation-compose:1.4.0")

    // DataStore Preferences
    implementation("androidx.datastore:datastore-preferences:1.0.0")

    // Security / Encryption
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("com.google.crypto.tink:tink-android:1.12.0")

    // Google Drive API
    implementation("com.google.android.gms:play-services-auth:20.7.0")
    implementation("com.google.api-client:google-api-client-android:2.2.0")
    implementation("com.google.apis:google-api-services-drive:v3-rev20231128-2.0.0")
    implementation("com.google.http-client:google-http-client-gson:1.43.3")

    // Microsoft Graph (OneDrive)
    implementation("com.microsoft.identity.client:msal:5.0.0") {
        // Surface Duo dual-screen support — unpublished/unresolvable transitive
        // dependency that isn't needed for this app's use of MSAL.
        exclude(group = "com.microsoft.device.display", module = "display-mask")
        // MSAL's optional telemetry hooks pull in an OpenTelemetry BOM that
        // Gradle's variant-aware resolution can't consume (published as a
        // plain dependency instead of an import-scope platform). Not needed
        // for sign-in/token acquisition.
        exclude(group = "io.opentelemetry")
    }
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // Home-screen widgets
    implementation("androidx.glance:glance-appwidget:1.1.1")

    // On-device OCR for "scan to text" (bundled models: works offline; Latin + Devanagari)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")

    // Biometric authentication
    implementation("androidx.biometric:biometric:1.2.0-alpha05")

    // WorkManager + Hilt Worker integration
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("androidx.hilt:hilt-work:1.4.0")
    ksp("androidx.hilt:hilt-compiler:1.4.0")

    // Splash screen
    implementation("androidx.core:core-splashscreen:1.0.1")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Every variant's Room processor exports to the same app/schemas/ file. When two
// KSP tasks overlap (debug + sideload in one build), one can read the file while
// the other is rewriting it and fail with "Empty schema file". Run them in order.
tasks.configureEach {
    when (name) {
        "kspSideloadKotlin" -> mustRunAfter("kspDebugKotlin")
        "kspReleaseKotlin" -> mustRunAfter("kspDebugKotlin", "kspSideloadKotlin")
    }
}
