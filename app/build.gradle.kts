plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

val storeFileEnv = System.getenv("MOODMARK_STORE_FILE")
val storePasswordEnv = System.getenv("MOODMARK_STORE_PASSWORD")
val keyAliasEnv = System.getenv("MOODMARK_KEY_ALIAS")
val keyPasswordEnv = System.getenv("MOODMARK_KEY_PASSWORD")

val hasReleaseSigning = !storeFileEnv.isNullOrEmpty() &&
        !storePasswordEnv.isNullOrEmpty() &&
        !keyAliasEnv.isNullOrEmpty() &&
        !keyPasswordEnv.isNullOrEmpty()

val isReleaseBuild = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
if (isReleaseBuild && !hasReleaseSigning) {
    throw GradleException("ERROR: Cannot build production release APK/AAB without valid release signing credentials. Environment variables MOODMARK_STORE_FILE, MOODMARK_STORE_PASSWORD, MOODMARK_KEY_ALIAS, and MOODMARK_KEY_PASSWORD must be configured.")
}

android {
    namespace = "com.abhaykrishna.moodmark"

    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.abhaykrishna.moodmark"
        minSdk = 26
        targetSdk = 37

        versionCode = 2
        versionName = "1.0.1"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = file(storeFileEnv)
                storePassword = storePasswordEnv
                keyAlias = keyAliasEnv
                keyPassword = keyPasswordEnv
            }
        }
    }

    buildTypes {
        debug {
            // Restored to original production package ID com.abhaykrishna.moodmark
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {

    implementation("androidx.media3:media3-session:1.11.1")
    implementation("androidx.core:core-splashscreen:1.0.1")

    // Media3 ExoPlayer - Audio playback
    implementation("androidx.media3:media3-exoplayer:1.11.1")

    // Jetpack Compose version management
    implementation(
        platform("androidx.compose:compose-bom:2026.12.00")
    )

    // Compose UI
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")

    // Material Design 3
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Material Components and AppCompat for Android XML themes
    implementation(libs.material)
    implementation(libs.appcompat)

    // Android Activity integration
    implementation("androidx.activity:activity-compose:1.13.0")

    // Preview and debugging
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Unit testing
    testImplementation(libs.junit)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.0")

    // Android testing
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)

    // Room Database - Local persistent storage
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")

// Room compiler using KSP
    ksp("androidx.room:room-compiler:2.8.4")
}
