plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.luzari.qrscanner"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.luzari.qrscanner"
        minSdk = 26
        targetSdk = 36
        // Jeder GitHub-Build bekommt automatisch eine höhere Versionsnummer (Pflicht für Google Play)
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.plus(10) ?: 3
        versionName = "1.1.0"

        // nur ARM-Handys (fast alle) – hält die APK klein
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // Fester Schlüssel im Repo, damit neue Builds ohne Deinstallation über die alte Version installiert werden können.
    // Für einen Play-Store-Release später durch einen eigenen, geheimen Schlüssel ersetzen.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Test-APK: fester Schlüssel aus dem Repo.
            // Store-Build (./gradlew bundleRelease -Pstore): unsigniert, wird danach mit dem geheimen Upload-Schlüssel signiert.
            signingConfig = if (project.hasProperty("store")) null else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")

    val camerax = "1.4.1"
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    // QR-Erkennung offline, Modell ist in der App enthalten (keine Google-Play-Dienste nötig)
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
}
