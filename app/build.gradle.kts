import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

fun git(vararg args: String): String = try {
    providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim()
} catch (e: Exception) {
    ""
}

// Short commit hash (+ marks uncommitted changes), shown in the app so a bug report names the exact build.
val gitHash = git("rev-parse", "--short", "HEAD").ifEmpty { "nogit" } +
    (if (git("status", "--porcelain", "--untracked-files=no").isNotEmpty()) "+" else "")

val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
    else logger.warn("keystore.properties not found: the release APK will be UNSIGNED and not installable")
}

android {
    namespace = "it.intesys.audiototext"
    compileSdk = 35

    defaultConfig {
        applicationId = "it.intesys.audiototext"
        minSdk = 29
        targetSdk = 35
        versionCode = 11
        versionName = "1.7.0"
        buildConfigField("String", "GIT_HASH", "\"$gitHash\"")
        ndk { abiFilters += "arm64-v8a" }
        // Native code must be optimized even in debug APKs: Whisper is unusably slow at -O0
        externalNativeBuild { cmake { arguments += listOf("-DCMAKE_BUILD_TYPE=Release") } }
    }
    signingConfigs {
        if (keystoreProps.containsKey("storeFile")) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    lint {
        // lifecycle 2.9.x (pulled in by the newer Compose BOM) ships a lint check built against a Kotlin
        // analysis API that AGP 8.7.3 lint does not provide; it crashes lintVitalAnalyzeRelease.
        // Remove together with the AGP 9.1 upgrade.
        disable += "NullSafeMutableLiveData"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    ndkVersion = "27.2.12479018"
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    // Overrides the BOM's 1.4.0 for the Expressive APIs; alpha18 is the last release that still builds with compileSdk 35.
    implementation("androidx.compose.material3:material3:1.5.0-alpha18")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // android.jar's org.json is a stub on the JVM
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
