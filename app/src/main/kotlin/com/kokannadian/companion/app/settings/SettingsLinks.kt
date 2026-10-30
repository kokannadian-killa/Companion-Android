package com.kokannadian.companion.app.settings

import android.content.Context
import android.content.Intent
import com.kokannadian.companion.app.permissions.PermissionsActivity

/** Settings rows that open another screen: their copy and target, kept out of Compose so they're unit-testable. */
internal object SettingsLinks {
    const val PERMISSIONS_TITLE = "Permissions"

    fun permissionsSubtitle(companionName: String): String = "Notifications, exact alarms and showing $companionName on your home screen"

    /** The "Permissions" row: the in-app [PermissionsActivity] (same screen as the system's App info > settings gear). */
    fun permissions(context: Context): Intent = PermissionsActivity.intent(context)
}
