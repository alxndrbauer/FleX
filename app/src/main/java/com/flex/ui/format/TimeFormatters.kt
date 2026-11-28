package com.flex.ui.format

import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Shared formatting helpers and pre-built thread-safe [DateTimeFormatter] instances for the UI.
 */
object TimeFormatters {

    val TIME_HH_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    val DATE_TIME_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM. HH:mm")
    val DATE_DD_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.", Locale.GERMAN)
    val DATE_DD_MM_YYYY: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMAN)
    val DATE_D_MMMM: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)
    val DATE_D_MMMM_YYYY: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMMM yyyy", Locale.GERMAN)
    val DATE_D_MMM: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
    val DATE_D_DOT: DateTimeFormatter = DateTimeFormatter.ofPattern("d.", Locale.GERMAN)
    val MONTH_YEAR_DE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)
    val MONTH_SHORT_YEAR_DE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.GERMAN)
    val MONTH_SHORT_DE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", Locale.GERMAN)
    val YEAR_MONTH_ISO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
    val WEEKDAY_FULL_DE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN)
    val WEEKDAY_SHORT_DE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.GERMAN)

    /**
     * Formats a duration in minutes as `"Xh YYm"` (e.g. `"7h 30m"`, `"0h 00m"`),
     * or `"Ym"` when [omitZeroHours] is true and hours are zero.
     */
    fun formatWorkTime(minutes: Long, omitZeroHours: Boolean = false): String {
        val absM = abs(minutes)
        val h = absM / 60
        val m = absM % 60
        return if (omitZeroHours && h == 0L) {
            "${m}m"
        } else {
            "${h}h ${"%02d".format(Locale.GERMAN, m)}m"
        }
    }

    /**
     * Formats a flextime balance with an explicit sign and two-digit minutes
     * (e.g. `"+0h 00m"`, `"+2h 15m"`, `"-1h 05m"`).
     */
    fun formatFlextimeBalance(minutes: Long): String {
        val sign = if (minutes >= 0L) "+" else "-"
        val absM = abs(minutes)
        val h = absM / 60
        val m = absM % 60
        return "%s%dh %02dm".format(Locale.GERMAN, sign, h, m)
    }

    /**
     * Formats a signed minute delta, omitting zero hours when `|minutes| < 60`
     * (e.g. `"0m"`, `"+15m"`, `"-5m"`, `"+1h 05m"`).
     */
    fun formatSignedMinutes(minutes: Long): String {
        if (minutes == 0L) return "0m"
        val sign = if (minutes > 0L) "+" else "-"
        val absM = abs(minutes)
        val h = absM / 60
        val m = absM % 60
        return if (h > 0L) {
            "$sign${h}h ${"%02d".format(Locale.GERMAN, m)}m"
        } else {
            "$sign${m}m"
        }
    }

    /**
     * Formats minutes as decimal hours (e.g. `"7,5 h"`).
     */
    fun formatHoursDecimal(minutes: Long): String = "%.1f h".format(Locale.GERMAN, minutes / 60.0)

    /**
     * Formats a percentage with one decimal place (e.g. `"62,5%"`).
     */
    fun formatPercent(percent: Double): String = "%.1f%%".format(Locale.GERMAN, percent)

    /**
     * Formats an integer minute duration as `"Xh"` or `"Xh Ymin"` (e.g. `"7h 48min"`, `"8h"`, `"-1h 30min"`).
     */
    fun Int.toHoursMinutes(): String {
        val sign = if (this < 0) "-" else ""
        val absMinutes = abs(toLong())
        val h = absMinutes / 60
        val m = absMinutes % 60
        return if (m == 0L) "$sign${h}h" else "$sign${h}h ${m}min"
    }

    /**
     * Formats a signed integer minute duration as `"+Xh Ymin"` or `"-Xh Ymin"`.
     */
    fun Int.toSignedHoursMinutes(): String {
        val absMinutes = abs(toLong())
        val h = absMinutes / 60
        val m = absMinutes % 60
        val sign = if (this < 0) "-" else "+"
        return "$sign${h}h ${m}min"
    }
}
