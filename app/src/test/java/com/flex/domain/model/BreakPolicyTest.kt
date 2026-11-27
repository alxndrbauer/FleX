package com.flex.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalTime

class BreakPolicyTest {

    @Test
    fun `constants match ArbZG thresholds and break durations`() {
        assertThat(BreakPolicy.THRESHOLD_6H_MINUTES).isEqualTo(360L)
        assertThat(BreakPolicy.THRESHOLD_9H_MINUTES).isEqualTo(540L)
        assertThat(BreakPolicy.BREAK_30_MINUTES).isEqualTo(30L)
        assertThat(BreakPolicy.BREAK_45_MINUTES).isEqualTo(45L)
        assertThat(BreakPolicy.MIN_QUALIFYING_BREAK_MINUTES).isEqualTo(15L)
    }

    @Test
    fun `calculateGapMinutes sums positive gaps between consecutive blocks`() {
        val blocks = listOf(
            TimeBlock(workDayId = 1, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0)),
            TimeBlock(workDayId = 1, startTime = LocalTime.of(12, 30), endTime = LocalTime.of(15, 0)),
            TimeBlock(workDayId = 1, startTime = LocalTime.of(15, 10), endTime = LocalTime.of(17, 0))
        )

        assertThat(BreakPolicy.calculateGapMinutes(blocks)).isEqualTo(40L)
    }

    @Test
    fun `calculateGapMinutes respects minGapMinutes threshold`() {
        val blocks = listOf(
            TimeBlock(workDayId = 1, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0)),
            TimeBlock(workDayId = 1, startTime = LocalTime.of(12, 30), endTime = LocalTime.of(15, 0)),
            TimeBlock(workDayId = 1, startTime = LocalTime.of(15, 10), endTime = LocalTime.of(17, 0))
        )

        assertThat(
            BreakPolicy.calculateGapMinutes(blocks, minGapMinutes = BreakPolicy.MIN_QUALIFYING_BREAK_MINUTES)
        ).isEqualTo(30L)
    }

    @Test
    fun `calculateGapMinutes respects untilIndex and ignores running or overlapping blocks`() {
        val blocks = listOf(
            TimeBlock(workDayId = 1, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0)),
            TimeBlock(workDayId = 1, startTime = LocalTime.of(12, 30), endTime = LocalTime.of(15, 0)),
            TimeBlock(workDayId = 1, startTime = LocalTime.of(15, 15), endTime = null)
        )

        assertThat(BreakPolicy.calculateGapMinutes(blocks, untilIndex = 1)).isEqualTo(30L)
        assertThat(BreakPolicy.calculateGapMinutes(blocks)).isEqualTo(45L)
        assertThat(BreakPolicy.calculateGapMinutes(emptyList())).isEqualTo(0L)
    }
}
