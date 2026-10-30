plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// ---- Build info (configuration-cache friendly: providers.exec results are CC inputs) ----
// Base version lives ONLY here. versionName becomes "<base>+<sha>", e.g. 0.0.1+abc1234.
val baseVersionName = "0.0.1"

/** Runs git with TZ=UTC; returns trimmed stdout, or null if git is missing or fails (e.g. no .git in a source tarball). */
fun gitOutput(vararg args: String): String? =
    runCatching {
        val result =
            providers.exec {
                commandLine("git", *args)
                workingDir = rootDir
                environment("TZ", "UTC")
                isIgnoreExitValue = true
            }
        if (result.result.get().exitValue != 0) {
            null
        } else {
            result.standardOutput.asText
                .get()
                .trim()
                .ifEmpty { null }
        }
    }.getOrNull()

// "-dirty" is cheap (tracked files only, no untracked scan) and flags builds that don't match the commit.
val gitSha: String =
    gitOutput("rev-parse", "--short=7", "HEAD")
        ?.let { sha -> if (gitOutput("status", "--porcelain", "--untracked-files=no") != null) "$sha-dirty" else sha }
        ?: "nogit"

// BUILD_TIME = the HEAD *commit* time in UTC, not wall-clock time, so rebuilding the same commit gives the
// same BuildConfig (reproducible-ish, cache friendly). A -dirty build still shows its base commit's time.
val buildTime: String =
    gitOutput("log", "-1", "--format=%cd", "--date=format-local:%Y-%m-%dT%H:%M:%SZ")
        ?: "1970-01-01T00:00:00Z"

// ---- Licensing flags (docs/PLAY_SUBMISSION.md §6) ----
// Release enforces the trial/paywall by default; debug never does. Overrides (Gradle properties):
//   -PforceUnlocked=true    release build that is always unlocked (closed-test APKs for testers)
//   -PenforceLicensing=true debug build with the trial + paywall on (exercises FakeBillingGateway)
val forceUnlocked: Boolean = providers.gradleProperty("forceUnlocked").orNull.toBoolean()
val enforceLicensingInDebug: Boolean = providers.gradleProperty("enforceLicensing").orNull.toBoolean()

// ---- Privacy policy link (docs/PRIVACY.md Part B) ----
// Empty by default, so Settings hides the "Privacy policy" row. Set it with -PprivacyPolicyUrl=https://…
// The app only opens https URLs (PrivacyLink.validUrl); anything else is ignored at runtime.
val privacyPolicyUrl: String =
    providers
        .gradleProperty("privacyPolicyUrl")
        .orNull
        ?.trim()
        .orEmpty()
val privacyPolicyUrlLiteral: String = "\"" + privacyPolicyUrl.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

// Guard: an always-unlocked build must never become a Play upload. App bundles (bundle*Release) refuse
// -PforceUnlocked=true; tester APKs (assembleRelease) stay allowed. Checked twice: the requested task names at
// configuration time (fails fast, before any work), and a doFirst on every bundle*Release task (catches abbreviations
// and dependent tasks). Both only capture local values, so they stay configuration-cache friendly.
if (forceUnlocked) {
    val bundleRelease = Regex("bundle.*Release")
    val refusal =
        "Refusing to build an app bundle with -PforceUnlocked=true: it would be an always-unlocked build. " +
            "App bundles are for Play uploads, so build them without the flag. " +
            "For tester APKs use assembleRelease -PforceUnlocked=true (docs/PLAY_SUBMISSION.md §6)."
    gradle.startParameter.taskNames
        .map { it.substringAfterLast(':') }
        .firstOrNull { bundleRelease.matches(it) }
        ?.let { throw GradleException("$it: $refusal") }
    tasks.matching { bundleRelease.matches(it.name) }.configureEach {
        doFirst { throw GradleException(refusal) }
    }
}

android {
    // Robolectric tests (permissions requester) read the merged manifest and resources.
    testOptions.unitTests.isIncludeAndroidResources = true

    // PLACEHOLDER package id / namespace: final applicationId is TBD by Ko before store submission.
    namespace = "com.kokannadian.companion"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kokannadian.companion" // PLACEHOLDER
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "$baseVersionName+$gitSha"
        buildConfigField("String", "GIT_SHA", "\"$gitSha\"")
        buildConfigField("String", "BUILD_TIME", "\"$buildTime\"")
        buildConfigField("String", "PRIVACY_POLICY_URL", privacyPolicyUrlLiteral)
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "LICENSING_ENFORCED", "$enforceLicensingInDebug")
            buildConfigField("boolean", "FORCE_UNLOCKED", "false")
        }
        release {
            buildConfigField("boolean", "LICENSING_ENFORCED", "${!forceUnlocked}")
            buildConfigField("boolean", "FORCE_UNLOCKED", "$forceUnlocked")
            isMinifyEnabled = false
            // No signingConfig here on purpose: release keystores are NEVER committed.
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    // ---- Distribution flavors (docs/CONTRIBUTING.md "Flavors") ----
    // play (default): the Google Play build. direct: sideloaded test APKs / other stores. Both ship the opt-in
    // floating overlay today (OVERLAY_ENABLED); set it to false in a flavor to hide the toggle there. The service and
    // its permissions live in the main manifest, so compiling the overlay out of a flavor also needs a
    // `tools:node="remove"` manifest overlay in src/<flavor>/ (not needed while both are true).
    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            dimension = "distribution"
            isDefault = true
            buildConfigField("boolean", "OVERLAY_ENABLED", "true")
        }
        create("direct") {
            dimension = "distribution"
            buildConfigField("boolean", "OVERLAY_ENABLED", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin { jvmToolchain(17) }

// Unit tests run once, on the play flavor: the flavors differ only in BuildConfig today, so running the same app tests
// for direct too would only double `./gradlew test` (and verify.sh) time. direct still compiles in assembleDebug.
androidComponents {
    beforeVariants(selector().withFlavor("distribution" to "direct")) { variant ->
        variant.enableUnitTest = false
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":actions"))
    implementation(project(":chat"))
    implementation(project(":voice"))
    implementation(project(":avatar"))
    implementation(project(":licensing"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)

    // Instrumentation tests (run on a device/emulator: ./gradlew connectedDebugAndroidTest)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.rules)
}
