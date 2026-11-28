package com.flex.ui.analytics.components

import com.flex.domain.model.TimeRange
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.TimeZone

class TimeRangeSelectorTest {

    @Test
    fun `selectedTabForRange derives tab index from selectedRange`() {
        assertThat(selectedTabForRange(TimeRange.Month(YearMonth.of(2026, 10)))).isEqualTo(0)
        assertThat(selectedTabForRange(TimeRange.Year(2026))).isEqualTo(1)
        assertThat(
            selectedTabForRange(
                TimeRange.Custom(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 16))
            )
        ).isEqualTo(2)
    }

    @Test
    fun `picker UTC millis conversion round-trips cleanly in negative UTC offset`() {
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            val date = LocalDate.of(2026, 10, 16)
            val utcMidnightMillis = 1792108800000L // 2026-10-16T00:00:00Z

            val millis = localDateToPickerUtcMillis(date)
            assertThat(millis).isEqualTo(utcMidnightMillis)
            assertThat(pickerUtcMillisToLocalDate(utcMidnightMillis)).isEqualTo(date)
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }
}
