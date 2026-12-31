plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.localwave.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.localwave.player"
        minSdk = 26
        targetSdk = 35
        versionCode = 70
        versionName = "2.0.24"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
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
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Playback: ExoPlayer + MediaSession (background, notification, headset/Bluetooth)
    implementation("androidx.media3:media3-exoplayer:1.9.4")
    implementation("androidx.media3:media3-session:1.9.4")
    implementation("androidx.media3:media3-ui:1.9.4")

    // Playlists / favourites / play stats use plain SQLite (see AppDatabase.kt),
    // and album art is decoded directly — no extra dependencies needed.

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Pinned past GHSA-xxph-c9ww-hj94 (Guava deserialization memory
    // exhaustion, fixed in 33.7.2-android). The app never deserializes
    // Java objects, so it was not exploitable here, but there is no
    // reason to ship a known-vulnerable transitive library.
    implementation("com.google.guava:guava:33.7.2-android")

    testImplementation("junit:junit:4.13.2")
}
