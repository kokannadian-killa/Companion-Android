import com.android.build.api.artifact.SingleArtifact
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// ---- Build info (configuration-cache friendly: providers.exec results are CC inputs) ----
// ---- Ko's launch decision #4: the final applicationId (docs/store/KO-DECISION-SHEET.md, docs/store/KO-DECISION-HOOKS.md).
// Change this one line. The namespace below (the Kotlin / R package) does not need to change with it.
val launchApplicationId = "com.kokannadian.companion" // PLACEHOLDER until Ko decides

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
//   -PforceUnlocked=true    release build that is always unlocked (sideloaded test APKs only; Play closed tests use
//                           -PplayBilling=true with licence testers, docs/PLAY_SUBMISSION.md §6)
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

// ---- Release signing (docs/RELEASE-SIGNING.md) ----
// Path, store password, alias and key password come from the environment or from Gradle properties of the
// same names (typically ~/.gradle/gradle.properties). Env wins if both are set. Providers so this stays
// configuration-cache safe. The keystore is never in the repo; if any value is missing or the file is not
// there, release still assembles unsigned. Debug signing is untouched (Android Debug certificate).
fun companionSigningValue(name: String): Provider<String> =
    providers
        .environmentVariable(name)
        .orElse(providers.gradleProperty(name))
        .map(String::trim)
        .filter { it.isNotEmpty() }

fun resolveKeystoreFile(raw: String): File {
    val f = File(raw)
    return if (f.isAbsolute) f else rootProject.file(raw)
}

val releaseKeystorePath = companionSigningValue("KOKOMPANION_KEYSTORE_PATH")
val releaseKeystorePassword = companionSigningValue("KOKOMPANION_KEYSTORE_PASSWORD")
val releaseKeyAlias = companionSigningValue("KOKOMPANION_KEY_ALIAS")
val releaseKeyPassword = companionSigningValue("KOKOMPANION_KEY_PASSWORD")
val releaseKeystoreFile: Provider<File> =
    releaseKeystorePath.flatMap { raw ->
        providers.provider { resolveKeystoreFile(raw).takeIf { it.isFile } }
    }
val releaseSigningReady: Boolean =
    releaseKeystoreFile.isPresent &&
        releaseKeystorePassword.isPresent &&
        releaseKeyAlias.isPresent &&
        releaseKeyPassword.isPresent
if (releaseSigningReady) {
    logger.lifecycle("Release signing is configured; playRelease will be signed. See docs/RELEASE-SIGNING.md.")
} else {
    val path = releaseKeystorePath.orNull
    val missingFile = path?.let { raw -> raw.takeIf { !resolveKeystoreFile(raw).isFile } }
    val message =
        if (missingFile != null) {
            "Release signing keystore not found at $missingFile. Assembling an UNSIGNED release. See docs/RELEASE-SIGNING.md."
        } else {
            "Release signing is not configured (need KOKOMPANION_KEYSTORE_PATH, KOKOMPANION_KEYSTORE_PASSWORD, " +
                "KOKOMPANION_KEY_ALIAS, KOKOMPANION_KEY_PASSWORD, and an existing keystore file). " +
                "Assembling an UNSIGNED release. See docs/RELEASE-SIGNING.md."
        }
    logger.warn(message)
}

