plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.kokannadian.companion.actions"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Robolectric scheduler/receiver tests need the merged manifest and resources.
    testOptions.unitTests.isIncludeAndroidResources = true
}

kotlin { jvmToolchain(17) }

dependencies {
    api(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    // Contract test: main's IntentParser output must dispatch cleanly into these tools.
    testImplementation(project(":chat"))
}

// GetAppRobolectricTest reads src/main/AndroidManifest.xml as text. Declared as a test input so a manifest edit can't
// replay a cached pass (#129).
tasks.withType<Test>().configureEach {
    inputs.file("src/main/AndroidManifest.xml").withPropertyName("manifestReadByTests").withPathSensitivity(PathSensitivity.RELATIVE)
}
