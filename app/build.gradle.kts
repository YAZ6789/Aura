import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

// Your own values come from local.properties, which git leaves alone. local.properties.example says what can be in it.
val own = Properties().apply { providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.orNull?.let { load(it.reader()) } }
fun own(name: String) = own.getProperty(name).orEmpty().trim()

android {
    namespace = "com.aura.foldmusic"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aura.foldmusic"
        minSdk = 33
        targetSdk = 36
        versionCode = 20
        versionName = "4.0 beta 6"

        // Your Client ID saves you the setup in your own build. One for other people is built with -Pshared, without it.
        val clientId = if (providers.gradleProperty("shared").isPresent) "" else own("spotify.clientId")
        require(clientId.isEmpty() || clientId.matches(Regex("[0-9a-fA-F]{32}"))) { "spotify.clientId in local.properties should be 32 letters and numbers" }
        resValue("string", "spotify_client_id", clientId)

        // Every phone Aura is for has a processor of this kind
        ndk { abiFilters += "arm64-v8a" }
    }

    // The release key lives outside this folder. Without one, the debug key of this computer signs.
    if (own("release.keystore").isNotEmpty()) signingConfigs.create("release") {
        storeFile = file(own("release.keystore"))
        storePassword = own("release.storePassword")
        keyAlias = own("release.keyAlias")
        keyPassword = own("release.keyPassword").ifEmpty { own("release.storePassword") }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    lint { checkReleaseBuilds = false }
    // Aura speaks English, so the libraries need no other language either
    androidResources { localeFilters += "en" }
    buildFeatures {
        compose = true
        aidl = false
        buildConfig = false
        resValues = true
        shaders = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Only for Kotlin's reflection and for debuggers, which Aura has no use for
            excludes += listOf("**/*.kotlin_builtins", "DebugProbesKt.bin", "kotlin-tooling-metadata.json", "META-INF/*.version")
        }
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Compose UI & Material 3
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)

    // Samsung Galaxy Z Fold 8 FoldingFeature / Hinge / Adaptive Window Support
    implementation(libs.androidx.window)

    // Coroutines & JSON Serialization (offline-cached versions)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation("androidx.navigationevent:navigationevent:1.0.2")
    implementation("androidx.navigationevent:navigationevent-compose:1.0.2")

    // Spotify's App Remote, from github.com/spotify/android-sdk (Apache 2.0). It isn't on Maven, and it needs Gson.
    implementation(files("libs/spotify-app-remote-release-0.8.0.aar"))
    implementation(libs.gson)

    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
}
