import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// HolySteps for Wear OS: a watch-face complication and a tile. It follows the phone's Faith in Fitness setting through
// the Data Layer: prayers, verses and prayer nudges only when the phone says Full; otherwise (and until it hears from the
// phone) four neutral daily moves. Works standalone, and shares the phone app's package name, as Play requires.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Paired apps use the same signing identity for the Wear data layer.
val phoneProperties = Properties().apply {
    val source = rootProject.file("local.properties")
    if (source.isFile) source.inputStream().use { load(it) }
}
fun signingValue(name: String): String? =
    phoneProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: System.getenv(name)?.takeIf { it.isNotBlank() }

android {
    // Encrypted SharedPreferences core, shared with the phone app (app/src/sealedcore).
    sourceSets["main"].kotlin.srcDir("../app/src/sealedcore/kotlin")
    namespace = "com.holysteps.app.wear"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.holysteps.app"
        minSdk = 30
        targetSdk = 34
        versionCode = 2
        versionName = "1.1.0"
    }
    signingConfigs {
        create("phoneRelease") {
            val path = rootProject.file("app").resolve(signingValue("HOLYSTEPS_STORE_FILE") ?: "holysteps-release.jks")
            storeFile = path
            storePassword = signingValue("HOLYSTEPS_STORE_PASSWORD")
            keyAlias = signingValue("HOLYSTEPS_KEY_ALIAS") ?: "holysteps"
            keyPassword = signingValue("HOLYSTEPS_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("phoneRelease")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.wear.compose:compose-material:1.4.0")
    implementation("androidx.wear.compose:compose-foundation:1.4.0")
    implementation("androidx.wear.watchface:watchface-complications-data-source-ktx:1.2.1")
    implementation("androidx.wear.tiles:tiles:1.4.1")
    implementation("androidx.wear.protolayout:protolayout:1.2.1")
    implementation("androidx.wear.protolayout:protolayout-material:1.2.1")
    // Heart rate during a breathing session only (BreatheActivity); read for the session, never stored or sent.
    implementation("androidx.health:health-services-client:1.0.0")
    implementation("androidx.concurrent:concurrent-futures-ktx:1.2.0")
    implementation("com.google.guava:guava:33.3.1-android")
    // Hears the phone's Faith in Fitness level and language (PhoneSettingsService).
    implementation("com.google.android.gms:play-services-wearable:19.0.0")

    testImplementation("junit:junit:4.13.2")
}
