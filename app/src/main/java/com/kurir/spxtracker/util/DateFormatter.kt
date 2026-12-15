package com.kurir.spxtracker.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Helper pemformatan waktu lokal Indonesia dan perhitungan batas waktu filter riwayat.
 */
object DateFormatter {
    private val indonesiaLocale = Locale("id", "ID")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", indonesiaLocale)
    private val timeOnlyFormatter = DateTimeFormatter.ofPattern("HH:mm", indonesiaLocale)

    fun formatDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return dateTimeFormatter.format(zoned)
    }

    fun formatTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return timeOnlyFormatter.format(zoned)
    }

    fun startOfTodayMillis(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return today.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    fun startOfDaysAgoMillis(
        daysBackInclusive: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val today: LocalDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val startDate = today.minusDays(daysBackInclusive.coerceAtLeast(0L))
        return startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }
}
