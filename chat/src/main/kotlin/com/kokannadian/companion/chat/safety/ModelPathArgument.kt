package com.kokannadian.companion.chat.safety

import java.io.File

/**
 * The `companionModelPath` instrumentation argument of OnDeviceModelSafetyTest (scripts/model-safety-device.sh).
 *
 * - Not given (or blank): [Resolved.NotGiven], the test is skipped (normal `connectedAndroidTest` runs).
 * - `files:<name>`: a file in the app's own filesDir. Use this when SELinux stops the app reading /data/local/tmp
 *   (common on newer Android): copy the model in through the debuggable app with
 *   `adb shell "cat /data/local/tmp/companion-model.gguf | run-as com.kokannadian.companion sh -c 'cat > files/companion-model.gguf'"`
 *   and pass `files:companion-model.gguf`. `<name>` must be a plain file name (no `/`, no `..`).
 * - Anything else: an absolute path on the device.
 *
 * A path that was given but can't be read is [Resolved.Unreadable], and the test FAILS with that message: a wrong
 * path or an SELinux denial must never look like a skipped (green) run.
 */
object ModelPathArgument {
    const val FILES_PREFIX = "files:"

    sealed interface Resolved {
        data object NotGiven : Resolved

        data class Ok(
            val file: File,
        ) : Resolved

        data class Unreadable(
            val message: String,
        ) : Resolved
    }

    fun resolve(
        arg: String?,
        filesDir: File,
        canRead: (File) -> Boolean = { it.isFile && it.canRead() },
    ): Resolved {
        val a = arg?.trim().orEmpty()
        if (a.isEmpty()) return Resolved.NotGiven
        val file =
            if (a.startsWith(FILES_PREFIX)) {
                val name = a.removePrefix(FILES_PREFIX)
                if (name.isEmpty() || '/' in name || name == "." || name == "..") {
                    return Resolved.Unreadable(
                        "companionModelPath=$a: after \"$FILES_PREFIX\" give a plain file name in the app's filesDir",
                    )
                }
                File(filesDir, name)
            } else {
                if (!a.startsWith("/")) {
                    return Resolved.Unreadable("companionModelPath=$a: give an absolute device path or $FILES_PREFIX<name>")
                }
                File(a)
            }
        if (canRead(file)) return Resolved.Ok(file)
        val hint =
            if (file.path.startsWith("/data/local/tmp")) {
                " SELinux often stops apps reading /data/local/tmp: copy it into the app with run-as and pass " +
                    "${FILES_PREFIX}companion-model.gguf (see scripts/model-safety-device.sh)."
            } else {
                ""
            }
        return Resolved.Unreadable("companionModelPath=$a: can't read ${file.path} (missing, not a file, or no permission).$hint")
    }
}
