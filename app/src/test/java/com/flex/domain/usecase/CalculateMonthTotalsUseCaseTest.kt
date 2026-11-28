package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.model.WorkTimeRule
import com.flex.support.TestDates
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class CalculateMonthTotalsUseCaseTest {

    private val useCase = CalculateMonthTotalsUseCase(CalculateDayWorkTimeUseCase())

    @Test
    fun `computes worked, credit, holiday, and target-to-date for current month`() {
        val month = YearMonth.of(2026, 10)
        val today = TestDates.FRIDAY // 2026-10-16
        val settings = Settings(dailyWorkMinutes = 420)

        val workDay = WorkDay(
            id = 1L,
            date = LocalDate.of(2026, 10, 5), // Monday
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            timeBlocks = listOf(
                TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 0), location = WorkLocation.OFFICE) // 8h = 480m - 30m break = 450m
            )
        )
        val vacationDay = WorkDay(
            id = 2L,
            date = LocalDate.of(2026, 10, 6), // Tuesday
            dayType = DayType.VACATION
        )
        val flexDay = WorkDay(
            id = 3L,
            date = LocalDate.of(2026, 10, 7), // Wednesday (does not count as worked credit)
            dayType = DayType.FLEX_DAY
        )

        val totals = useCase(
            month = month,
            daysForCalc = listOf(workDay, vacationDay, flexDay),
            settings = settings,
            workTimeRules = emptyList(),
            today = today,
            isCurrentOrPast = true
        )

        // Oct 2026 has 22 Mon-Fri days (Oct 1, 2, 5..9, 12..16, 19..23, 26..30).
        // Oct 3 is Saturday (Tag der Deutschen Einheit) -> not in Mo-Fri workDays.
        // Up to Oct 16: Oct 1, 2, 5..9, 12..16 = 12 workdays.
        assertThat(totals.actualWorkedMinutes).isEqualTo(450L)
        assertThat(totals.creditMinutes).isEqualTo(420L)
        assertThat(totals.holidayCreditMinutes).isEqualTo(0L)
        assertThat(totals.workedMinutes).isEqualTo(870L)
        assertThat(totals.targetMinutes).isEqualTo(22L * 420L)
        assertThat(totals.targetMinutesToDate).isEqualTo(12L * 420L)
    }

    @Test
    fun `includes holiday credit only on active workdays up to today`() {
        // May 2026: May 1 (Friday) is Tag der Arbeit
        val month = YearMonth.of(2026, 5)
        val today = LocalDate.of(2026, 5, 10)
        val settings = Settings(dailyWorkMinutes = 426)

        val totalsDefault = useCase(
            month = month,
            daysForCalc = emptyList(),
            settings = settings,
            workTimeRules = emptyList(),
            today = today,
            isCurrentOrPast = true
        )
        assertThat(totalsDefault.holidayCreditMinutes).isEqualTo(426L)

        // 4-day week Mon-Thu: May 1 (Friday) is not a workday -> no holiday credit
        val fourDayRule = WorkTimeRule(
            id = 1L,
            validFrom = month,
            dailyWorkMinutes = 480,
            monthlyWorkMinutes = 0,
            workDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY)
        )
        val totalsFourDay = useCase(
            month = month,
            daysForCalc = emptyList(),
            settings = settings,
            workTimeRules = listOf(fourDayRule),
            today = today,
            isCurrentOrPast = true
        )
        assertThat(totalsFourDay.holidayCreditMinutes).isEqualTo(0L)
    }

    @Test
    fun `future month sets targetMinutesToDate to zero and counts full month holidays`() {
        val month = YearMonth.of(2026, 12)
        val today = TestDates.FRIDAY // 2026-10-16
        val settings = Settings(dailyWorkMinutes = 400)

        val totals = useCase(
            month = month,
            daysForCalc = emptyList(),
            settings = settings,
            workTimeRules = emptyList(),
            today = today,
            isCurrentOrPast = false
        )

        // Dec 24 (Thu), Dec 25 (Fri), Dec 31 (Thu) are holidays in Hamburg -> 3 * 400m
        assertThat(totals.holidayCreditMinutes).isEqualTo(1200L)
        assertThat(totals.targetMinutesToDate).isEqualTo(0L)
    }

    @Test
    fun `business trip uses isBusinessTrip flag for net minutes`() {
        val month = YearMonth.of(2026, 10)
        val today = TestDates.FRIDAY
        val settings = Settings(dailyWorkMinutes = 420)
        val btDay = WorkDay(
            id = 1L,
            date = LocalDate.of(2026, 10, 8),
            dayType = DayType.BUSINESS_TRIP,
            location = WorkLocation.OFFICE,
            timeBlocks = listOf(
                // Business trip skips 5-min rounding (8:02..12:03 = 241m instead of 8:00..12:05 = 245m)
                TimeBlock(startTime = LocalTime.of(8, 2), endTime = LocalTime.of(12, 3), location = WorkLocation.OFFICE)
            )
        )

        val totals = useCase(
            month = month,
            daysForCalc = listOf(btDay),
            settings = settings,
            workTimeRules = emptyList(),
            today = today,
            isCurrentOrPast = true
        )

        assertThat(totals.actualWorkedMinutes).isEqualTo(241L)
    }

    @Test
    fun `weekend credit day with empty workTimeRules gives zero creditMinutes`() {
        val month = YearMonth.of(2026, 10)
        val saturdayVacation = WorkDay(
            id = 1L,
            date = LocalDate.of(2026, 10, 17), // Saturday
            dayType = DayType.VACATION
        )
        val sundaySick = WorkDay(
            id = 2L,
            date = LocalDate.of(2026, 10, 18), // Sunday
            dayType = DayType.SICK_DAY
        )

        val totals = useCase(
            month = month,
            daysForCalc = listOf(saturdayVacation, sundaySick),
            settings = Settings(dailyWorkMinutes = 420),
            workTimeRules = emptyList(),
            today = TestDates.FRIDAY,
            isCurrentOrPast = true
        )

        assertThat(totals.creditMinutes).isEqualTo(0L)
        assertThat(totals.workedMinutes).isEqualTo(0L)
    }

    @Test
    fun `credit day on public holiday does not double-credit with holidayCreditMinutes`() {
        val month = YearMonth.of(2026, 5)
        val holidayVacation = WorkDay(
            id = 1L,
            date = LocalDate.of(2026, 5, 1), // Friday, Tag der Arbeit
            dayType = DayType.VACATION
        )

        val totals = useCase(
            month = month,
            daysForCalc = listOf(holidayVacation),
            settings = Settings(dailyWorkMinutes = 426),
            workTimeRules = emptyList(),
            today = LocalDate.of(2026, 5, 10),
            isCurrentOrPast = true
        )

        assertThat(totals.creditMinutes).isEqualTo(0L)
        assertThat(totals.holidayCreditMinutes).isEqualTo(426L)
        assertThat(totals.workedMinutes).isEqualTo(426L)
    }

    @Test
    fun `mixed WorkTimeRule dates apply per-date daily target and workDays`() {
        val month = YearMonth.of(2026, 5)
        val janRule = WorkTimeRule(
            id = 1L,
            validFrom = YearMonth.of(2026, 1),
            dailyWorkMinutes = 420,
            monthlyWorkMinutes = 0,
            workDays = setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
            )
        )
        val mayRule = WorkTimeRule(
            id = 2L,
            validFrom = YearMonth.of(2026, 5),
            dailyWorkMinutes = 480,
            monthlyWorkMinutes = 0,
            workDays = setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY
            )
        )
        val mondayVacation = WorkDay(
            id = 1L,
            date = LocalDate.of(2026, 5, 4), // Monday (workday under May rule)
            dayType = DayType.VACATION
        )
        val fridayVacation = WorkDay(
            id = 2L,
            date = LocalDate.of(2026, 5, 8), // Friday (non-workday under May rule)
            dayType = DayType.VACATION
        )

        val totals = useCase(
            month = month,
            daysForCalc = listOf(mondayVacation, fridayVacation),
            settings = Settings(dailyWorkMinutes = 420),
            workTimeRules = listOf(janRule, mayRule),
            today = LocalDate.of(2026, 5, 10),
            isCurrentOrPast = true
        )

        // May 1 is Friday (non-workday under May rule) -> holidayCreditMinutes = 0
        // Monday vacation uses May rule 480m; Friday vacation excluded
        assertThat(totals.creditMinutes).isEqualTo(480L)
        assertThat(totals.holidayCreditMinutes).isEqualTo(0L)
        assertThat(totals.workedMinutes).isEqualTo(480L)
    }
}
