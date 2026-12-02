package com.flashremind.app.util

object TimeText {

    /** e.g. "in 12m 05s", "in 3h 20m", "in 2d 4h", "now". */
    fun countdown(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = targetMillis - nowMillis
        if (diff <= 0L) return "now"

        val totalSeconds = diff / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L

        return when {
            days > 0L -> "in ${days}d ${hours}h"
            hours > 0L -> "in ${hours}h ${minutes}m"
            minutes > 0L && seconds > 0L -> "in ${minutes}m ${seconds}s"
            minutes > 0L -> "in ${minutes}m"
            else -> "in ${seconds}s"
        }
    }

    /** e.g. "just now", "18m ago", "4h ago", "2d ago". */
    fun timeAgo(referenceMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (referenceMillis <= 0L) return "passed"
        val diff = (nowMillis - referenceMillis).coerceAtLeast(0L)

        val minutes = diff / 60_000L
        val hours = diff / 3_600_000L
        val days = diff / 86_400_000L

        return when {
            days > 0L -> "${days}d ago"
            hours > 0L -> "${hours}h ago"
            minutes > 0L -> "${minutes}m ago"
            else -> "just now"
        }
    }
}
