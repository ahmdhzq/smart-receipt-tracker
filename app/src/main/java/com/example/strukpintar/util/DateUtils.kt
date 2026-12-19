package com.example.strukpintar.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Helper tanggal. Tanggal transaksi disimpan sebagai epoch millis awal hari (zona waktu perangkat). */
object DateUtils {
    private val LOCALE_ID = Locale.forLanguageTag("id-ID")
    private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", LOCALE_ID)
    private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", LOCALE_ID)

    fun toMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun fromMillis(millis: Long): LocalDate =
        java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    fun formatDay(date: LocalDate): String = date.format(dayFormat)

    fun formatDay(millis: Long): String = formatDay(fromMillis(millis))

    fun formatMonth(date: LocalDate): String = date.format(monthFormat)

    /** Rentang [awal, akhir) bulan yang memuat [date], dalam epoch millis. */
    fun monthRange(date: LocalDate): Pair<Long, Long> {
        val first = date.withDayOfMonth(1)
        return toMillis(first) to toMillis(first.plusMonths(1))
    }

    fun formatMonth(month: YearMonth): String = month.format(monthFormat)

    /** Rentang [awal, akhir) satu bulan, dalam epoch millis. */
    fun monthRange(month: YearMonth): Pair<Long, Long> =
        toMillis(month.atDay(1)) to toMillis(month.plusMonths(1).atDay(1))
}
