plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Optional: put all build output outside the source tree (shared box etiquette).
//   COMPANION_BUILD_DIR=/workspace/companion/build-<name> ./gradlew --max-workers=2 assembleDebug
System.getenv("COMPANION_BUILD_DIR")?.takeIf { it.isNotBlank() }?.let { root ->
    allprojects {
        layout.buildDirectory.set(file("$root/${if (this == rootProject) "_root" else name}"))
    }
}
