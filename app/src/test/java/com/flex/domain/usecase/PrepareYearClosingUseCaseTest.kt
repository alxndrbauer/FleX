package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime

class PrepareYearClosingUseCaseTest {

    private val clock = fixedClock(TestDates.FRIDAY, LocalTime.of(12, 0))
    private val calculateFlextime = CalculateFlextimeUseCase(CalculateDayWorkTimeUseCase())
    private val useCase = PrepareYearClosingUseCase(calculateFlextime, clock)

    @Test
    fun `preview calculates used and remaining vacation days and flextime balances`() {
        val settings = Settings(
            settingsYear = 2026,
            annualVacationDays = 30,
            carryOverVacationDays = 5,
            dailyWorkMinutes = 420,
            initialFlextimeMinutes = 60,
            initialOvertimeMinutes = 30
        )
        val workDays = listOf(
            WorkDay(id = 1L, date = LocalDate.of(2026, 3, 2), dayType = DayType.VACATION),
            WorkDay(id = 2L, date = LocalDate.of(2026, 3, 3), dayType = DayType.VACATION),
            // Planned vacation must be excluded
            WorkDay(id = 3L, date = LocalDate.of(2026, 12, 21), dayType = DayType.VACATION, isPlanned = true),
            // 1 workday of 8h30m = 510m - 30m break = 480m (+60m flextime over 420m target)
            WorkDay(
                id = 4L,
                date = LocalDate.of(2026, 3, 4),
                dayType = DayType.WORK,
                location = WorkLocation.OFFICE,
                timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 30)))
            )
        )

        val preview = useCase.preview(workDays, settings, emptyList())

        assertThat(preview.sourceYear).isEqualTo(2026)
        assertThat(preview.targetYear).isEqualTo(2027)
        assertThat(preview.usedVacationDays).isEqualTo(2)
        assertThat(preview.remainingVacationDays).isEqualTo(33)
        assertThat(preview.currentAnnualVacationDays).isEqualTo(30)
        assertThat(preview.flextimeMinutes).isEqualTo(120L)
        assertThat(preview.overtimeMinutes).isEqualTo(30L)
    }

    @Test
    fun `prepare constructs YearClosing and next year Settings`() {
        val settings = Settings(
            settingsYear = 2026,
            annualVacationDays = 30,
            carryOverVacationDays = 2,
            specialVacationDays = 1,
            specialVacationPaidOut = true,
            dailyWorkMinutes = 420,
            initialFlextimeMinutes = 100,
            initialOvertimeMinutes = 20
        )
        val workDays = listOf(
            WorkDay(id = 1L, date = LocalDate.of(2026, 5, 4), dayType = DayType.VACATION)
        )

        val prepared = useCase.prepare(
            workDays = workDays,
            settings = settings,
            workTimeRules = emptyList(),
            carryOverDays = 10, // manual override (calculated remaining = 31)
            annualDays = 28
        )

        assertThat(prepared.closing.year).isEqualTo(2026)
        assertThat(prepared.closing.usedVacationDays).isEqualTo(1)
        assertThat(prepared.closing.carryOverToNextYearManual).isTrue()
        assertThat(prepared.closing.startFlextimeMinutes).isEqualTo(100)
        assertThat(prepared.closing.endFlextimeMinutes).isEqualTo(100)
        assertThat(prepared.closing.startOvertimeMinutes).isEqualTo(20)
        assertThat(prepared.closing.endOvertimeMinutes).isEqualTo(20)
        assertThat(prepared.closing.closedAt).isEqualTo(clock.millis())

        assertThat(prepared.newSettings.settingsYear).isEqualTo(2027)
        assertThat(prepared.newSettings.carryOverVacationDays).isEqualTo(10)
        assertThat(prepared.newSettings.annualVacationDays).isEqualTo(28)
        assertThat(prepared.newSettings.specialVacationDays).isEqualTo(0)
        assertThat(prepared.newSettings.specialVacationPaidOut).isFalse()
        assertThat(prepared.newSettings.initialFlextimeMinutes).isEqualTo(100)
        assertThat(prepared.newSettings.initialOvertimeMinutes).isEqualTo(20)
    }
}
