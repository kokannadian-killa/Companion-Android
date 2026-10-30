// The only module with the Google Play Billing Library. :app adds it to play release builds only, and only with
// -PplayBilling=true (app/build.gradle.kts), so default and debug builds never contain it (and directRelease is disabled).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.kokannadian.companion.licensing.play"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    api(project(":licensing"))
    // Google Play Billing Library (Java artifact; Android SDK License). See LICENSE-NOTES.md and gradle/libs.versions.toml.
    implementation(libs.play.billing)
    implementation(libs.kotlinx.coroutines.android)
}
