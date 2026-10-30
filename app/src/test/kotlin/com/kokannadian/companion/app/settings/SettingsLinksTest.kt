package com.kokannadian.companion.app.settings

import android.app.Application
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.permissions.PermissionsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsLinksTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun permissionsRowOpensPermissionsActivity() {
        val i = SettingsLinks.permissions(app)
        assertEquals(PermissionsActivity::class.java.name, i.component!!.className)
        assertEquals(app.packageName, i.component!!.packageName)
        assertNotNull(app.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY))
    }

    @Test fun permissionsRowCopy() {
        assertEquals("Permissions", SettingsLinks.PERMISSIONS_TITLE)
        assertTrue(SettingsLinks.permissionsSubtitle("Juno").contains("Juno"))
    }

    @Test fun settingsScreenHasThePermissionsRow() {
        val src = java.io.File("src/main/kotlin/com/kokannadian/companion/app/settings/SettingsScreen.kt").readText()
        assertTrue(src.contains("SettingsEntry(SettingsLinks.PERMISSIONS_TITLE"))
        assertTrue(src.contains("startActivity(SettingsLinks.permissions(context))"))
    }

    @Test fun permissionsRowReachesTheOverlaySwitch() {
        // Settings > Permissions -> PermissionsActivity -> PermissionsSection, which hosts the overlay switch card.
        val activity = java.io.File("src/main/kotlin/com/kokannadian/companion/app/permissions/PermissionsActivity.kt").readText()
        val section = java.io.File("src/main/kotlin/com/kokannadian/companion/app/permissions/PermissionUi.kt").readText()
        assertTrue(activity.contains("PermissionsSection("))
        val body = section.substringAfter("fun PermissionsSection(")
        assertTrue("PermissionsSection must host the overlay switch", body.contains("OverlayToggleCard("))
        assertTrue(SettingsLinks.permissionsSubtitle("Maya").contains("Maya on your home screen"))
    }

    @Test fun permissionsScreenOpensFromTheRow() {
        val c =
            org.robolectric.Robolectric
                .buildActivity(PermissionsActivity::class.java, SettingsLinks.permissions(app))
                .setup()
        assertTrue(!c.get().isFinishing)
        c.destroy()
    }
}
