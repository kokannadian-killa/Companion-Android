package com.kokannadian.companion.licensing.paywall

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.kokannadian.companion.licensing.R

/**
 * "Unlock <app name>" for the paywall and the Settings row. The name is the installed app's launcher label, i.e.
 * :app's @string/app_name, so it is never hardcoded (the store name isn't final) and never a `{{app_name}}` placeholder.
 */
fun paywallTitle(context: Context): String = context.getString(R.string.paywall_title, appLabel(context))

@Composable
fun paywallTitle(): String = paywallTitle(LocalContext.current)

internal fun appLabel(context: Context): String =
    runCatching { context.applicationInfo.loadLabel(context.packageManager).toString() }.getOrNull()?.ifBlank { null }
        ?: "the full version"
