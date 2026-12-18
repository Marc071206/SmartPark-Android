package com.example.smartpark.util

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

object DateUtils {
    private val displayFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
    private val historyFormatter = DateTimeFormatter.ofPattern("yyyy-M-d, HH:mm")

    /** Parses a stored timestamp as local wall-clock time (the app writes local times). */
    fun parseLocal(iso: String): LocalDateTime? = try {
        LocalDateTime.parse(iso, DateTimeFormatter.ISO_DATE_TIME)
    } catch (e: Exception) {
        null
    }

    /** "HH:mm" for a stored timestamp, or the raw string if it can't be parsed. */
    fun formatTime(iso: String): String =
        parseLocal(iso)?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: iso

    /** Seconds as "mm:ss" (or "h:mm:ss" past an hour), for countdowns and timers. */
    fun formatClock(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }

    fun formatForDisplay(iso: String): String = try {
        LocalDateTime.parse(iso, DateTimeFormatter.ISO_DATE_TIME).format(displayFormatter)
    } catch (e: Exception) {
        iso
    }

    fun formatHistoryTimestamp(iso: String): String = try {
        OffsetDateTime.parse(iso).format(historyFormatter)
    } catch (e: Exception) {
        try {
            LocalDateTime.parse(iso, DateTimeFormatter.ISO_DATE_TIME).format(historyFormatter)
        } catch (e2: Exception) {
            iso
        }
    }

    fun splitToDateAndTime(iso: String): Pair<String, String>? = try {
        val odt = OffsetDateTime.parse(iso)
        odt.toLocalDate().toString() to odt.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
    } catch (e: Exception) {
        try {
            val ldt = LocalDateTime.parse(iso, DateTimeFormatter.ISO_DATE_TIME)
            ldt.toLocalDate().toString() to ldt.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
        } catch (e2: Exception) {
            null
        }
    }

    fun combineDateAndTime(date: String, time: String): String = "${date}T$time:00"

    fun minutesBetween(startIso: String, endIso: String): Long? = try {
        val start = OffsetDateTime.parse(startIso)
        val end = OffsetDateTime.parse(endIso)
        java.time.Duration.between(start, end).toMinutes()
    } catch (e: Exception) {
        try {
            val start = LocalDateTime.parse(startIso, DateTimeFormatter.ISO_DATE_TIME)
            val end = LocalDateTime.parse(endIso, DateTimeFormatter.ISO_DATE_TIME)
            java.time.Duration.between(start, end).toMinutes()
        } catch (e2: Exception) {
            null
        }
    }

    fun minutesToHoursMinutes(totalMinutes: Long): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }
}
