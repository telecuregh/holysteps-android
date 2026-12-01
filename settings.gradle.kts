pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Only LiveKit's audio-routing library comes from JitPack; nothing else may be resolved there.
        maven("https://jitpack.io") { content { includeGroup("com.github.davidliu") } }
    }
}
rootProject.name = "HolySteps"
include(":app")
// HolySteps for Wear OS (complication, tile, prayer nudges).
include(":wear")
