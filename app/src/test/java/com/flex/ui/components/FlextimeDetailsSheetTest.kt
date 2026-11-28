package com.flex.ui.components

import com.flex.domain.model.DayType
import com.flex.ui.model.toUi
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class FlextimeDetailsSheetTest {

    @Test
    fun `calculateDailyHeaderIsPositive reflects negative and non-negative dayDiff`() {
        assertThat(calculateDailyHeaderIsPositive(dayDiff = -45L)).isFalse()
        assertThat(calculateDailyHeaderIsPositive(dayDiff = 0L)).isTrue()
        assertThat(calculateDailyHeaderIsPositive(dayDiff = 30L)).isTrue()
    }

    @Test
    fun `formatDailyCalcExplanation rounds Saturday bonus with roundToLong`() {
        val oddSmall = FlextimeDetailsSheetContent.Daily(
            selectedDate = LocalDate.of(2026, 10, 17),
            isToday = false,
            isLive = false,
            netMinutes = 5L,
            targetMinutes = 0L,
            hasCompletedBlocks = true,
            selectedDayType = DayType.SATURDAY_BONUS,
            baseMinutes = 0L,
            totalMinutes = 0L,
            currentTotalMinutes = 0L
        )
        val explanationSmall = formatDailyCalcExplanation(oddSmall, isNotStartedToday = false, dayDiff = 0L)
        assertThat(explanationSmall).contains("5m Netto + 50% Bonus (3m) = 8m")

        val oddLarge = oddSmall.copy(netMinutes = 425L)
        val explanationLarge = formatDailyCalcExplanation(oddLarge, isNotStartedToday = false, dayDiff = 0L)
        assertThat(explanationLarge).contains("7h 05m Netto + 50% Bonus (3h 33m) = 10h 38m")
    }

    @Test
    fun `formatDailyCalcExplanation uses DayType toUi label for neutral days`() {
        listOf(DayType.VACATION, DayType.SPECIAL_VACATION, DayType.SICK_DAY).forEach { type ->
            val data = FlextimeDetailsSheetContent.Daily(
                selectedDate = LocalDate.of(2026, 10, 16),
                isToday = false,
                isLive = false,
                netMinutes = 0L,
                targetMinutes = 480L,
                hasCompletedBlocks = false,
                selectedDayType = type,
                baseMinutes = 0L,
                totalMinutes = 0L,
                currentTotalMinutes = 0L
            )
            val explanation = formatDailyCalcExplanation(data, isNotStartedToday = false, dayDiff = 0L)
            assertThat(explanation).startsWith("${type.toUi().label}:")
        }
    }
}
