package com.flex.domain.model

import com.flex.support.TestDates
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.YearMonth

class WorkTimeRuleExtensionsTest {

    @Test
    fun `effectiveDailyTarget returns matching rule minutes or settings fallback`() {
        val settings = Settings(dailyWorkMinutes = 426)
        val rules = listOf(
            WorkTimeRule(
                validFrom = YearMonth.of(2026, 10),
                dailyWorkMinutes = 360,
                monthlyWorkMinutes = 7200,
                workDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY)
            )
        )

        assertThat(rules.effectiveDailyTarget(TestDates.MONDAY, settings)).isEqualTo(360)
        assertThat(rules.effectiveDailyTarget(TestDates.MONDAY.minusMonths(1), settings)).isEqualTo(426)
        assertThat(emptyList<WorkTimeRule>().effectiveDailyTarget(TestDates.MONDAY, settings)).isEqualTo(426)
    }

    @Test
    fun `effectiveWorkDays returns matching rule workDays or DEFAULT_WORK_DAYS`() {
        val fourDayWeek = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY
        )
        val rules = listOf(
            WorkTimeRule(
                validFrom = YearMonth.of(2026, 10),
                dailyWorkMinutes = 360,
                monthlyWorkMinutes = 7200,
                workDays = fourDayWeek
            )
        )

        assertThat(rules.effectiveWorkDays(TestDates.FRIDAY)).isEqualTo(fourDayWeek)
        assertThat(rules.effectiveWorkDays(TestDates.FRIDAY.minusMonths(1))).isEqualTo(DEFAULT_WORK_DAYS)
        assertThat(emptyList<WorkTimeRule>().effectiveWorkDays(TestDates.FRIDAY)).isEqualTo(DEFAULT_WORK_DAYS)
    }
}
