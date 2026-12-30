import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
// strongSwan profile the VPN switch controls: vpn.profile=<profile ID> in local.properties
val vpnProfile: String = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}.getProperty("vpn.profile", "")

android {
    namespace = "app.pocket"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.pocket"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "1.2"
        resValue("string", "vpn_profile", vpnProfile)
    }
    buildTypes {
        // Debug-signed release build: optimized, no debugger overhead.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true   // NewPipeExtractor uses newer Java APIs
    }
}
dependencies {
    // music: YouTube playlists/streams (NewPipeExtractor) + the player (Media3 ExoPlayer)
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.2")
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    implementation("androidx.media3:media3-session:1.11.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
