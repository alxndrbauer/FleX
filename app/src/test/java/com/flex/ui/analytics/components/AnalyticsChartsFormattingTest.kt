package com.flex.ui.analytics.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.util.Locale

class AnalyticsChartsFormattingTest {

    @Test
    fun `chart formatting always uses Locale GERMAN even when default locale is US`() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)

            assertThat(formatAverageWeeklyHours(38.5)).isEqualTo("Ø 38,5h / Woche")
            assertThat(formatLocationDurationWithPercent(450L, 62.5)).isEqualTo("7h 30m (62,5%)")
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun `locationPercentProgress clamps out-of-range values and guards NaN`() {
        assertThat(locationPercentProgress(120.0)).isEqualTo(1f)
        assertThat(locationPercentProgress(-5.0)).isEqualTo(0f)
        assertThat(locationPercentProgress(Double.NaN)).isEqualTo(0f)
        assertThat(locationPercentProgress(62.5)).isWithin(0.0001f).of(0.625f)
    }
}
