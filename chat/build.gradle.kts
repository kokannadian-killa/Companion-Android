plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// llama.cpp JNI bridge (src/main/cpp). OFF by default: it needs the NDK + CMake 3.22+ and is a
// heavy native build. Enable with -Pcompanion.chat.native=true (native compile is capped at -j 2).
// Without it the APK still chats via the deterministic intent parser + fallback backend, and
// LlamaCppEngine reports isAvailable=false.
val buildNative = (findProperty("companion.chat.native") as String?)?.toBoolean() ?: false
// ABIs for the native build. Default arm64 only (real phones); add x86_64 for the emulator:
//   -Pcompanion.chat.abis=arm64-v8a,x86_64
val chatAbis = ((findProperty("companion.chat.abis") as String?) ?: "arm64-v8a").split(',').map { it.trim() }

android {
    namespace = "com.kokannadian.companion.chat"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")

        if (buildNative) {
            ndk { abiFilters += chatAbis }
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
        externalNativeBuild {
            cmake { path = file("src/main/cpp/CMakeLists.txt") }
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
