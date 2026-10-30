package com.kokannadian.companion.app.overlay

import android.app.Application
import android.app.PendingIntent
import android.os.Build
import org.robolectric.Shadows.shadowOf

/**
 * Below API 33, `ContextCompat.registerReceiver(…, RECEIVER_NOT_EXPORTED)` (OverlayService) protects
 * the receiver with the app's own signature permission `<package>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, and it
 * checks that the app holds it. androidx.core declares it in the merged manifest (`uses-permission` too), and Android
 * grants a signature permission to the app that defines it, so on a real Android 8–12 device this always holds.
 * Robolectric doesn't grant manifest permissions, so grant it here (a no-op on 33+, where the framework flag is used).
 * ApiLevelCompatTest checks the merged manifest really declares (signature) and requests it.
 */
internal fun allowNotExportedReceivers(app: Application) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }
}

/** FLAG_IMMUTABLE as created, on every API level (`PendingIntent.isImmutable()` is API 31+). */
internal val PendingIntent.createdImmutable: Boolean
    get() = shadowOf(this).flags and PendingIntent.FLAG_IMMUTABLE != 0