android {
    // Robolectric tests (permissions requester) read the merged manifest and resources.
    testOptions.unitTests.isIncludeAndroidResources = true

    if (releaseSigningReady) {
        signingConfigs {
            create("release") {
                storeFile = releaseKeystoreFile.get()
                storePassword = releaseKeystorePassword.get()
                keyAlias = releaseKeyAlias.get()
                keyPassword = releaseKeyPassword.get()
            }
        }
    }

    // The namespace (Kotlin / R package) stays as is. The final applicationId is launchApplicationId, at the top of this file.
    namespace = "com.kokannadian.companion"
    compileSdk = 36

    defaultConfig {
        applicationId = launchApplicationId // Ko's decision #4: set at the top of this file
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
            // Signed only when KOKOMPANION_KEYSTORE_* are all set and the file exists; otherwise unsigned.
            // Keystores are never committed (docs/RELEASE-SIGNING.md). Debug signing is unchanged.
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        .mapNotNull { it.id as? ModuleComponentIdentifier }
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

// ---- Notices bundled inside Google libraries (Play Billing build): LICENSE-NOTES.md, docs/PRICING.md §6 ----
// The Play Billing, Play services and transport AARs each carry third_party_licenses.json + .txt (Google's notice
// format), and AGP does not package those files. playReleaseBundledNotices copies every notice from every playRelease
// runtime library into generated assets (licences/bundled/, same 8-column index.tsv as the curated list), which
// Settings > About > Open-source licences lists under its own heading. Only playRelease gets it: debug and direct
// never include Play Billing. Without -PplayBilling=true no library carries notices, so the list is empty and hidden.
// checkBundledLicenceNotices re-reads the libraries and fails if the merged playRelease assets miss any notice
// (scripts/check-bundled-notices.sh, run by verify.sh and CI). Not the oss-licenses plugin: it keeps one text per
// notice name, and Billing and Play services ship different texts under the same names (Kotlin, J2ObjC, Dagger).

/** Reads Google's third_party_licenses.json/.txt pairs (root or META-INF/third_party_licenses/) from an AAR or JAR. */
object BundledNoticeReader {
    private val jsonPath = Regex("(META-INF/third_party_licenses/.+/)?third_party_licenses\\.json")

    /** Each notice as its name and text, in the library's own order. Empty if the library carries none. */
    fun read(library: File): List<Pair<String, String>> =
        ZipFile(library).use { zip ->
            zip.entries().toList().filter { jsonPath.matches(it.name) }.flatMap { json ->
                val txtName = json.name.removeSuffix(".json") + ".txt"
                val txt = zip.getEntry(txtName) ?: throw GradleException("${library.name}: $txtName is missing")
                val bytes = zip.getInputStream(txt).use { it.readBytes() }

                @Suppress("UNCHECKED_CAST")
                val index = zip.getInputStream(json).use { groovy.json.JsonSlurper().parse(it) } as Map<String, Map<String, Number>>
                index.map { (name, at) ->
                    val start = at.getValue("start").toInt()
                    val length = at["length"]?.toInt()?.takeIf { it > 0 } ?: (bytes.size - start)
                    name to String(bytes, start, length, Charsets.UTF_8)
                }
            }
        }

    /** The shipped file: the notice name, a blank line, then its text, named by a hash of that content. */
    fun content(
        name: String,
        text: String,
    ): String = "$name\n\n$text"

    fun fileName(content: String): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(content.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(16) + ".txt"

    const val DIR = "licences/bundled"
}

abstract class BundledNoticesTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val libraries: ConfigurableFileCollection

    /** Absolute library path to `group:artifact:version`. */
    @get:Input
    abstract val coordinates: MapProperty<String, String>

    /** `group:artifact:version` to the library's notices, for every library that carries any, sorted. */
    protected fun noticesByLibrary(): Map<String, List<Pair<String, String>>> =
        coordinates
            .get()
            .mapNotNull { (path, gav) -> BundledNoticeReader.read(File(path)).takeIf { it.isNotEmpty() }?.let { gav to it } }
            .toMap()
            .toSortedMap()
}

/** Writes licences/bundled/index.tsv and texts/ into a generated assets directory of the variant. */
abstract class ExtractBundledNotices : BundledNoticesTask() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun extract() {
        val root = outputDir.get().asFile.apply { deleteRecursively() }
        val texts = File(root, "${BundledNoticeReader.DIR}/texts").apply { mkdirs() }
        val clean = { s: String -> s.replace(Regex("[\\t\\r\\n]+"), " ").trim() }
        val rows =
            noticesByLibrary().map { (gav, notices) ->
                val (group, artifact, version) = gav.split(':')
                val files =
                    notices
                        .map { (name, text) ->
                            val content = BundledNoticeReader.content(clean(name), text)
                            BundledNoticeReader.fileName(content).also { File(texts, it).writeText(content) }
                        }.distinct()
                listOf(
                    "bundled-$group-$artifact",
                    "$group:$artifact",
                    version,
                    "Third-party notices bundled in this Google library (${notices.size}): " +
                        notices.joinToString(", ") { clean(it.first) },
                    "See each notice",
                    files.joinToString(";"),
                    "https://maven.google.com/web/index.html#$gav",
                    "$group:$artifact",
                ).joinToString("\t")
            }
        File(root, "${BundledNoticeReader.DIR}/index.tsv").writeText(
            "# Generated by :app:$name from the libraries' third_party_licenses.json/.txt. Do not edit.\n" +
                rows.joinToString("") { "$it\n" },
        )
    }
}

/** Fails if any notice a runtime library carries is not in the variant's merged assets, word for word. */
abstract class CheckBundledNotices : BundledNoticesTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val mergedAssets: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val dir = File(mergedAssets.get().asFile, BundledNoticeReader.DIR)
        val index = File(dir, "index.tsv")
        val lines = if (index.isFile) index.readLines() else emptyList()
        val rows = lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
        val byLibrary = noticesByLibrary()
        val missing =
            byLibrary.flatMap { (gav, notices) ->
                val ga = gav.substringBeforeLast(':')
                val shipped = rows.filter { it.size == 8 && it[7] == ga }.flatMap { it[5].split(';') }.toSet()
                notices
                    .filterNot { (name, text) ->
                        val content = BundledNoticeReader.content(name.replace(Regex("[\\t\\r\\n]+"), " ").trim(), text)
                        val file = BundledNoticeReader.fileName(content)
                        file in shipped && File(dir, "texts/$file").let { it.isFile && it.readText() == content }
                    }.map { "$gav: ${it.first}" }
            }
        val total = byLibrary.values.sumOf { it.size }
        val summary =
            "${byLibrary.size} libraries carry $total third_party_licenses notices; " +
                "${total - missing.size} shipped, ${missing.size} missing"
        val details = byLibrary.map { (gav, n) -> "  $gav: ${n.size}" } + missing.map { "  MISSING $it" }
        report.get().asFile.writeText((listOf(summary) + details).joinToString("\n", postfix = "\n"))
        logger.lifecycle(summary)
        if (missing.isNotEmpty()) throw GradleException("Bundled licence notices missing from the app:\n" + missing.joinToString("\n"))
    }
}

