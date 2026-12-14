plugins {
    id("com.android.application") version "8.7.3" apply false
    // Bumped from 2.0.21: Firebase Auth 24.2.0 (from BoM 34.17.0) ships Kotlin
    // module metadata newer than a 2.0.x compiler can read. 2.4.20 is current
    // stable and reads it fine; AGP 8.7.3 has no Kotlin version ceiling.
    id("org.jetbrains.kotlin.android") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    // Reads app/google-services.json and wires the Firebase project config
    // (Firestore + Auth) into the app module. Firebase Spark plan — no billing.
    id("com.google.gms.google-services") version "4.5.0" apply false
    // Crashlytics — free on Spark plan, no billing. Uploads crash reports +
    // the R8 mapping file at build time so a real device crash (like the
    // launch crash we can't reproduce with adb) shows up with a real stack
    // trace in the Firebase console instead of needing a connected debugger.
    id("com.google.firebase.crashlytics") version "3.0.7" apply false
}

// Production localization is a release property, not a best-effort UI check. The
// repository-level audit covers Android, Wear, web/legal, email, store metadata,
// audio and reviewed safety/health content. Every Gradle `check` runs it so a
// locale cannot be advertised while silently falling back to English.
val checkProductionLocalization by tasks.registering(Exec::class) {
    workingDir(rootProject.projectDir)
    commandLine("python3", "scripts/check-localization.py")
}

val checkLocalizationReferences by tasks.registering(Exec::class) {
    workingDir(rootProject.projectDir)
    commandLine("python3", "scripts/check-localization-references.py")
}

subprojects {
    tasks.matching { it.name == "check" }.configureEach {
        dependsOn(rootProject.tasks.named("checkProductionLocalization"), rootProject.tasks.named("checkLocalizationReferences"))
    }
}
