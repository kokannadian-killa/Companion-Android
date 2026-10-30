plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.kokannadian.companion.avatar"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    api(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// :avatar unit tests read their own sprite assets as files (StripForTest, OverlaySpriteSetsTest), which Gradle doesn't
// track as test inputs here (no includeAndroidResources). Declared so an art change can't replay a cached pass (#129).
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/assets").withPropertyName("spriteAssetsReadByTests").withPathSensitivity(PathSensitivity.RELATIVE)
}
