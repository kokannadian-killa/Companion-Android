package com.kokannadian.companion.app.chat

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.app.permissions.ActivityPermissionRequester
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ChatActivity (the overlay's chat route) uses the real PermissionRequester, like MainActivity, not the stub. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34])
class ChatActivityPermissionsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test fun chatActivityAttachesTheRealRequesterAndDetachesOnDestroy() {
        val c = Robolectric.buildActivity(ChatActivity::class.java).create()
        assertTrue(c.get().permissionRequester is ActivityPermissionRequester)
        assertTrue(ChatSession.get(app).permissions.isReal)
        c.destroy()
        assertFalse(ChatSession.get(app).permissions.isReal)
    }

    @Test fun chatActivityNoLongerReferencesTheStub() {
        val src = java.io.File("src/main/kotlin/com/kokannadian/companion/app/chat/ChatActivity.kt").readText()
        assertFalse(src.contains("StubPermissionRequester"))
        assertTrue(src.contains("ActivityPermissionRequester(this)"))
    }
}
