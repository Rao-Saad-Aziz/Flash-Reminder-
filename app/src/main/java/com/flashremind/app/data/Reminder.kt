package com.flashremind.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Reminder(
    val id: Long = 0L,
    val title: String,
    val triggerAtMillis: Long,
    val hour: Int,
    val minute: Int,
    val colorHex: Int,
    val soundType: String = SOUND_TYPE_BUILTIN,
    val soundUri: String = DEFAULT_SOUND_KEY,
    val soundLabel: String = "Classic Beep",
    val isEnabled: Boolean = true,
    val vibrate: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val lastTriggeredMillis: Long = 0L
) {
    fun isUpcoming(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return isEnabled && triggerAtMillis > nowMillis
    }

    fun formattedDate(): String {
        val cal = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
        val today = Calendar.getInstance()
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }

        return when {
            isSameDay(cal, today) -> "Today"
            isSameDay(cal, tomorrow) -> "Tomorrow"
            else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(triggerAtMillis))
        }
    }

    fun formattedTime(): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
        }
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
    }

    fun formattedDateTime(): String = "${formattedDate()} • ${formattedTime()}"

    /**
     * Computes the next future trigger timestamp using this reminder's stored hour & minute
     * (today if still in the future, otherwise tomorrow).
     */
    fun nextOccurrenceMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    companion object {
        const val SOUND_TYPE_BUILTIN = "BUILTIN"
        const val SOUND_TYPE_SYSTEM = "SYSTEM"
        const val SOUND_TYPE_CUSTOM = "CUSTOM"
        const val DEFAULT_SOUND_KEY = "classic_beep"

        val FLASH_COLORS = listOf(
            FlashColorOption("Red", 0xFFEF4444.toInt()),
            FlashColorOption("Blue", 0xFF3B82F6.toInt()),
            FlashColorOption("Green", 0xFF22C55E.toInt()),
            FlashColorOption("Yellow", 0xFFEAB308.toInt()),
            FlashColorOption("Orange", 0xFFF97316.toInt()),
            FlashColorOption("Purple", 0xFFA855F7.toInt()),
            FlashColorOption("Pink", 0xFFEC4899.toInt()),
            FlashColorOption("Cyan", 0xFF06B6D4.toInt())
        )

        val BUILTIN_BEEPS = listOf(
            BeepOption("classic_beep", "Classic Beep", "Crisp dual-tone alarm beep"),
            BeepOption("rapid_pulse", "Rapid Pulse", "Fast urgent high-pitched beeps"),
            BeepOption("triple_beep", "Triple Beep", "Digital watch 3-beep pattern"),
            BeepOption("siren_alert", "Siren Alert", "Alternating high-low alert tone"),
            BeepOption("soft_chime", "Soft Chime", "Gentle musical chime beep")
        )

        private fun isSameDay(a: Calendar, b: Calendar): Boolean {
            return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
                a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
        }
    }
}

data class FlashColorOption(val name: String, val colorHex: Int)
data class BeepOption(val key: String, val name: String, val description: String)
