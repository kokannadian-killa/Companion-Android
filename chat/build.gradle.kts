plugins {
    alias(libs.plugins.android.library)
}

// llama.cpp JNI bridge (src/main/cpp). OFF by default: it needs the NDK + CMake 3.22+ and is a
// heavy native build. Enable with -Pcompanion.chat.native=true (native compile is capped at -j 2).
// Without it the APK still chats via the deterministic intent parser + fallback backend, and
// LlamaCppEngine reports isAvailable=false.
val buildNative = (findProperty("companion.chat.native") as String?)?.toBoolean() ?: false
// ABIs for the native build: arm64-v8a (phones) + x86_64 (ChromeOS, emulators). x86_64 measured
// cheap on the shared box: ~70 s extra at -j 2, ~6 MB .so. Phones-only build:
//   -Pcompanion.chat.abis=arm64-v8a
val chatAbisOverride = (findProperty("companion.chat.abis") as String?)?.split(',')?.map { it.trim() }
// Pinned so AGP never tries to auto-download its own default NDK. r27d (LTS) via sdkmanager:
//   sdkmanager "ndk;27.3.13750724" "cmake;3.22.1"
val chatNdkVersion = (findProperty("companion.chat.ndk") as String?) ?: "27.3.13750724"
// Release-copy guard (ReleaseCopyCheckTest, docs/IN-APP-COPY-AUDIT.md §10). OFF by default: AI-capability phrases
// such as "on-device AI" fail the test until Persona's chat-native backend replaces EchoLlmBackend. Turn on with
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
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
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
tasks.withType<Test>().configureEach {
    inputs
        .files(
            fileTree(rootDir) {
                include("*/src/*/res/values*/strings*.xml", "*/src/main/**/*.kt", "docs/**", "site/**", "persona/**", "scripts/**")
                exclude("**/build/**", "**/.gradle/**", "**/.cxx/**")
            },
        ).withPropertyName("repoFilesReadByTests")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
