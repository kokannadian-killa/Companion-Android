plugins {
    alias(libs.plugins.android.library)
}

// llama.cpp JNI bridge (src/main/cpp). It needs the NDK + CMake 3.22+ and is a heavy native build
// (native compile is capped at -j 2).
// - Debug builds, tests and scripts/verify.sh: OFF unless -Pcompanion.chat.native=true (verify-native.sh).
//   Without it the APK still chats via the deterministic intent parser + Echo, LlamaCppEngine reports
//   isAvailable=false, and the app shows the "Test build: ... placeholder, not AI" copy (ChatBackendKind).
// - Release (Companion Lead, 2026-10-30): ON by default when any requested task is a release task
//   (assembleRelease, bundleRelease, :app:bundlePlayRelease, lintVitalRelease, ... = a task name ending in
//   "Release"), so a shipped build always has the on-device model. The bare umbrella tasks `assemble`, `build`
//   and `bundle` (also `:app:assemble` etc.) build release variants too, so they count as release and turn
//   native on (fail safe; verify.sh, CI and the other scripts never run them). -Pcompanion.chat.native=false
//   on a release task fails the build. Read from gradle.startParameter.taskNames (plain Gradle API: same under
//   AGP 8.x / Gradle 8.x and AGP 9.5 / Gradle 9.6). Still not caught: abbreviated names ("aR", "asR") and other
//   umbrella tasks that reach release variants without naming them (e.g. `check`); name the release task.
//   scripts/check-native-release-default.sh checks this logic with --dry-run.
// - BuildConfig.CHAT_NATIVE (this module) is buildNative: the app reads it for the copy and the "Echo never
//   answers in a native build" rule (ChatBackendKind / ChatReadiness) without loading the library.
// RELEASE_TASK_PATTERN: ChatNativeReleaseDefaultTest reads this exact line.
val releaseTaskPattern = Regex("""(^|:)([A-Za-z0-9]*Release|assemble|build|bundle)$""")
val releaseRequested = gradle.startParameter.taskNames.any { releaseTaskPattern.containsMatchIn(it) }
val nativeProperty =
    providers
        .gradleProperty("companion.chat.native")
        .orNull
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
if (releaseRequested && nativeProperty != null && !nativeProperty.toBoolean()) {
    throw GradleException(
        "companion.chat.native=$nativeProperty is not allowed for a release build " +
            "(requested: ${gradle.startParameter.taskNames.joinToString(" ")}). Release builds must include the " +
            "on-device model (llama.cpp); drop -Pcompanion.chat.native or set it to true. For a build without " +
            "native code use a debug task.",
    )
}
val buildNative = nativeProperty?.toBoolean() ?: releaseRequested
// ABIs for the native build: arm64-v8a (phones) + x86_64 (ChromeOS, emulators). x86_64 measured
// cheap on the shared box: ~70 s extra at -j 2, ~6 MB .so. Phones-only build:
//   -Pcompanion.chat.abis=arm64-v8a
val chatAbisOverride = (findProperty("companion.chat.abis") as String?)?.split(',')?.map { it.trim() }
// Pinned so AGP never tries to auto-download its own default NDK. r27d (LTS) via sdkmanager:
//   sdkmanager "ndk;27.3.13750724" "cmake;3.22.1"
val chatNdkVersion = (findProperty("companion.chat.ndk") as String?) ?: "27.3.13750724"
// Release-copy guard (ReleaseCopyCheckTest, docs/IN-APP-COPY-AUDIT.md §10). OFF by default: AI-capability phrases
// such as "on-device AI" fail the test outside strings_model.xml (shown only with the native model), because shared copy
// also ships in builds without the native bridge, which still use EchoLlmBackend (app/.../chat/ChatSession.kt:144). Turn on with
// -Pcompanion.allowAiClaims=true in that build. Tests only: production code must not read BuildConfig.ALLOW_AI_CLAIMS.
val allowAiClaims = (findProperty("companion.allowAiClaims") as String?)?.toBoolean() ?: false

