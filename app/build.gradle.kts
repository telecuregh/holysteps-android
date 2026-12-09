import java.util.Properties
import java.security.KeyStore
import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

// Load local.properties for secrets
val localProps = Properties().also { props ->
    val f = rootProject.file("local.properties")
    if (f.exists()) props.load(f.inputStream())
}

/** Signing secrets: local.properties first, then the environment. Never written in this file. */
fun signingSecret(name: String): String? =
    localProps.getProperty(name)?.takeIf { it.isNotBlank() } ?: System.getenv(name)?.takeIf { it.isNotBlank() }
val releaseStoreFile: String = signingSecret("HOLYSTEPS_STORE_FILE") ?: "holysteps-release.jks"

// The release signing certificate's SHA-256, read from the keystore at build time (only the public certificate;
// nothing secret goes into the app). The app checks it is signed with this certificate (see AppIntegrity).
fun releaseCertSha256(): String = try {
    val f = file(releaseStoreFile)
    val pw = signingSecret("HOLYSTEPS_STORE_PASSWORD")
    if (!f.exists() || pw == null) "" else {
        fun load(type: String): KeyStore = KeyStore.getInstance(type).also { k -> f.inputStream().use { k.load(it, pw.toCharArray()) } }
        val ks = try { load("PKCS12") } catch (_: Exception) { load("JKS") }
        val cert = ks.getCertificate("holysteps") ?: error("no certificate")
        MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02X".format(it) }
    }
} catch (_: Exception) { "" }

