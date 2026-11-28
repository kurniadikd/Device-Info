
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        // Prerilis: Kotlin EAP (Kotlin 2.5.0-RC) & AndroidX alpha/beta
        maven("https://maven.pkg.jetbrains.space/public/p/kotlinx/eap")
        maven("https://androidx.dev/snapshots")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
        // Prerilis AndroidX
        maven("https://androidx.dev/snapshots")
    }
}

rootProject.name = "ApkScaffold"
include(":app")
