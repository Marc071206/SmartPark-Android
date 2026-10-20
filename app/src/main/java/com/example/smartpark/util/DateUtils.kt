package com.example.smartpark.util

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

object DateUtils {
    private val displayFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
    private val historyFormatter = DateTimeFormatter.ofPattern("yyyy-M-d, HH:mm")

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