android {
    namespace = "com.holysteps.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.holysteps.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 407
        versionName = "1.4.389"
        // Self-update (the app downloading and installing its own new version) is for the build distributed from
        // holysteps.org. The Google Play build turns it off — see the "play" build type below.
        buildConfigField("boolean", "SELF_UPDATE", "true")
        buildConfigField("boolean", "SITE_BLOCKING", "true")
        // Which store this build is for: "web" (holysteps.org), "play" (Google Play) or "galaxy" (Samsung
        // Galaxy Store). Plans are always bought on the website; Play's build links there through Play's US program.
        buildConfigField("String", "STORE", "\"web\"")
        // The app's proprietor. Baked into every build and shown in Profile → Legal. The release APK is signed, so
        // editing this value in a repackaged copy breaks the signature check (AppIntegrity), and AppIntegrity also
        // checks the name directly, so a cracker who disables the signature check still trips the ownership check.
        buildConfigField("String", "OWNER", "\"Samuel Amoah Danquah\"")
        buildConfigField("String", "OWNER_TAG", "\"SAD-HS\"")
        // Signing certificates the app accepts. Google Play re-signs apps: put Play's "App signing key certificate"
        // SHA-256 (Play Console → Test and release → App integrity) in local.properties as PLAY_SIGNING_SHA256.
        buildConfigField("String", "SIGNING_SHA256", "\"${releaseCertSha256()}\"")
        buildConfigField("String", "PLAY_SIGNING_SHA256", "\"${localProps.getProperty("PLAY_SIGNING_SHA256", "").filter { it.isLetterOrDigit() || it == ':' || it == ',' }}\"")

        // ── AI backend secrets injected from local.properties ─────────────────
        // Gemini (primary) — OpenAI-compatible endpoint
        buildConfigField("String", "GEMINI_API_KEY", "\"\"")   // never in a release: the AI keys live on the server
        buildConfigField("String", "GEMINI_BASE_URL", "\"${localProps.getProperty("GEMINI_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai/")}\"")
        buildConfigField("String", "AI_MODEL",        "\"${localProps.getProperty("AI_MODEL",        "gemini-3.1-flash-lite")}\"")
        // Groq fallback keys
        buildConfigField("String", "GROQ_KEY_1", "\"\"")   // never in a release: the AI keys live on the server
        buildConfigField("String", "GROQ_KEY_2", "\"\"")   // never in a release: the AI keys live on the server
        buildConfigField("String", "GROQ_KEY_3", "\"\"")   // never in a release: the AI keys live on the server
    }

    signingConfigs {
        // The release key's passwords live in local.properties (never committed) or the environment, not in this file:
        //   HOLYSTEPS_STORE_FILE=/home/you/secure-vault/holysteps-release.jks   (optional; defaults to app/holysteps-release.jks)
        //   HOLYSTEPS_STORE_PASSWORD=…
        //   HOLYSTEPS_KEY_PASSWORD=…
        create("release") {
            storeFile = file(releaseStoreFile)
            storePassword = signingSecret("HOLYSTEPS_STORE_PASSWORD")
            keyAlias = signingSecret("HOLYSTEPS_KEY_ALIAS") ?: "holysteps"
            keyPassword = signingSecret("HOLYSTEPS_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
            // Phones are ARM. The x86 and x86_64 native libraries only serve emulators and make up most of the size gap
            // between the ~204 MB all-chips APK and the ~121 MB one. Debug keeps every chip, so emulators still run it.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
        // Google Play build — ./gradlew bundlePlay. The same app as release, minus self-update: Play does not allow an
        // app to install other APKs, so this variant drops the install permission (src/play/AndroidManifest.xml) and
        // turns SELF_UPDATE off. Updates for those installs come from Play.
        create("play") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "SELF_UPDATE", "false")
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            // Google Play restricts VpnService to apps whose core function is a VPN, so the site filter is left out.
            buildConfigField("boolean", "SITE_BLOCKING", "false")
            buildConfigField("String", "STORE", "\"play\"")
        }
        // Samsung Galaxy Store build — ./gradlew assembleGalaxy. Like the Play build (no self-update, no VPN), and its
        // plans link straight to the website: Galaxy Store allows other payment systems.
        create("galaxy") {
            initWith(getByName("play"))
            matchingFallbacks += listOf("release")
            buildConfigField("String", "STORE", "\"galaxy\"")
        }
        debug {
            applicationIdSuffix = ".debug"
            // Mirror all AI fields in debug so devs can test
            buildConfigField("String", "GEMINI_API_KEY",  "\"${localProps.getProperty("GEMINI_API_KEY",  "")}\"")
            buildConfigField("String", "GEMINI_BASE_URL", "\"${localProps.getProperty("GEMINI_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai/")}\"")
            buildConfigField("String", "AI_MODEL",        "\"${localProps.getProperty("AI_MODEL",        "gemini-3.1-flash-lite")}\"")
            buildConfigField("String", "GROQ_KEY_1", "\"${localProps.getProperty("GROQ_KEY_1", "")}\"")
            buildConfigField("String", "GROQ_KEY_2", "\"${localProps.getProperty("GROQ_KEY_2", "")}\"")
            buildConfigField("String", "GROQ_KEY_3", "\"${localProps.getProperty("GROQ_KEY_3", "")}\"")
        }
    }

    // The release build's "lint vital" pre-check re-parses every source file and was running the build out of
    // memory (and adds minutes). Full lint is run separately before each release instead (lintRelease).
    lint {
        checkReleaseBuilds = false
    }

    splits {
        abi {
            isEnable = false
            reset()
            isUniversalApk = true
        }
    }

    compileOptions {
        // java.time (used for dates and times across the app) only exists from Android 8; desugaring backports it
        // so Android 7 phones (minSdk 24) don't crash.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

// kotlinOptions{jvmTarget=...} is a hard error as of Kotlin 2.4.x's Gradle
// plugin — migrated to the compilerOptions DSL.
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    // Opens password-locked export zips (Clue sends one) on the phone, so the file never has to be unzipped elsewhere.
    implementation("net.lingala.zip4j:zip4j:2.11.5")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    // ProcessLifecycleOwner: the whole app coming to the front and going away (AppTelemetry). Already in the app at
    // runtime through emoji2, but not on the compile classpath.
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // Task<T>.await() bridge — used by FirebaseRepository/FirebaseAuthManager to
    // call Firestore/Auth's Task-based APIs as plain suspend functions.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("com.google.android.gms:play-services-location:21.0.1")
    // Wear OS Data Layer: tells the watch app the Faith in Fitness level and language (data/WearSync.kt).
    implementation("com.google.android.gms:play-services-wearable:19.0.0")
    // Block Store: keeps the backup recovery code on the phone and moves it to a new phone (the default, no server copy).
    implementation("com.google.android.gms:play-services-auth-blockstore:16.4.0")
    // Play Integrity API — enterprise-grade device attestation (LocationIntegrityChecker, Play build).
    // Token verification happens server-side; client requests the token and relays it via integrityListener.
    implementation("com.google.android.play:integrity:1.4.0")
    // Play's own in-app update screens, used by the Google Play build only (PlayUpdates.kt).
    implementation("com.google.android.play:app-update-ktx:2.1.0")
    // In-app review card after a good moment (ReviewPrompt), and the Play Install Referrer for attribution.
    implementation("com.google.android.play:review:2.0.2")
    implementation("com.android.installreferrer:installreferrer:2.2")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.android.billingclient:billing-ktx:8.3.0")
    // Custom Tabs: the US Play build opens the website checkout inside the app after Play's link-out notice.
    implementation("androidx.browser:browser:1.8.0")

    // Camera-based form coach — CameraX (preview + frame analysis) + ML Kit Pose
    // Detection (on-device only, no frame or video ever leaves the phone).
    // Pinned to the 1.4.x stable line: CameraX 1.5+/1.6+ require AGP 8.9.1+,
    // which this project isn't on yet (it compiles against API 36 since November 2026).
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")

    // Invite-code QR codes. Generation (zxing-core) is a pure encoder — no
    // camera, no permission, just text-in/bitmap-out. Scanning reuses the
    // CameraX stack already wired up above for Form Coach, feeding frames to
    // ML Kit's on-device barcode reader instead of pulling in a second,
    // separate camera library (e.g. zxing-android-embedded) for the same job.
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // Firebase — Leagues, Scripture Memory Duels, Family Faith Relay, Active
    // Partner Coaching, and Cycle Circles. BoM pins compatible versions for
    // every Firebase artifact below; Spark (free) plan — Firestore + Auth
    // only, no Cloud Storage, so no billing is required.
    // NOTE: as of BoM v34.0.0 (Jul 2025) the separate -ktx artifacts were
    // removed — Kotlin extensions now live in the main modules, so no -ktx
    // suffix is needed (or resolvable) here.
    implementation(platform("com.google.firebase:firebase-bom:34.17.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")
    // Walk Safety: push alerts from the circle (SOS, safe-walk timer). The server sends them; see HolyStepsMessagingService.
    implementation("com.google.firebase:firebase-messaging")
    // Crashlytics — free on Spark plan. Auto-initializes via its own
    // ContentProvider, so it's already installed and catching uncaught
    // exceptions before MainActivity/AppViewModel ever run — including a
    // crash this early in app startup.
    implementation("com.google.firebase:firebase-crashlytics")
    // Firebase App Check (monitor mode; not enforced yet): proves requests come from the real app on a real phone.
    // Play Integrity in store builds; the debug provider only in debug builds (loaded by name, see AppCheckSetup).
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")

    // Live Rooms: voice rooms inside the app's groups, through our own LiveKit server (open source, Apache-2.0).
    // Audio only; the screen-share service it ships with is removed in AndroidManifest.xml.
    implementation("io.livekit:livekit-android:2.30.0")

    // Rings and watches through Health Connect (read only). 1.1.0-beta01 is the newest release that builds with
    // this Android Gradle Plugin (8.7.3); the stable 1.1.0 needs AGP 8.9.
    implementation("androidx.health.connect:connect-client:1.1.0-beta01")
    // Firestore's gRPC transport pulls full Guava in only on the runtime
    // classpath; CameraX's public API (ProcessCameraProvider.getInstance())
    // exposes com.google.common.util.concurrent.ListenableFuture as part of
    // its own compile-time API surface. Without Guava declared directly here,
    // Gradle's listenablefuture-vs-guava conflict resolution substitutes the
    // CameraX-visible listenablefuture:1.0 with the empty placeholder artifact
    // on the *compile* classpath, leaving nothing to provide the class there
    // (" Cannot access class ListenableFuture "). Pulling the real jar in
    // directly as implementation fixes the compile classpath too.
    implementation("com.google.guava:guava:32.1.3-android")

    // JVM unit tests for the coach, trends, habit-circle and Sanctuary logic
    // (./gradlew testDebugUnitTest). org.json is the real implementation —
    // the Android stub jar's version throws in plain JVM tests.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// A release or Play build without the signing secrets would come out unsigned and without its certificate check;
// stop with a clear message instead.
tasks.matching { it.name.matches(Regex("^(assemble|bundle|package)(Release|Play|Galaxy)$")) }.configureEach {
    doFirst {
        if (signingSecret("HOLYSTEPS_STORE_PASSWORD") == null || signingSecret("HOLYSTEPS_KEY_PASSWORD") == null) {
            throw GradleException("Add HOLYSTEPS_STORE_PASSWORD and HOLYSTEPS_KEY_PASSWORD to local.properties (see signingConfigs in app/build.gradle.kts).")
        }
    }
    // No release reaches a phone without the unit tests passing. Among those tests are the policy guards the app's
    // promises rest on: NoPhoneVoiceTest fails the build if android.speech.tts reappears, NoHotlineNumbersTest and
    // BannedTermsTest fail it if a hotline or emergency number returns, and FaithInFitnessOffTest fails it if faith
    // content leaks into Fitness. Override for a genuine emergency build with -PskipTests.
    if (!project.hasProperty("skipTests")) {
        dependsOn("testDebugUnitTest")
    }
}
