package com.kokannadian.companion.voice.android

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.kokannadian.companion.voice.IntentSpec
import com.kokannadian.companion.voice.VoiceSetup
import com.kokannadian.companion.voice.VoiceSetupTarget

/** The real intent for [IntentSpec]. A non-Activity context needs a new task. */
fun IntentSpec.toIntent(newTask: Boolean = false): Intent =
    Intent(action).apply {
        this@toIntent.data?.let { setData(it.toUri()) }
        if (newTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

/**
 * Opens [target] after the user confirmed it ([com.kokannadian.companion.voice.VoiceSetupPrompt.confirm]), trying
 * [VoiceSetup.intents] in order: the TTS settings screen, else the main Settings screen; the Play Store app, else the
 * Play web page. Returns false if none of them could be opened. Only ever starts an activity the user then acts on.
 */
fun openVoiceSetup(
    context: Context,
    target: VoiceSetupTarget,
): Boolean =
    VoiceSetup.launchFirst(VoiceSetup.intents(target)) { spec ->
        try {
            context.startActivity(spec.toIntent(newTask = context !is Activity))
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        }
    } != null
