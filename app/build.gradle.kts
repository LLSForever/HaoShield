plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.hilt)
}

// Set by GitHub Actions on every run; absent for local builds.
val ciRunNumber: Int? = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()

android {
    namespace = "com.haoshield"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.haoshield"
        minSdk = 26
        targetSdk = 35
        // CI stamps each build with its run number so Android sees successive builds as
        // upgrades and the installed version says which build it came from. Local builds
        // stay at 1 / 1.0.0.
        versionCode = ciRunNumber ?: 1
        versionName = ciRunNumber?.let { "1.0.0-build.$it" } ?: "1.0.0"
        // Only CI's numbered builds look for newer test builds: a computer-made build is always
        // version 1 and would see every published build as an update.
        buildConfigField("boolean", "TEST_BUILD_UPDATES", (ciRunNumber != null).toString())
    }

    // CI signs every test build with one shared key (the DEBUG_KEYSTORE_BASE64 secret, restored to
    // the path in DEBUG_KEYSTORE_PATH), named here outright rather than left to wherever the build
    // tools look for a debug key: a new key per build means no build can update over the last.
    // Without the variable, local builds keep the computer's own debug key.
    signingConfigs {
        getByName("debug") {
            System.getenv("DEBUG_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }?.let { path ->
                storeFile = file(path)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
        buildConfig = true
    }

    // PDFBox and FontBox both ship these notices. They are not code.
    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
            )
        }
    }
}

dependencies {
    implementation(project(":shared:domain"))
    implementation(project(":shared:data"))
    // The phone's PDF reader. The desktop PDFBox used by the tests refers to java.awt
    // and stops the app when a Hong Yin PDF is opened.
    implementation(libs.pdfbox.android)
    implementation(project(":shared:ui"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.mlkit.vision)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.zxing.core)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.datasource)
    implementation(libs.androidx.media3.database)
    kapt(libs.hilt.compiler)
    kapt(libs.androidx.room.compiler)

    // Plain JVM unit tests. The session rules depend only on interfaces, so they need no
    // emulator, no Robolectric, and no Android framework at all.
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}