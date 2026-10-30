package com.kokannadian.companion.app.permissions

import android.app.Application
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * get_app only opens a Play Store page; the user installs from there. The final (merged) manifest must never ask for
 * install or all-packages visibility (docs/STORE.md 1.4), and no module manifest may add them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class NoInstallPermissionsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val forbidden = listOf("android.permission.REQUEST_INSTALL_PACKAGES", "android.permission.QUERY_ALL_PACKAGES")

    @Test fun mergedManifestHasNoInstallOrQueryAllPackages() {
        @Suppress("DEPRECATION")
        val requested =
            app.packageManager
                .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
                .requestedPermissions
                .orEmpty()
        assertTrue("merged manifest wasn't read", requested.isNotEmpty())
        for (p in forbidden) assertFalse("$p must not be requested", requested.contains(p))
    }

    @Test fun noModuleManifestMentionsThem() {
        val root = listOf(File(".."), File(".")).first { File(it, "settings.gradle.kts").exists() }
        val manifests =
            root
                .walkTopDown()
                .onEnter { it.name !in setOf("build", ".verify-build", ".git", ".gradle", "node_modules") }
                .filter { it.name == "AndroidManifest.xml" && it.path.contains("src") }
                .toList()
        assertTrue("found the module manifests", manifests.size >= 3)
        for (m in manifests) {
            val text = m.readText().replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "") // comments may say "never"
            for (p in forbidden) assertFalse("${m.path} mentions $p", text.contains(p.substringAfterLast('.')))
        }
    }
}
