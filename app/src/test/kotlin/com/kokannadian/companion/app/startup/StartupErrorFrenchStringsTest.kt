package com.kokannadian.companion.app.startup

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * RC2 QA: the startup error screen and the test build's last-crash screen (StartupErrorScreen, LastCrash, #393) are in
 * French on a French phone: every key has its own French text, with the same placeholders as English, in the informal
 * "tu" register the rest of the app's French uses.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartupErrorFrenchStringsTest {
    private val keys =
        mapOf(
            "startup_error_title" to R.string.startup_error_title,
            "startup_error_body" to R.string.startup_error_body,
            "startup_error_retry" to R.string.startup_error_retry,
            "startup_error_copy" to R.string.startup_error_copy,
            "startup_error_copied" to R.string.startup_error_copied,
            "startup_error_app_info" to R.string.startup_error_app_info,
            "last_crash_title" to R.string.last_crash_title,
            "last_crash_body" to R.string.last_crash_body,
            "last_crash_continue" to R.string.last_crash_continue,
        )
    private val placeholder = Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[sdfxXc]")
    private val vous = Regex("(?i)\\b(vous|votre|vos)\\b")

    private fun context(locale: Locale): Context {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(app.resources.configuration).apply { setLocale(locale) }
        return app.createConfigurationContext(config)
    }

    private val en = context(Locale.ENGLISH)
    private val fr = context(Locale.CANADA_FRENCH)

    @Test fun `every startup error and last crash key has its own non-blank French text`() {
        keys.forEach { (name, id) ->
            val frText = fr.getString(id)
            assertTrue("$name is blank in French", frText.isNotBlank())
            assertNotEquals("$name is still English in French", en.getString(id), frText)
        }
    }

    @Test fun `French keeps the English placeholders`() {
        keys.forEach { (name, id) ->
            val enArgs = placeholder.findAll(en.getString(id)).map { it.value }.toList()
            val frArgs = placeholder.findAll(fr.getString(id)).map { it.value }.toList()
            assertEquals(name, enArgs, frArgs)
        }
        assertEquals("Companion n'a pas pu démarrer", fr.getString(R.string.startup_error_title, "Companion"))
        assertEquals("Fermeture inattendue de Companion la dernière fois", fr.getString(R.string.last_crash_title, "Companion"))
    }

    @Test fun `French uses tu and never vous`() {
        keys.forEach { (name, id) -> assertFalse("$name uses vous", vous.containsMatchIn(fr.getString(id))) }
        listOf(R.string.startup_error_body, R.string.last_crash_body).forEach {
            assertTrue(fr.getString(it), Regex("\\b(Réessaie|copie|envoie-les-nous|touche)\\b").containsMatchIn(fr.getString(it)))
        }
    }
}
