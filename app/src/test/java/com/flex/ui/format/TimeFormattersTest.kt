package com.flex.ui.format

import com.flex.ui.format.TimeFormatters.toHoursMinutes
import com.flex.ui.format.TimeFormatters.toSignedHoursMinutes
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale

class TimeFormattersTest {

    @Test
    fun `formatWorkTime with omitZeroHours false pads minutes and keeps zero hours`() {
        assertThat(TimeFormatters.formatWorkTime(0)).isEqualTo("0h 00m")
        assertThat(TimeFormatters.formatWorkTime(45)).isEqualTo("0h 45m")
        assertThat(TimeFormatters.formatWorkTime(450)).isEqualTo("7h 30m")
        assertThat(TimeFormatters.formatWorkTime(480)).isEqualTo("8h 00m")
        assertThat(TimeFormatters.formatWorkTime(485)).isEqualTo("8h 05m")
        assertThat(TimeFormatters.formatWorkTime(-65)).isEqualTo("1h 05m")
    }

    @Test
    fun `formatWorkTime with omitZeroHours true omits hours when zero`() {
        assertThat(TimeFormatters.formatWorkTime(0, omitZeroHours = true)).isEqualTo("0m")
        assertThat(TimeFormatters.formatWorkTime(45, omitZeroHours = true)).isEqualTo("45m")
        assertThat(TimeFormatters.formatWorkTime(5, omitZeroHours = true)).isEqualTo("5m")
        assertThat(TimeFormatters.formatWorkTime(480, omitZeroHours = true)).isEqualTo("8h 00m")
        assertThat(TimeFormatters.formatWorkTime(485, omitZeroHours = true)).isEqualTo("8h 05m")
    }

    @Test
    fun `formatFlextimeBalance always includes explicit sign and two-digit minutes`() {
        assertThat(TimeFormatters.formatFlextimeBalance(0)).isEqualTo("+0h 00m")
        assertThat(TimeFormatters.formatFlextimeBalance(24)).isEqualTo("+0h 24m")
        assertThat(TimeFormatters.formatFlextimeBalance(60)).isEqualTo("+1h 00m")
        assertThat(TimeFormatters.formatFlextimeBalance(-5)).isEqualTo("-0h 05m")
        assertThat(TimeFormatters.formatFlextimeBalance(-65)).isEqualTo("-1h 05m")
        assertThat(TimeFormatters.formatFlextimeBalance(1292)).isEqualTo("+21h 32m")
    }

    @Test
    fun `formatSignedMinutes handles zero, sub-hour, and multi-hour deltas`() {
        assertThat(TimeFormatters.formatSignedMinutes(0)).isEqualTo("0m")
        assertThat(TimeFormatters.formatSignedMinutes(15)).isEqualTo("+15m")
        assertThat(TimeFormatters.formatSignedMinutes(-5)).isEqualTo("-5m")
        assertThat(TimeFormatters.formatSignedMinutes(60)).isEqualTo("+1h 00m")
        assertThat(TimeFormatters.formatSignedMinutes(-65)).isEqualTo("-1h 05m")
    }

    @Test
    fun `formatHoursDecimal and formatPercent format one decimal place`() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertThat(TimeFormatters.formatHoursDecimal(450)).isEqualTo("7,5 h")
            assertThat(TimeFormatters.formatPercent(62.5)).isEqualTo("62,5%")
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `toHoursMinutes formats positive, zero, and negative minutes consistently`() {
        assertThat(0.toHoursMinutes()).isEqualTo("0h")
        assertThat(45.toHoursMinutes()).isEqualTo("0h 45min")
        assertThat(468.toHoursMinutes()).isEqualTo("7h 48min")
        assertThat(480.toHoursMinutes()).isEqualTo("8h")
        assertThat((-60).toHoursMinutes()).isEqualTo("-1h")
        assertThat((-90).toHoursMinutes()).isEqualTo("-1h 30min")
        assertThat((-30).toHoursMinutes()).isEqualTo("-0h 30min")
    }

    @Test
    fun `toSignedHoursMinutes formats positive, zero, and negative minutes with explicit sign`() {
        assertThat(0.toSignedHoursMinutes()).isEqualTo("+0h 0min")
        assertThat(90.toSignedHoursMinutes()).isEqualTo("+1h 30min")
        assertThat((-90).toSignedHoursMinutes()).isEqualTo("-1h 30min")
        assertThat((-30).toSignedHoursMinutes()).isEqualTo("-0h 30min")
    }

    @Test
    fun `static DateTimeFormatter constants format German dates and times`() {
        val date = LocalDate.of(2026, 5, 3)
        val time = LocalTime.of(8, 5)
        val ym = YearMonth.of(2026, 5)

        assertThat(time.format(TimeFormatters.TIME_HH_MM)).isEqualTo("08:05")
        assertThat(date.format(TimeFormatters.DATE_DD_MM)).isEqualTo("03.05.")
        assertThat(date.format(TimeFormatters.DATE_DD_MM_YYYY)).isEqualTo("03.05.2026")
        assertThat(date.format(TimeFormatters.DATE_D_MMMM)).isEqualTo("3. Mai")
        assertThat(date.format(TimeFormatters.DATE_D_MMMM_YYYY)).isEqualTo("3. Mai 2026")
        assertThat(ym.format(TimeFormatters.MONTH_YEAR_DE)).isEqualTo("Mai 2026")
        assertThat(ym.format(TimeFormatters.YEAR_MONTH_ISO)).isEqualTo("2026-05")
        assertThat(date.format(TimeFormatters.WEEKDAY_FULL_DE)).isEqualTo("Sonntag")
    }
}
