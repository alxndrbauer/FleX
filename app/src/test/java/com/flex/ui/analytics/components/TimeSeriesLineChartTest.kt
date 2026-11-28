package com.flex.ui.analytics.components

import com.flex.domain.model.TimeSeriesPoint
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class TimeSeriesLineChartTest {

    @Test
    fun `single point in year series uses monthly label instead of day number`() {
        val result = computeTimeSeriesXAxisLabels(
            listOf(TimeSeriesPoint(LocalDate.of(2026, 10, 1), 60L))
        )

        assertThat(result.isDaily).isFalse()
        assertThat(result.labels).containsExactly("Okt.").inOrder()
    }

    @Test
    fun `multi month monthly series uses short German month names`() {
        val result = computeTimeSeriesXAxisLabels(
            listOf(
                TimeSeriesPoint(LocalDate.of(2026, 1, 1), 60L),
                TimeSeriesPoint(LocalDate.of(2026, 2, 1), 120L),
                TimeSeriesPoint(LocalDate.of(2026, 3, 1), 180L)
            )
        )

        assertThat(result.isDaily).isFalse()
        assertThat(result.labels).containsExactly("Jan.", "Feb.", "März").inOrder()
    }

    @Test
    fun `single month daily series uses day of month labels`() {
        val result = computeTimeSeriesXAxisLabels(
            listOf(
                TimeSeriesPoint(LocalDate.of(2026, 10, 1), 30L),
                TimeSeriesPoint(LocalDate.of(2026, 10, 5), 60L),
                TimeSeriesPoint(LocalDate.of(2026, 10, 12), 90L)
            )
        )

        assertThat(result.isDaily).isTrue()
        assertThat(result.labels).containsExactly("1", "5", "12").inOrder()
    }

    @Test
    fun `multi month daily series uses dd_MM_ format`() {
        val result = computeTimeSeriesXAxisLabels(
            listOf(
                TimeSeriesPoint(LocalDate.of(2026, 9, 29), 30L),
                TimeSeriesPoint(LocalDate.of(2026, 9, 30), 60L),
                TimeSeriesPoint(LocalDate.of(2026, 10, 1), 90L),
                TimeSeriesPoint(LocalDate.of(2026, 10, 2), 120L)
            )
        )

        assertThat(result.isDaily).isTrue()
        assertThat(result.labels).containsExactly("29.09.", "30.09.", "01.10.", "02.10.").inOrder()
    }

    @Test
    fun `two point cross month daily series uses dd_MM_ format`() {
        val result = computeTimeSeriesXAxisLabels(
            listOf(
                TimeSeriesPoint(LocalDate.of(2026, 9, 30), 30L),
                TimeSeriesPoint(LocalDate.of(2026, 10, 1), 60L)
            )
        )

        assertThat(result.isDaily).isTrue()
        assertThat(result.labels).containsExactly("30.09.", "01.10.").inOrder()
    }

    @Test
    fun `two point monthly series on first of month keeps short German month names`() {
        val result = computeTimeSeriesXAxisLabels(
            listOf(
                TimeSeriesPoint(LocalDate.of(2026, 9, 1), 30L),
                TimeSeriesPoint(LocalDate.of(2026, 10, 1), 60L)
            )
        )

        assertThat(result.isDaily).isFalse()
        assertThat(result.labels).containsExactly("Sept.", "Okt.").inOrder()
    }

    @Test
    fun `single daily point after first of month uses day of month label`() {
        val result = computeTimeSeriesXAxisLabels(
            listOf(TimeSeriesPoint(LocalDate.of(2026, 10, 15), 45L))
        )

        assertThat(result.isDaily).isTrue()
        assertThat(result.labels).containsExactly("15").inOrder()
    }

    @Test
    fun `empty data returns non-daily empty labels`() {
        val result = computeTimeSeriesXAxisLabels(emptyList())

        assertThat(result.isDaily).isFalse()
        assertThat(result.labels).isEmpty()
    }
}
