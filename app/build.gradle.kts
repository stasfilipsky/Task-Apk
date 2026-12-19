plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ciVersionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
val ciKeystorePath = System.getenv("KEYSTORE_PATH")
val hasCiKeystore = !ciKeystorePath.isNullOrBlank() && file(ciKeystorePath).exists()

android {
    namespace = "com.tasktracker.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.tasktracker.app"
        minSdk = 26
        targetSdk = 34
        versionCode = ciVersionCode
        versionName = "1.2.$ciVersionCode"
    }

    signingConfigs {
        if (hasCiKeystore) {
            create("fixed") {
                storeFile = file(ciKeystorePath!!)
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: ""
                keyPassword = System.getenv("KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (hasCiKeystore) {
                signingConfig = signingConfigs.getByName("fixed")
            }
        }
        getByName("release") {
            isMinifyEnabled = false
            if (hasCiKeystore) {
                signingConfig = signingConfigs.getByName("fixed")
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
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.6.0")
}
