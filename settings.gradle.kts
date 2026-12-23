pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Companion-Android-actions"

// TEMPORARY STUB: ":core" here is a local stand-in for the lead's real :core module.
// Drop core/ and this include when rebasing onto the real scaffold.
include(":core")
include(":actions")
