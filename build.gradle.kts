plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.spotless)
}

// ---- Android Lint: one shared policy for every Android module (app + libraries) ----
// Each module keeps its own <module>/lint-baseline.xml. The baseline may only SHRINK (see docs/CONTRIBUTING.md).
// Promoted to error: the checks the reminder/alarm/calendar/open_app work is most likely to trip.
val companionLintErrors =
    listOf(
        "MissingPermission",
        "ScheduleExactAlarm",
        "ExactAlarm",
        "NotificationPermission",
        "UnspecifiedRegisterReceiverFlag",
        "ExportedReceiver",
        "ExportedService",
        "UnsafeImplicitIntentLaunch",
        "QueryAllPackagesPermission",
        "InlinedApi",
        "NewApi",
    )

fun com.android.build.api.dsl.Lint.companionDefaults(project: Project) {
    abortOnError = true
    warningsAsErrors = false
    checkReleaseBuilds = true
    baseline = project.file("lint-baseline.xml")
    // Library modules have no targetSdk, so lint would assume minSdk (26) and silently skip the Android 12+/13+
    // checks (ScheduleExactAlarm, NotificationPermission, ...). Lint them against the app's targetSdk.
    targetSdk = 36
    error += companionLintErrors
    // "Newer version available" checks query the network, so results change from day to day and churn the baseline.
    // Dependency bumps are the lead's call and get their own PRs.
    disable += listOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable")
}

subprojects {
    plugins.withId("com.android.application") {
        extensions.configure<com.android.build.api.dsl.ApplicationExtension> { lint { companionDefaults(project) } }
    }
    plugins.withId("com.android.library") {
        extensions.configure<com.android.build.api.dsl.LibraryExtension> { lint { companionDefaults(project) } }
    }
}

// ---- Kotlin style: Spotless + ktlint (rules tuned in .editorconfig) ----
// Spotless formats only Kotlin (*.kt) and Gradle Kotlin DSL (*.gradle.kts) in every module. Never touched:
// C++/JNI (src/main/cpp/**, *.cpp, *.h, CMakeLists.txt), vendored/third-party code, and build outputs
// (including CMake's .cxx and externalNativeBuild dirs).
val spotlessExcludes =
    listOf(
        "**/build/**",
        ".verify-build/**",
        ".verify-native-build/**",
        "**/_deps/**", // CMake FetchContent sources (llama.cpp)
        "**/.gradle/**",
        "build-*/**",
        "**/.cxx/**",
        "**/externalNativeBuild/**",
        "**/src/main/cpp/**",
        "**/*.cpp",
        "**/*.h",
        "**/*.hpp",
        "**/CMakeLists.txt",
        "**/third_party/**",
        "**/third-party/**",
        "**/vendor/**",
        "**/vendored/**",
    )

spotless {
    kotlin {
        target("**/*.kt")
        targetExclude(spotlessExcludes)
        ktlint(libs.versions.ktlint.get())
        // Long literals that ktlint cannot wrap and that must not be split by hand (safety regexes, a pinned model
        // URL, a regex alternation const, user-facing copy, test fixtures). Only max-line-length is relaxed, only
        // for these files; every other rule still applies. Owners can wrap them later and drop the entry.
        listOf(
            "app/src/main/kotlin/com/kokannadian/companion/app/onboarding/OnboardingContent.kt",
            "chat/src/main/kotlin/com/kokannadian/companion/chat/intent/TimeExpressions.kt",
            "chat/src/main/kotlin/com/kokannadian/companion/chat/llm/ModelCatalog.kt",
            "chat/src/main/kotlin/com/kokannadian/companion/chat/safety/KeywordReplySafety.kt",
            "chat/src/main/kotlin/com/kokannadian/companion/chat/safety/CrisisDetector.kt",
            "chat/src/test/kotlin/com/kokannadian/companion/chat/compliance/StoreComplianceTest.kt",
            "chat/src/test/kotlin/com/kokannadian/companion/chat/ChatControllerTest.kt",
            "chat/src/test/kotlin/com/kokannadian/companion/chat/persona/PersonaLinesSafetyTest.kt",
        ).forEach { file ->
            suppressLintsFor {
                step = "ktlint"
                shortCode = "standard:max-line-length"
                path = file
            }
        }
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        // chat/build.gradle.kts holds the llama.cpp native build config (Persona & Chat); QA does not reformat it.
        targetExclude(spotlessExcludes + "chat/build.gradle.kts")
        ktlint(libs.versions.ktlint.get())
    }
}

// Optional: put all build output outside the source tree (shared box etiquette).
//   COMPANION_BUILD_DIR=/workspace/companion/build-<name> ./gradlew --max-workers=2 assembleDebug
System.getenv("COMPANION_BUILD_DIR")?.takeIf { it.isNotBlank() }?.let { root ->
    allprojects {
        layout.buildDirectory.set(file("$root/${if (this == rootProject) "_root" else name}"))
    }
}
