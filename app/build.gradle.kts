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

android {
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
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // No signingConfig here on purpose: release keystores are NEVER committed.
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        coordinates.set(
            configurations.named("releaseRuntimeClasspath").flatMap { cfg ->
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

    // Instrumentation tests (run on a device/emulator: ./gradlew connectedDebugAndroidTest)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.rules)
}
