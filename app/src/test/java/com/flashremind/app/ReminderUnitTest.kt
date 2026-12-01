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
    fun nextOccurrenceMillis_keepsTodayWhenTimeStillAhead() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis

        val reminder = Reminder(
            title = "Standup",
            triggerAtMillis = now,
            hour = 9,
            minute = 15,
            colorHex = 0xFF22C55E.toInt()
        )
        val nextCal = Calendar.getInstance().apply { timeInMillis = reminder.nextOccurrenceMillis(now) }

        assertEquals(1, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, nextCal.get(Calendar.MINUTE))
    }

    @Test
    fun nextOccurrenceMillis_rollsOverMonthEnd() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 23, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis

        val reminder = Reminder(
            title = "New Year",
            triggerAtMillis = now,
            hour = 7,
            minute = 0,
            colorHex = 0xFFA855F7.toInt()
        )
        val nextCal = Calendar.getInstance().apply { timeInMillis = reminder.nextOccurrenceMillis(now) }

        assertEquals(2027, nextCal.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, nextCal.get(Calendar.MONTH))
        assertEquals(1, nextCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun isUpcoming_isFalseAtExactTriggerTime() {
        val now = 1_700_000_000_000L
        val reminder = Reminder(
            title = "Boundary",
            triggerAtMillis = now,
            hour = 10,
            minute = 0,
            colorHex = 0xFF06B6D4.toInt()
        )

        assertFalse(reminder.isUpcoming(now))
        assertTrue(reminder.isUpcoming(now - 1L))
    }

    @Test
    fun blendWithBlack_handlesExtremes() {
        val color = (0xFF shl 24) or (200 shl 16) or (100 shl 8) or 50

        assertEquals(color, FlashHelper.blendWithBlack(color, 0f))
        assertEquals(0xFF000000.toInt(), FlashHelper.blendWithBlack(color, 1f))
    }
}