androidComponents {
    onVariants(selector().withFlavor("distribution" to "play").withBuildType("release")) { variant ->
        val runtime =
            variant.runtimeConfiguration.incoming
                .artifactView { componentFilter { it is ModuleComponentIdentifier } }
                .artifacts
        val gavs =
            runtime.resolvedArtifacts.map { all ->
                all.associate { it.file.absolutePath to (it.id.componentIdentifier as ModuleComponentIdentifier).displayName }
            }
        val extract =
            tasks.register<ExtractBundledNotices>("${variant.name}BundledNotices") {
                libraries.from(runtime.artifactFiles)
                coordinates.set(gavs)
                outputDir.set(layout.buildDirectory.dir("generated/bundledNotices/${variant.name}"))
            }
        variant.sources.assets?.addGeneratedSourceDirectory(extract, ExtractBundledNotices::outputDir)
        tasks.register<CheckBundledNotices>("checkBundledLicenceNotices") {
            group = "verification"
            description = "Fails if a playRelease runtime library carries third_party_licenses the app doesn't ship."
            libraries.from(runtime.artifactFiles)
            coordinates.set(gavs)
            mergedAssets.set(variant.artifacts.get(SingleArtifact.ASSETS))
            report.set(layout.buildDirectory.file("licences/bundled-notices-check.txt"))
        }
        // LicenceNoticesTest reads the generated list in the release unit tests (with -PplayBilling=true: billing notices).
        val generated = extract.flatMap { it.outputDir }
        tasks.matching { it.name == "test${variant.name.replaceFirstChar(Char::uppercase)}UnitTest" }.configureEach {
            dependsOn(extract)
            inputs.dir(generated)
            doFirst { (this as Test).systemProperty("companion.bundledNotices", generated.get().asFile.absolutePath) }
        }
    }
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
    // AGP 9 creates the flavor+build-type configurations (playReleaseImplementation) only when the variants are created,
    // after this block runs, so add the dependency once that configuration appears.
    if (playBilling) {
        val licensingPlay = project(":licensing-play")
        configurations.matching { it.name == "playReleaseImplementation" }.configureEach { dependencies.add(licensingPlay) }
    }

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process) // ProcessLifecycleOwner ON_START: get_app resume (ResumeCoordinator)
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
    // Compose test clock for the opt-in store screenshot captures (StoreScreenCaptureTest); same BOM as androidTest.
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)

    // Instrumentation tests (run on a device/emulator: ./gradlew connectedDebugAndroidTest)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}

