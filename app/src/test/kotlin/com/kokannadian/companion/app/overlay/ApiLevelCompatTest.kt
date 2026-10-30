package com.kokannadian.companion.app.overlay

import android.app.Application
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [allowNotExportedReceivers] grants `<package>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` to Robolectric. That's only
 * honest if a real device grants it too: the merged manifest must declare it as a signature permission and request it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class ApiLevelCompatTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val name get() = "${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"

    @Suppress("DEPRECATION")
    private fun info() = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)

    @Test fun notExportedReceiverPermissionIsRequested() {
        val requested = info().requestedPermissions.orEmpty().toList()
        assertTrue("$name not in requestedPermissions: $requested", name in requested)
    }

    @Test fun notExportedReceiverPermissionIsDeclaredAsSignature() {
        val declared = info().permissions.orEmpty().firstOrNull { it.name == name }
        assertNotNull("$name not declared in the merged manifest", declared)
        @Suppress("DEPRECATION")
        assertEquals(PermissionInfo.PROTECTION_SIGNATURE, declared!!.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE)
    }
}
