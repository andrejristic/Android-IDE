plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing comes from CI secrets (see .github/workflows/build.yml).
// Without them the release build falls back to the debug key.
val keystoreFile: String? = System.getenv("KEYSTORE_FILE")

android {
    namespace = "com.andrejristic.androidide"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.andrejristic.androidide"
        minSdk = 30
        targetSdk = 35
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = "0.1.0"

        ndk {
            // llama.cpp Android release is arm64 only
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        create("release") {
            if (keystoreFile != null) {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystoreFile != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        buildConfig = true
    }

    packaging {
        jniLibs {
            // Extract native libs to nativeLibraryDir on install, so
            // libllama_server.so can be executed as a process.
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
}
