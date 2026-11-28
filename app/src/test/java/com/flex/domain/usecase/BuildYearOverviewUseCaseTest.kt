package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.YearClosing
import com.flex.support.TestDates
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class BuildYearOverviewUseCaseTest {

    private val useCase = BuildYearOverviewUseCase(CalculateDayWorkTimeUseCase())

    @Test
    fun `builds 365 heatmap entries and 12 month tiles for non-leap year`() {
        val currentMonth = YearMonth.from(TestDates.FRIDAY) // 2026-10
        val settings = Settings(dailyWorkMinutes = 426, settingsYear = 2026)

        val result = useCase(
            year = 2026,
            workDays = emptyList(),
            settings = settings,
            workTimeRules = emptyList(),
            closings = emptyList(),
            currentMonth = currentMonth
        )

        assertThat(result.heatmapEntries).hasSize(365)
        assertThat(result.monthTiles).hasSize(12)
        assertThat(result.monthTiles[9].yearMonth).isEqualTo(YearMonth.of(2026, 10))
        assertThat(result.monthTiles[9].isFuture).isFalse()
        assertThat(result.monthTiles[10].yearMonth).isEqualTo(YearMonth.of(2026, 11))
        assertThat(result.monthTiles[10].isFuture).isTrue()
        assertThat(result.summary.publicHolidayCount).isGreaterThan(0)
        assertThat(result.heatmapEntries[LocalDate.of(2026, 1, 1)]?.isPublicHoliday).isTrue()
    }

    @Test
    fun `aggregates work days, office vs home office counts, and excludes planned days`() {
        val currentMonth = YearMonth.from(TestDates.FRIDAY) // 2026-10
        val settings = Settings(dailyWorkMinutes = 420, settingsYear = 2026)

        val officeMajorityDay = WorkDay(
            id = 1L,
            date = LocalDate.of(2026, 10, 5),
            dayType = DayType.WORK,
            location = WorkLocation.HOME_OFFICE,
            timeBlocks = listOf(
                TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(13, 0), location = WorkLocation.OFFICE),
                TimeBlock(startTime = LocalTime.of(13, 30), endTime = LocalTime.of(16, 0), location = WorkLocation.HOME_OFFICE)
            )
        )
        val hoMajorityDay = WorkDay(
            id = 2L,
            date = LocalDate.of(2026, 10, 6),
            dayType = DayType.WORK,
            location = WorkLocation.HOME_OFFICE,
            timeBlocks = listOf(
                TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0), location = WorkLocation.HOME_OFFICE)
            )
        )
        val vacationDay = WorkDay(
            id = 3L,
            date = LocalDate.of(2026, 10, 7),
            dayType = DayType.VACATION
        )
        val plannedDay = WorkDay(
            id = 4L,
            date = LocalDate.of(2026, 10, 8),
            dayType = DayType.WORK,
            isPlanned = true,
            timeBlocks = listOf(
                TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(15, 0), location = WorkLocation.OFFICE)
            )
        )

        val result = useCase(
            year = 2026,
            workDays = listOf(officeMajorityDay, hoMajorityDay, vacationDay, plannedDay),
            settings = settings,
            workTimeRules = emptyList(),
            closings = emptyList(),
            currentMonth = currentMonth
        )

        assertThat(result.summary.totalWorkDays).isEqualTo(2)
        assertThat(result.summary.officeWorkDays).isEqualTo(1)
        assertThat(result.summary.homeOfficeWorkDays).isEqualTo(1)
        assertThat(result.summary.vacationDays).isEqualTo(1)

        val octTile = result.monthTiles[9]
        assertThat(octTile.workDays).isEqualTo(2)
        assertThat(octTile.officeDays).isEqualTo(1)
        assertThat(octTile.homeOfficeDays).isEqualTo(1)
        assertThat(octTile.vacationDays).isEqualTo(1)
    }

    @Test
    fun `uses closing specialVacationPaidOut and workTimeRule daily target`() {
        val currentMonth = YearMonth.from(TestDates.FRIDAY)
        val settings = Settings(dailyWorkMinutes = 426, settingsYear = 2026, specialVacationPaidOut = false)
        val closing = YearClosing(
            year = 2025,
            annualVacationDays = 30,
            carryOverVacationDays = 0,
            specialVacationDays = 0,
            specialVacationPaidOut = true,
            startFlextimeMinutes = 0,
            startOvertimeMinutes = 0,
            endFlextimeMinutes = 0,
            endOvertimeMinutes = 0,
            usedVacationDays = 0
        )
        val rule = WorkTimeRule(
            id = 1L,
            validFrom = YearMonth.of(2025, 1),
            dailyWorkMinutes = 480,
            monthlyWorkMinutes = 0,
            workDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY)
        )

        val result = useCase(
            year = 2025,
            workDays = emptyList(),
            settings = settings,
            workTimeRules = listOf(rule),
            closings = listOf(closing),
            currentMonth = currentMonth
        )

        assertThat(result.summary.specialVacationPaidOut).isTrue()
        val friday = LocalDate.of(2025, 1, 3)
        assertThat(result.heatmapEntries[friday]?.isScheduledWorkDay).isFalse()
        assertThat(result.heatmapEntries[friday]?.dailyTargetMinutes).isEqualTo(480)
    }

    @Test
    fun `calculateOfficeAndHoDays ignores negative duration time block`() {
        val currentMonth = YearMonth.from(TestDates.FRIDAY)
        val settings = Settings(dailyWorkMinutes = 420, settingsYear = 2026)
        val day = WorkDay(
            id = 1L,
            date = LocalDate.of(2026, 10, 5),
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            timeBlocks = listOf(
                TimeBlock(
                    startTime = LocalTime.of(8, 0),
                    endTime = LocalTime.of(10, 0),
                    location = WorkLocation.HOME_OFFICE
                ),
                TimeBlock(
                    startTime = LocalTime.of(17, 0),
                    endTime = LocalTime.of(9, 0),
                    location = WorkLocation.HOME_OFFICE
                ),
                TimeBlock(
                    startTime = LocalTime.of(10, 0),
                    endTime = LocalTime.of(10, 30),
                    location = WorkLocation.OFFICE
                )
            )
        )

        val result = useCase(
            year = 2026,
            workDays = listOf(day),
            settings = settings,
            workTimeRules = emptyList(),
            closings = emptyList(),
            currentMonth = currentMonth
        )

        // Valid HO = 120m >= valid Office = 30m (negative -480m block ignored)
        assertThat(result.summary.homeOfficeWorkDays).isEqualTo(1)
        assertThat(result.summary.officeWorkDays).isEqualTo(0)
    }
}
