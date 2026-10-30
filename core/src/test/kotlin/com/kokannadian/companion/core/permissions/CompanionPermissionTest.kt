package com.kokannadian.companion.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompanionPermissionTest {
    @Test fun mapsAndroidNamesBack() {
        assertEquals(CompanionPermission.NOTIFICATIONS, CompanionPermission.fromAndroidName("android.permission.POST_NOTIFICATIONS"))
        assertEquals(CompanionPermission.EXACT_ALARMS, CompanionPermission.fromAndroidName("android.permission.SCHEDULE_EXACT_ALARM"))
        assertEquals(CompanionPermission.CALENDAR, CompanionPermission.fromAndroidName("android.permission.WRITE_CALENDAR"))
    }

    @Test fun unknownNameIsNull() = assertNull(CompanionPermission.fromAndroidName("android.permission.CAMERA"))
}
