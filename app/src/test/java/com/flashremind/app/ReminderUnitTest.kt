package com.flashremind.app

import com.flashremind.app.alert.FlashHelper
import com.flashremind.app.data.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReminderUnitTest {

    @Test
    fun isUpcoming_returnsTrueOnlyWhenEnabledAndFuture() {
        val now = 1_700_000_000_000L
        val futureEnabled = Reminder(
            title = "Medicine",
            triggerAtMillis = now + 60_000L,
            hour = 9,
            minute = 0,
            colorHex = 0xFFEF4444.toInt(),
            isEnabled = true
        )
        val futureDisabled = futureEnabled.copy(isEnabled = false)
        val pastEnabled = futureEnabled.copy(triggerAtMillis = now - 60_000L)

        assertTrue(futureEnabled.isUpcoming(now))
        assertFalse(futureDisabled.isUpcoming(now))
        assertFalse(pastEnabled.isUpcoming(now))
    }

    @Test
    fun nextOccurrenceMillis_picksTomorrowWhenTimeAlreadyPassedToday() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis

        val morningReminder = Reminder(
            title = "Morning Walk",
            triggerAtMillis = now - 3_600_000L,
            hour = 9,
            minute = 30,
            colorHex = 0xFF3B82F6.toInt()
        )
        val next = morningReminder.nextOccurrenceMillis(now)
        val nextCal = Calendar.getInstance().apply { timeInMillis = next }

        assertEquals(2026, nextCal.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, nextCal.get(Calendar.MONTH))
        assertEquals(2, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, nextCal.get(Calendar.MINUTE))
    }

    @Test
    fun blendWithBlack_darkensColorWithoutOverflow() {
        val color = (0xFF shl 24) or (200 shl 16) or (100 shl 8) or 0
        val darkened = FlashHelper.blendWithBlack(color, 0.5f)
        assertEquals(100, (darkened shr 16) and 0xFF)
        assertEquals(50, (darkened shr 8) and 0xFF)
        assertEquals(0, darkened and 0xFF)
    }
}
