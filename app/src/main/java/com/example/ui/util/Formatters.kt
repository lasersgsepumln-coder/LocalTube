package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.2f GB".format(gb)
        mb >= 1.0 -> "%.1f MB".format(mb)
        else -> "%.0f KB".format(kb.coerceAtLeast(1.0))
    }
}

fun formatShortDate(ms: Long): String {
    if (ms <= 0L) return ""
    return SimpleDateFormat("dd MMM yyyy", Locale("es", "ES")).format(Date(ms))
}

fun formatWatchTime(totalMs: Long): String {
    val totalMin = (totalMs / 60_000L).toInt()
    val hours = totalMin / 60
    val mins = totalMin % 60
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        totalMin > 0 -> "${totalMin}m"
        else -> "${(totalMs / 1000L).toInt()}s"
    }
}

fun buildWeeklyDayLabels(): List<Pair<Long, String>> {
    val fmt = SimpleDateFormat("EEE", Locale("es", "ES"))
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val result = mutableListOf<Pair<Long, String>>()
    cal.add(Calendar.DAY_OF_YEAR, -6)
    repeat(7) {
        val label = fmt.format(cal.time).replace(".", "").take(3).replaceFirstChar { it.uppercase() }
        result.add(cal.timeInMillis to label)
        cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return result
}
