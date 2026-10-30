package com.kokannadian.companion.actions.reminders

import com.kokannadian.companion.actions.R

/** The only place notification art is referenced (art from design/scripts/make_notification_art.py). */
internal object NotificationIcons {
    /** White 24dp vector for setSmallIcon. */
    val SMALL: Int = R.drawable.ic_stat_companion

    /** 256px PNG (drawable-nodpi) for setLargeIcon via BitmapFactory.decodeResource; null = no large icon. */
    val LARGE: Int? = R.drawable.ic_notification_large_face
}
