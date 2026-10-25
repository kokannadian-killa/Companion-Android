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

rootProject.name = "Companion"

include(":app")        // shell / UI (single activity, Compose)
include(":core")       // shared interfaces: tool contract, LLM, voice, licensing, avatar state (pure Kotlin)
include(":actions")    // on-device actions: reminders, alarms, timers, calendar, notes, app launch
include(":chat")       // persona + chat engine, LLM backends
include(":voice")      // TTS / STT implementations
include(":avatar")     // animated SFW avatar rendering (Compose)
include(":licensing")  // purchase / licence check
