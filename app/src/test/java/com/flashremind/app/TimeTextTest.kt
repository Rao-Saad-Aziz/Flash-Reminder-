package com.flashremind.app

import com.flashremind.app.util.TimeText
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeTextTest {

    private val now = 1_700_000_000_000L

    @Test
    fun countdown_formatsLiveMinuteSeconds() {
        assertEquals("in 5m", TimeText.countdown(now + 5 * 60_000L, now))
        assertEquals("in 4m 30s", TimeText.countdown(now + 4 * 60_000L + 30_000L, now))
    }

    @Test
    fun countdown_formatsHoursAndDays() {
        assertEquals(
            "in 3h 20m",
            TimeText.countdown(now + 3 * 3_600_000L + 20 * 60_000L, now)
        )
        assertEquals(
            "in 2d 4h",
            TimeText.countdown(now + 2 * 86_400_000L + 4 * 3_600_000L, now)
        )
    }

    @Test
    fun countdown_returnsNowWhenTargetHasPassed() {
        assertEquals("now", TimeText.countdown(now - 1L, now))
    }

    @Test
    fun timeAgo_formatsPastMoments() {
        assertEquals("just now", TimeText.timeAgo(now - 30_000L, now))
        assertEquals("18m ago", TimeText.timeAgo(now - 18 * 60_000L, now))
        assertEquals("4h ago", TimeText.timeAgo(now - 4 * 3_600_000L, now))
        assertEquals("2d ago", TimeText.timeAgo(now - 2 * 86_400_000L, now))
    }
}
