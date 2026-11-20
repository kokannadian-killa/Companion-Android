package com.kokannadian.companion.app.chat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kokannadian.companion.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** ChatScreen's visible controls now come from string resources, with exactly the English they had as literals. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatScreenStringsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun `resources keep the old English text`() {
        mapOf(
            R.string.chat_settings to "Settings",
            R.string.chat_input_hint to "Say something",
            R.string.chat_send to "Send",
            R.string.chat_notice_ok to "OK",
            R.string.chat_mic_done to "Done",
            R.string.chat_mic to "Mic",
            R.string.chat_listening to "Listening\u2026",
        ).forEach { (id, english) -> assertEquals(english, context.getString(id)) }
    }

    @Test fun `ChatScreen no longer hard-codes these labels`() {
        val src =
            listOf("src/main/kotlin", "app/src/main/kotlin")
                .map { File(it, "com/kokannadian/companion/app/chat/ChatScreen.kt") }
                .first { it.exists() }
                .readText()
        listOf(
            "Text(\"Settings\")",
            "Text(\"Say something\")",
            "Text(\"Send\")",
            "Text(\"OK\")",
            "\"Done\" else \"Mic\"",
            "\"Listening\u2026\"",
        ).forEach { assertFalse(it, src.contains(it)) }
    }
}