android {
    namespace = "com.kokannadian.companion.chat"
    compileSdk = 36
    buildFeatures { buildConfig = true }
    defaultConfig {
        minSdk = 26
        buildConfigField("boolean", "ALLOW_AI_CLAIMS", "$allowAiClaims")
        consumerProguardFiles("consumer-rules.pro")
        // Compile-time "native bridge compiled in" flag (see above). Read without System.loadLibrary.
        buildConfigField("boolean", "CHAT_NATIVE", buildNative.toString())

        if (buildNative) {
            ndk {
                // Default: phones + ChromeOS/emulators. Literal list so lint's ChromeOsAbiSupport check can see x86_64.
                if (chatAbisOverride == null) abiFilters += listOf("arm64-v8a", "x86_64") else abiFilters += chatAbisOverride
            }
            externalNativeBuild {
                cmake {
                    arguments += listOf(
                        "-DANDROID_STL=c++_shared",
                        "-DCMAKE_BUILD_TYPE=Release",
                        // Shared box: cap native compile parallelism at 2 (ninja job pools).
                        "-DCMAKE_JOB_POOLS=compile=2;link=1",
                        "-DCMAKE_JOB_POOL_COMPILE=compile",
                        "-DCMAKE_JOB_POOL_LINK=link",
                    )
                    cppFlags += listOf("-std=c++17")
                }
            }
        }
    }
    if (buildNative) {
        ndkVersion = chatNdkVersion
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
                // Keep CMake/ninja intermediates next to the (possibly redirected) build dir, not in chat/.cxx.
                buildStagingDirectory = layout.buildDirectory.dir("../chat-cxx").get().asFile
            }
        }
    }
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Real-model safety checks on the host (scripts/model-safety-host.sh): passes the GGUF path and the host-built
// libcompanion_llama.so directory to HostModelSafetyTest, which is skipped without them.
tasks.withType<Test>().configureEach {
    val model = findProperty("companion.model.path") as String?
    val libDir = findProperty("companion.native.libdir") as String?
    if (model != null && libDir != null) {
        systemProperty("companion.model.path", model)
        systemProperty("java.library.path", libDir)
        (findProperty("companion.safety.report") as String?)?.let { systemProperty("companion.safety.report", it) }
        (findProperty("companion.model.threads") as String?)?.let { systemProperty("companion.model.threads", it) }
        // HostPg13Test (scripts/model-safety-host.sh with HOST_TEST=pg13): report path, flirting on/off, optional case ids, companion id.
        listOf("companion.pg13.report", "companion.pg13.flirting", "companion.pg13.only", "companion.pg13.companion").forEach { k ->
            (findProperty(k) as String?)?.let { systemProperty(k, it) }
        }
        // HostToolAccuracyTest (HOST_TEST=m2): report path, companion id, optional case ids.
        listOf("companion.m2.report", "companion.m2.companion", "companion.m2.only", "companion.m2.fixture").forEach { k ->
            (findProperty(k) as String?)?.let { systemProperty(k, it) }
        }
        outputs.upToDateWhen { false }
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    api(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// :chat unit tests read repo files Gradle can't see: other modules' copy and strings*.xml (ReleaseCopyCheckTest),
// docs/, site/, persona/ and scripts/ (StoreComplianceTest, PublicSiteTest, PersonaSyncTest, ...). With
// org.gradle.caching=true an undeclared read means a stale FROM-CACHE result: #123 fixed the Voice copy, but every
// verify kept restoring the old ReleaseCopyCheckTest pass until #129 changed the test class. Declare them as inputs.
// chat/src/main/assets (the persona prompts PersonaSyncTest, PersonaHonestyTest, CompanionPromptSafetyTest and
// CompanionSwitchTest read) is not a :chat source set Gradle tracks for unit tests either (QA item 3).
tasks.withType<Test>().configureEach {
    inputs
        .files(
            fileTree(rootDir) {
                include(
                    "*/src/*/res/values*/strings*.xml",
                    "*/src/main/**/*.kt",
                    "chat/src/main/assets/**",
                    "docs/**",
                    "site/**",
                    "persona/**",
                    "scripts/**",
                )
                exclude("**/build/**", "**/.gradle/**", "**/.cxx/**")
            },
        ).withPropertyName("repoFilesReadByTests")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
