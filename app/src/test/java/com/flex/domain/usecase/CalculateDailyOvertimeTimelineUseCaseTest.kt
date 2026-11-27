package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.support.TestDates
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalTime

class CalculateDailyOvertimeTimelineUseCaseTest {

    private lateinit var useCase: CalculateDailyOvertimeTimelineUseCase

    @BeforeEach
    fun setUp() {
        useCase = CalculateDailyOvertimeTimelineUseCase(
            CalculateFlextimeUseCase(CalculateDayWorkTimeUseCase())
        )
    }

    @Test
    fun `timeline tracks overtime earned on saturday bonus and consumed on overtime day`() {
        val settings = Settings(
            dailyWorkMinutes = 420,
            initialFlextimeMinutes = 60,
            initialOvertimeMinutes = 100
        )
        val priorDay = WorkDay(
            date = TestDates.MONTH_START,
            dayType = DayType.WORK,
            timeBlocks = listOf(
                TimeBlock(workDayId = 1, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(15, 30), isDuration = true, location = WorkLocation.OFFICE)
            )
        )
        val saturdayBonus = WorkDay(
            date = TestDates.SATURDAY,
            dayType = DayType.SATURDAY_BONUS,
            timeBlocks = listOf(
                TimeBlock(workDayId = 2, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(13, 0), isDuration = true, location = WorkLocation.OFFICE)
            )
        )
        val overtimeDay = WorkDay(
            date = TestDates.MONDAY,
            dayType = DayType.OVERTIME_DAY
        )

        val timeline = useCase(
            previousDays = listOf(priorDay),
            monthDays = listOf(overtimeDay, saturdayBonus), // intentionally unsorted
            settings = settings,
            workTimeRules = emptyList()
        )

        // Prior day: +30 flextime -> base = 60 + 30 = 90, overtimeAtStart = 100
        assertThat(timeline.baseFlextimeMinutes).isEqualTo(90L)
        assertThat(timeline.overtimeAtStart).isEqualTo(100L)

        // Saturday bonus: 240 min net -> +240 flextime, +120 overtime => overtime = 220
        assertThat(timeline.dailyFlextimeByDate[TestDates.SATURDAY]).isEqualTo(240L)
        assertThat(timeline.overtimeAfterDate[TestDates.SATURDAY]).isEqualTo(220L)
        assertThat(timeline.cumulativeFlextimeByDate[TestDates.SATURDAY]).isEqualTo(330L)

        // Monday overtime day: target 420, available 220 -> covers 220, flextime -200, overtime -> 0
        assertThat(timeline.overtimeMinutesBefore(TestDates.MONDAY)).isEqualTo(220L)
        assertThat(timeline.dailyFlextimeByDate[TestDates.MONDAY]).isEqualTo(-200L)
        assertThat(timeline.overtimeAfterDate[TestDates.MONDAY]).isEqualTo(0L)
        assertThat(timeline.cumulativeFlextimeByDate[TestDates.MONDAY]).isEqualTo(130L)

        // Before first day in month returns overtimeAtStart
        assertThat(timeline.overtimeMinutesBefore(TestDates.FRIDAY)).isEqualTo(100L)
    }
}
