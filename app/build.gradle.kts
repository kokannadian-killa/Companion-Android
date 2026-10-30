plugins {
    alias(libs.plugins.android.application)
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

// ---- Play Billing (docs/PLAY_SUBMISSION.md §6) ----
// Off by default: every release build keeps UnavailableBillingGateway and doesn't contain the Play Billing Library.
//   -PplayBilling=true        playRelease (the only release variant; directRelease is disabled below) uses
//                             PlayBillingGateway (:licensing-play). Debug builds keep FakeBillingGateway.
//   -PunlockProductId=<id>    the Play Console product ID of the one-time unlock (Ko creates it; docs/STORE.md 7–8)
// The default ID is a deliberate placeholder (uppercase, so Play would never accept it as a real product ID).
val playBilling: Boolean = providers.gradleProperty("playBilling").orNull.toBoolean()
val unlockProductIdPlaceholder = "TODO_KO_full_unlock"
val unlockProductId: String =
    providers
        .gradleProperty("unlockProductId")
        .orNull
        ?.trim()
        ?.also { require(Regex("[a-z0-9][a-z0-9._]*").matches(it)) { "-PunlockProductId must be a Play product ID (a-z 0-9 . _)" } }
        ?: unlockProductIdPlaceholder
if (playBilling && unlockProductId == unlockProductIdPlaceholder) {
    gradle.startParameter.taskNames
        .map { it.substringAfterLast(':') }
        .firstOrNull { Regex("bundle.*Release").matches(it) }
        ?.let { throw GradleException("$it: -PplayBilling=true needs -PunlockProductId=<the Play Console product ID>") }
}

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

// ---- Native ABIs (docs/BUILD-ABIS.md) ----
// Default: arm64-v8a only, for debug AND release (M1 test APKs and the Play AAB). Every arm64 phone runs it, Play
// requires 64-bit, and llama.cpp (:chat) only builds 64-bit anyway. -PallAbis=true adds armeabi-v7a (32-bit-only phones)
// and x86_64 (emulators, ChromeOS). :voice reads the same property so sherpa-onnx unpacks the matching libraries.
val allAbis: Boolean = providers.gradleProperty("allAbis").orNull.toBoolean()
val appAbis: List<String> = if (allAbis) listOf("arm64-v8a", "armeabi-v7a", "x86_64") else listOf("arm64-v8a")

android {
    // Robolectric tests (permissions requester) read the merged manifest and resources.
    testOptions.unitTests.isIncludeAndroidResources = true

    // PLACEHOLDER package id / namespace: final applicationId is TBD by Ko before store submission.
    namespace = "com.kokannadian.companion"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kokannadian.companion" // PLACEHOLDER
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "$baseVersionName+$gitSha"
        buildConfigField("String", "GIT_SHA", "\"$gitSha\"")
        buildConfigField("String", "BUILD_TIME", "\"$buildTime\"")
        buildConfigField("String", "PRIVACY_POLICY_URL", privacyPolicyUrlLiteral)
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Filters every module's native libraries (sherpa-onnx, datastore, androidx.graphics) in APKs and the AAB.
        ndk { abiFilters += appAbis }
    }

    // Play AAB: one config split per ABI (the default, stated so it can't be switched off by accident). A phone
    // downloads only its own ABI's libraries, so -PallAbis costs Play users nothing extra.
    bundle {
        abi { enableSplit = true }
        // The crisis card follows the language of the message that triggered it (values-fr), whatever the device
        // language, so every language's strings must ship to every device (STORE.md §6.3 R10/R11).
        language { enableSplit = false }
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
            buildConfigField("boolean", "PLAY_BILLING", "$playBilling")
            buildConfigField("String", "UNLOCK_PRODUCT_ID", "\"$unlockProductId\"")
        }
        create("direct") {
            dimension = "distribution"
            buildConfigField("boolean", "OVERLAY_ENABLED", "true")
        }
    }
    // Release billing gateway (BillingGateways.create): billingOff = UnavailableBillingGateway; billingPlay =
    // PlayBillingGateway. Debug builds always use FakeBillingGateway (src/debug). Only playRelease is wired: directRelease
    // is disabled (androidComponents below); if it's re-enabled, give it src/billingOff/kotlin too or it won't compile.
    sourceSets {
        // AGP 9 built-in Kotlin compiles the `kotlin` source dirs; a dir added via `java.srcDir` isn't seen by Kotlin.
        maybeCreate("playRelease")
            .kotlin.directories
            .add(if (playBilling) "src/billingPlay/kotlin" else "src/billingOff/kotlin")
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

// ---- Licence notices: the release runtime classpath, written for LicenceNoticesTest (no plugin, no extra network) ----

/** Every Maven `group:artifact` the release APK ships; the test checks each has a row in assets/licences/index.tsv. */
abstract class WriteRuntimeArtifacts : DefaultTask() {
    @get:Input
    abstract val coordinates: ListProperty<String>

    @get:OutputFile
    abstract val output: RegularFileProperty

    @TaskAction
    fun write() = output.get().asFile.writeText(coordinates.get().joinToString("\n", postfix = "\n"))
}

fun collectModules(root: org.gradle.api.artifacts.result.ResolvedComponentResult): List<String> {
    val seen = mutableSetOf<org.gradle.api.artifacts.result.ResolvedComponentResult>()
    val queue = ArrayDeque(listOf(root))
    while (queue.isNotEmpty()) {
        val c = queue.removeFirst()
        if (!seen.add(c)) continue
        c.dependencies
            .filterIsInstance<org.gradle.api.artifacts.result.ResolvedDependencyResult>()
            .forEach { queue += it.selected }
    }
    return seen
        .mapNotNull { it.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier }
        .map { "${it.group}:${it.module}" }
        .distinct()
        .sorted()
}

val writeRuntimeArtifacts =
    tasks.register<WriteRuntimeArtifacts>("writeRuntimeArtifacts") {
        // :app has play/direct flavors that ship the same dependencies; the play release classpath stands for both.
        // With -PplayBilling=true it also includes :licensing-play (Play Billing), so run the tests with that flag too.
        coordinates.set(
            configurations.named("playReleaseRuntimeClasspath").flatMap { cfg ->
                cfg.incoming.resolutionResult.rootComponent
                    .map(::collectModules)
            },
        )
        output.set(layout.buildDirectory.file("licences/runtime-artifacts.txt"))
    }

tasks.withType<Test>().configureEach {
    dependsOn(writeRuntimeArtifacts)
    val artifacts = writeRuntimeArtifacts.flatMap { it.output }
    inputs.file(artifacts)
    doFirst { systemProperty("companion.runtimeArtifacts", artifacts.get().asFile.absolutePath) }
}

// Unit tests run once, on the play flavor: the flavors differ only in BuildConfig today, so running the same app tests
// for direct too would only double `./gradlew test` (and verify.sh) time. direct still compiles in assembleDebug.
// Release: only playRelease exists. directRelease is disabled until direct actually differs from play (its own
// OVERLAY_ENABLED, manifest or dependencies); re-enable it here then. So assembleRelease/bundleRelease build play only.
androidComponents {
    beforeVariants(selector().withFlavor("distribution" to "direct")) { variant ->
        // AGP 9: the builder is a plain VariantBuilder here; host (unit) tests are switched off via HasHostTestsBuilder.
        (variant as? com.android.build.api.variant.HasHostTestsBuilder)
            ?.hostTests
            ?.get(com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE)
            ?.enable = false
    }
    beforeVariants(selector().withFlavor("distribution" to "direct").withBuildType("release")) { variant ->
        variant.enable = false
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":actions"))
    implementation(project(":chat"))
    implementation(project(":voice"))
    implementation(project(":avatar"))
    implementation(project(":licensing"))
    // Play Billing Library only in play release builds that opt in (see "Play Billing" above).
    if (playBilling) add("playReleaseImplementation", project(":licensing-play"))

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
    testImplementation(libs.org.json) // real org.json for the Reminders & Notes ViewModel test (android.jar has stubs)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)

    // Instrumentation tests (run on a device/emulator: ./gradlew connectedDebugAndroidTest)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}