// :app unit tests (Robolectric + Compose) outgrew the default 512 MB test heap: Java heap space OOM in verify runs (2026-12-24).
tasks.withType<Test>().configureEach { maxHeapSize = "1g" }

// :app unit tests read repo files as text that Gradle can't see as test inputs, so with org.gradle.caching=true an
// edit to one of them could replay a stale FROM-CACHE pass (as ReleaseCopyCheckTest did before #129). Declared here:
//   app/src/main/** (AppComplianceTest, SafetyFollowupsAppTest, SettingsLinksTest, CompanionCopyTest, LicenceNoticesTest,
//     ReportingSourceRulesTest, ...); chat/src/main/kotlin (ChatSubmitPolicyTest: ModelSetup.kt; ReportingSourceRulesTest:
//     chat/report); licensing/src/main/kotlin (PaywallTitleTest: PaywallScreen.kt); core/src/main/kotlin
//     (OverlayFollowupsTest: core/overlay); every module's src/*/AndroidManifest.xml (OverlayVoiceManifestTest,
//     NoInstallPermissionsTest); gradle/libs.versions.toml (LicenceNoticesTest).
tasks.withType<Test>().configureEach {
    inputs
        .files(
            fileTree(rootDir) {
                include(
                    "app/src/main/**",
                    "chat/src/main/kotlin/**/*.kt",
                    "licensing/src/main/kotlin/**/*.kt",
                    "core/src/main/kotlin/**/*.kt",
                    "*/src/*/AndroidManifest.xml",
                    "gradle/libs.versions.toml",
                )
                exclude("**/build/**", "**/.gradle/**", "**/.cxx/**")
            },
        ).withPropertyName("repoFilesReadByTests")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// StoreScreenCaptureTest (app/store) writes store PNGs to $STORE_CAPTURES_OUT and skips when it's unset
// (docs/store-assets/screenshots/RETAKE-NATIVE.md). The env value is a declared input, so setting or changing it
// changes the cache key; when it's set the Test task is never up to date and never stored in or loaded from the
// build cache, so the PNGs are always rendered fresh. No outputs.dir: that directory is outside the build dir and
// would be shared by every :app Test task (overlapping outputs), and a cache hit would only copy old PNGs back.
val storeCapturesOut = providers.environmentVariable("STORE_CAPTURES_OUT")
tasks.withType<Test>().configureEach {
    inputs.property("storeCapturesOut", storeCapturesOut.orElse(""))
    val capturing = storeCapturesOut.isPresent
    outputs.upToDateWhen { !capturing }
    outputs.doNotCacheIf("STORE_CAPTURES_OUT is set: store captures must be rendered fresh") { capturing }
}
