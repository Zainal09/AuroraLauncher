plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "id.aurora.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.aurora.launcher"
        minSdk = 29
        targetSdk = 35
        // Naik otomatis di CI (-PbuildNumber=...) supaya APK baru selalu dianggap pembaruan.
        versionCode = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 3
        versionName = "0.10.0"
    }

    // Kunci tetap dari GitHub Secrets (lihat README). Tanpa kunci itu, jatuh ke kunci debug.
    val keystorePath = System.getenv("AURORA_KEYSTORE")
    signingConfigs {
        if (keystorePath != null && file(keystorePath).exists()) {
            create("aurora") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("AURORA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("AURORA_KEY_ALIAS")
                keyPassword = System.getenv("AURORA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("aurora") ?: signingConfigs.getByName("debug")
        }
        debug {
            signingConfigs.findByName("aurora")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    testImplementation("junit:junit:4.13.2")
    testImplementation(kotlin("test"))
}
