package com.example.util

import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object JakartaTime {
    val zone: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun nowCalendar(): Calendar = Calendar.getInstance(zone)

    /** Returns API day parameter: WD (Mon-Fri), SAT, SUN */
    fun currentDayCode(cal: Calendar = nowCalendar()): String {
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> "SAT"
            Calendar.SUNDAY -> "SUN"
            else -> "WD"
        }
    }

    fun currentDayLabel(dayCode: String): String = when (dayCode) {
        "SAT" -> "Sabtu"
        "SUN" -> "Minggu/Libur"
        else -> "Hari Kerja"
    }

    fun currentSecondsOfDay(cal: Calendar = nowCalendar()): Int {
        return cal.get(Calendar.HOUR_OF_DAY) * 3600 +
            cal.get(Calendar.MINUTE) * 60 +
            cal.get(Calendar.SECOND)
    }

    fun currentHour(cal: Calendar = nowCalendar()): Int = cal.get(Calendar.HOUR_OF_DAY)

    fun formatHHMM(cal: Calendar = nowCalendar()): String {
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatHourWindow(hour: Int): String {
        val normalized = ((hour % 24) + 24) % 24
        return String.format(Locale.US, "%02d:00", normalized)
    }

    /** Parses "HH:MM:SS" or "HH:MM" into seconds of day [0..86399] */
    fun parseTimeToSeconds(timeStr: String?): Int? {
        if (timeStr.isNullOrBlank()) return null
        val parts = timeStr.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val s = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return (h % 24) * 3600 + m * 60 + s
    }

    /** Computes signed delta in seconds from nowSeconds to targetSeconds, wrapping around midnight. */
    fun secondsDelta(fromSeconds: Int, toSeconds: Int): Int {
        var diff = toSeconds - fromSeconds
        if (diff < -12 * 3600) diff += 24 * 3600
        if (diff > 12 * 3600) diff -= 24 * 3600
        return diff
    }

    /** Formats "HH:MM:SS" to "HH:MM". */
    fun shortTime(timeStr: String?): String {
        if (timeStr.isNullOrBlank()) return "--:--"
        val parts = timeStr.trim().split(":")
        return if (parts.size >= 2) "${parts[0].padStart(2, '0')}:${parts[1].padStart(2, '0')}" else timeStr
    }

    /** Formats countdown minutes for compact display (Indonesian). */
    fun formatCountdown(minutes: Int): String = when {
        minutes <= 0 -> "Sekarang"
        minutes < 60 -> "$minutes mnt"
        else -> {
            val h = minutes / 60
            val m = minutes % 60
            if (m == 0) "${h}j" else "${h}j ${m}m"
        }
    }

    fun formatDurationMinutes(minutes: Int?): String {
        if (minutes == null || minutes <= 0) return "-"
        return if (minutes < 60) "$minutes mnt" else "${minutes / 60}j ${minutes % 60}m"
    }

    fun formatDistanceKm(distanceMeters: Double): String {
        val km = distanceMeters / 1000.0
        return if (km < 1.0) "${distanceMeters.toInt()} m"
        else String.format(Locale.US, "%.1f km", km)
    }

    fun formatRupiah(amount: Int?): String {
        if (amount == null) return "—"
        val formatter = NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID"))
        return "Rp ${formatter.format(amount)}"
    }
}
