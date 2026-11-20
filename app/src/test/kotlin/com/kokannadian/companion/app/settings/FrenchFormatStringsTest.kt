package com.kokannadian.companion.app.settings

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * FR locale on the first-run screens: every string resource that takes format arguments formats under French with the
 * argument types its English original takes (a %d where English has %s would throw IllegalFormatConversionException
 * the first time a French user opens that screen). Covers the picker, Settings, onboarding and chat strings alike.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FrenchFormatStringsTest {
    private val placeholder = Regex("%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?([sdfxXc])")

    private fun context(locale: Locale): Context {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(app.resources.configuration).apply { setLocale(locale) }
        return app.createConfigurationContext(config)
    }

    /** Arguments matching [text]'s placeholders: a name for %s, a number for %d/%x, a fraction for %f. */
    private fun argsFor(text: String): Array<Any> {
        val byIndex = sortedMapOf<Int, Any>()
        var next = 1
        for (m in placeholder.findAll(text)) {
            val index = m.groupValues[1].removeSuffix("$").toIntOrNull() ?: next++
            byIndex[index] =
                when (m.groupValues[3]) {
                    "d", "x", "X" -> 3
                    "f" -> 1.5
                    "c" -> 'A'
                    else -> "Maya"
                }
        }
        return byIndex.values.toTypedArray()
    }

    @Test fun `every formatted string formats in French with the English argument types`() {
        val en = context(Locale.ENGLISH).resources
        val fr = context(Locale.FRENCH).resources
        var checked = 0
        for (field in R.string::class.java.fields) {
            val id = field.getInt(null)
            val englishText = en.getString(id)
            if (!placeholder.containsMatchIn(englishText)) continue
            val args = argsFor(englishText)
            val french = fr.getString(id, *args) // throws on a mismatched placeholder
            assertTrue(field.name, french.isNotBlank())
            checked++
        }
        assertTrue("expected formatted strings to check, found $checked", checked > 10)
    }
}
