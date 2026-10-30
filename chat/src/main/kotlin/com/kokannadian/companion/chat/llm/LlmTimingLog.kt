package com.kokannadian.companion.chat.llm

import java.io.File

/**
 * Local timing log for TEST_APK 10g: [LocalLlmBackend]'s one line per generation (time to first token, total time,
 * reply length, how it stopped) kept in an app-private file, newest last, at most [MAX_LINES] lines. R14 bans logcat
 * and conversation logging, so this takes numbers only: any line that isn't exactly the timing shape is dropped, never
 * written, and nothing here ever leaves the phone (all backup domains are excluded). Read it on a debuggable build with
 * `adb shell run-as com.kokannadian.companion cat files/llm-timings.txt`.
 */
class LlmTimingLog(
    private val file: File,
) {
    @Synchronized
    fun append(line: String) {
        if (!SHAPE.matches(line)) return
        runCatching {
            val kept = if (file.isFile) file.readLines().takeLast(MAX_LINES - 1) else emptyList()
            file.parentFile?.mkdirs()
            file.writeText((kept + line).joinToString("\n", postfix = "\n"))
        }
    }

    companion object {
        const val FILE_NAME = "llm-timings.txt"
        const val MAX_LINES = 50

        /** Digits and the fixed stop reasons only: no reply text can get through. */
        val SHAPE =
            Regex(
                "generation ttft_ms=(\\d{1,7}|none) total_ms=\\d{1,7} chars=\\d{1,6} " +
                    "stopped=(none|first_token_timeout|generation_timeout)",
            )
    }
}
