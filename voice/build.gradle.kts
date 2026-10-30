import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

// ABIs follow :app's filter (docs/BUILD-ABIS.md): arm64-v8a by default; -PallAbis=true adds armeabi-v7a and x86_64.
val sherpaAbis =
    if (providers.gradleProperty("allAbis").orNull.toBoolean()) {
        listOf("arm64-v8a", "armeabi-v7a", "x86_64")
    } else {
        listOf("arm64-v8a")
    }

android {
    namespace = "com.kokannadian.companion.voice"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
        // PiperTtsEngine.isSupportedDevice() checks the phone against the ABIs actually packaged.
        buildConfigField("String", "SHERPA_ABIS", "\"${sherpaAbis.joinToString(",")}\"")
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

// ---- sherpa-onnx (optional Piper voices) ----
// The native libraries ship INSIDE the APK (Play forbids downloading code); only voice data is downloaded, after the
// user approves it. We take the AAR built with onnxruntime statically linked (one .so per ABI), verify its pinned
// SHA-256, and unpack only classes.jar + the libraries for [sherpaAbis], so x86 (and by default every ABI but arm64-v8a) never reaches the APK.
// Licence check (no espeak-ng / GPL code in 2.0.x): LICENSE-NOTES.md and docs/VOICE.md.
val sherpaAarSha256 = "07e042d97f3a6bd5b7fe74d4eef0513dc01a714b16c15a903250095aba43a575"
val sherpaAar: Configuration by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
dependencies {
    sherpaAar(libs.sherpa.onnx.static) { artifact { type = "aar" } }
}
val sherpaDir = layout.buildDirectory.dir("sherpa-onnx")
val unpackSherpaOnnx by tasks.registering(Sync::class) {
    val aarFiles = sherpaAar.incoming.files
    inputs.files(aarFiles)
    inputs.property("abis", sherpaAbis) // re-unpack when -PallAbis flips (the include patterns alone didn't trigger it)
    doFirst {
        val aar = aarFiles.singleFile
        val actual =
            MessageDigest
                .getInstance("SHA-256")
                .digest(aar.readBytes())
                .joinToString("") { b -> "%02x".format(b) }
        check(actual == sherpaAarSha256) { "sherpa-onnx AAR checksum mismatch: $actual (expected $sherpaAarSha256)" }
    }
    from({ zipTree(aarFiles.singleFile) }) {
        include("classes.jar")
        sherpaAbis.forEach { include("jni/$it/*.so") }
    }
    into(sherpaDir)
}
// AGP 9 rejects Provider instances in the SourceSet API, so pass the resolved directory. The task dependency was never
// carried by that Provider anyway: preBuild -> unpackSherpaOnnx (below) runs the unpack first.
val sherpaJniDir =
    sherpaDir
        .get()
        .dir("jni")
        .asFile.path
android.sourceSets["main"]
    .jniLibs.directories
    .add(sherpaJniDir)
tasks.named("preBuild") { dependsOn(unpackSherpaOnnx) }

dependencies {
    api(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    // Voice settings persistence (androidx.datastore, Apache-2.0).
    api(libs.androidx.datastore.preferences)
    // Voice settings UI.
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    // No direct lifecycle use here, but core-ktx/activity pull lifecycle 2.6.x into lint's checks classpath, whose
    // lint.jar is too old for lint 9.5 (ObsoleteLintCustomCheck, the lifecycle checks are skipped). Align the lifecycle
    // group with the version the app ships (gradle/libs.versions.toml) so those checks run here too.
    constraints { implementation(libs.androidx.lifecycle.runtime.ktx) }
    debugImplementation(libs.compose.ui.tooling)
    implementation(files(sherpaDir.map { it.file("classes.jar") }).builtBy(unpackSherpaOnnx))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// :voice unit tests read repo files as text that Gradle can't see as test inputs (stale FROM-CACHE risk, see #129):
// VoiceSettingsCopyTest scans app/, voice/ and core/ src/main (*.kt, *.xml) and reads ChatScreen.kt and
// PushToTalkSession.kt in :app, plus docs/ (EN and fr) and site/ for the no-TTS copy;
// ManifestPermissionsTest reads voice/src/main/AndroidManifest.xml.
tasks.withType<Test>().configureEach {
    inputs
        .files(
            fileTree(rootDir) {
                include("app/src/main/**/*.kt", "app/src/main/**/*.xml", "voice/src/main/**/*.kt", "voice/src/main/**/*.xml")
                include("core/src/main/**/*.kt", "core/src/main/**/*.xml")
                include("docs/**", "site/**")
                exclude("**/build/**", "**/.gradle/**", "**/.cxx/**")
            },
        ).withPropertyName("repoFilesReadByTests")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
