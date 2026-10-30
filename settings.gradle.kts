pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    // Google's OSS licenses plugin is published to Google Maven without a plugin marker, so map its id to the module
    // (as https://developers.google.com/android/guides/opensource shows). Build-time only; it adds no app dependency.
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.google.android.gms.oss-licenses-plugin") {
                useModule("com.google.android.gms:oss-licenses-plugin:${requested.version}")
            }
        }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // sherpa-onnx (Apache-2.0) publishes its Android AAR only as a GitHub release asset. This repo serves that one
        // module and nothing else; :voice pins the AAR's SHA-256 (see voice/build.gradle.kts).
        exclusiveContent {
            forRepository {
                ivy("https://github.com/k2-fsa/sherpa-onnx/releases/download/") {
                    name = "sherpaOnnxReleases"
                    patternLayout { artifact("v[revision]/[artifact]-[revision].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeModule("com.k2fsa.sherpa.onnx", "sherpa-onnx-static-link-onnxruntime") }
        }
    }
}

rootProject.name = "Companion"

include(":app") // shell / UI (single activity, Compose)
include(":core") // shared interfaces: tool contract, LLM, voice, licensing, avatar state (pure Kotlin)
include(":actions") // on-device actions: reminders, alarms, timers, calendar, notes, app launch
include(":chat") // persona + chat engine, LLM backends
include(":voice") // TTS / STT implementations
include(":avatar") // animated SFW avatar rendering (Compose)
include(":licensing") // purchase / licence check
include(":licensing-play") // Play Billing adapter (play release builds with -PplayBilling=true only)
