# ── HolySteps ProGuard / R8 rules ──────────────────────────────────────────
# DO NOT add "-keep class com.holysteps.app.** { *; }" — that defeats all obfuscation.

-dontwarn kotlinx.**
-keep class kotlinx.coroutines.** { *; }

# DataStore requires preference key names to survive obfuscation
-keep class androidx.datastore.** { *; }
-keep class com.holysteps.app.data.PrefKeys { *; }

# Jetpack Compose
-keep class androidx.compose.** { *; }
-keepclassmembers class * { @androidx.compose.runtime.Composable *; }

# ViewModels need their constructors for AndroidViewModelFactory
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }
-keep class * extends android.app.Application { <init>(); }

# Enums need values()/valueOf() for Kotlin reflection and when-expressions
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ── Firestore model classes ─────────────────────────────────────────────────
# Firestore maps these data classes reflectively: property names ARE the
# database field names. Without these rules R8 renames/strips their getters,
# fields and no-arg constructors in release builds, so every write serializes
# to an empty map (which security rules then reject) and every read comes back
# as a default object. Every Firestore model in this app is named *Doc.
-keep,allowobfuscation class com.holysteps.app.data.**Doc
-keepclassmembers class com.holysteps.app.data.**Doc {
    <init>();
    <init>(...);
    <fields>;
    public <methods>;
}
# Classes stored INSIDE a Firestore document (not ending in "Doc") need the same protection, or R8 strips their
# no-arg constructor and fields and the whole parent document fails to load (a church with a challenge vanished).
# Add any new nested Firestore class here.
-keep,allowobfuscation class com.holysteps.app.data.ChurchChallenge
-keep,allowobfuscation class com.holysteps.app.data.ChurchCenter
-keepclassmembers class com.holysteps.app.data.ChurchChallenge, com.holysteps.app.data.ChurchCenter {
    <init>();
    <init>(...);
    <fields>;
    public <methods>;
}
-keepattributes Signature,InnerClasses,EnclosingMethod

# Keep entry points
-keep class com.holysteps.app.MainActivity { *; }
-keep class com.holysteps.app.HolyStepsApp { *; }

# Strip all debug/verbose logging from release builds
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
}

-keepattributes *Annotation*

# Firebase Crashlytics (CrashlyticsController) references newer Android
# platform profiling classes (android.os.ProfilingTrigger) that don't exist
# in this project's compileSdk android.jar. Crashlytics only touches them
# via a Build.VERSION.SDK_INT-gated reflective path on newer OS versions,
# so they're safe for R8 to leave unresolved — without this, R8 full mode
# hard-fails the build with "Missing classes detected" instead of just warning.
-dontwarn android.os.ProfilingTrigger
-dontwarn android.os.ProfilingTrigger$Builder

# ── Reverse-engineering hardening ────────────────────────────────────────────
# Flatten every app class into the root package. A decompiler then sees one
# giant unnamed package instead of com/holysteps/app/data, ui, security…, so
# the structure that makes code readable is gone. Kept classes above (Compose,
# DataStore, *Doc, entry points) are exempt and still resolve.
-repackageclasses ''

# Let R8 widen access (private→public) so it can merge and inline more
# aggressively across classes. Harder to follow, smaller code.
-allowaccessmodification

# Don't leak original .kt file names in what little metadata survives. Any
# retained SourceFile attribute is rewritten to a single meaningless token.
# (LineNumberTable is already stripped, so Crashlytics crash reports won't be
#  deobfuscated — deliberate: readable stack traces help an attacker too. If
#  you later want mapped crashes, add -keepattributes LineNumberTable and keep
#  the R8 mapping.txt per release.)
-renamesourcefileattribute X

# Strip Kotlin intrinsics' parameter-name / null-check messages, which quote
# original class and method names in plaintext inside the dex.
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    static void checkNotNull(...);
    static void checkNotNullParameter(...);
    static void checkNotNullExpressionValue(...);
    static void checkExpressionValueIsNotNull(...);
    static void checkParameterIsNotNull(...);
    static void throwUninitializedPropertyAccessException(...);
}

# Strip any stray println/print left in the code from release dex.
-assumenosideeffects class java.io.PrintStream {
    public void println(%);
    public void println(**);
    public void print(%);
    public void print(**);
}
