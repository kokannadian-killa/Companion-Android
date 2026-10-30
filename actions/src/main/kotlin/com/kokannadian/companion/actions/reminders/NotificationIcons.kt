package com.kokannadian.companion.actions.reminders

import com.kokannadian.companion.actions.R

/**
 * The only place notification art is referenced.
 * TODO(PR #13 feature/notification-art): once merged, switch [SMALL] to R.drawable.ic_stat_companion and
 * set [LARGE] to R.drawable.ic_notification_large_face (decoded with BitmapFactory.decodeResource).
 */
internal object NotificationIcons {
    /** White 24dp vector for setSmallIcon. Placeholder bell until the companion art lands. */
    val SMALL: Int = R.drawable.ic_stat_reminder

    /** Optional large icon (drawable-nodpi PNG) for setLargeIcon; null = none yet. */
    val LARGE: Int? = null
}
