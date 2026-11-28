package com.flex.domain.usecase

import com.flex.BaseUnitTest
import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.QuotaStatus
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.UpcomingEventType
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.model.WorkTimeRule
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class CalculateDashboardMetricsUseCaseTest : BaseUnitTest() {

    private lateinit var calculateDayWorkTime: CalculateDayWorkTimeUseCase
    private lateinit var useCase: CalculateDashboardMetricsUseCase

    @BeforeEach
    override fun setUp() {
        super.setUp()
        calculateDayWorkTime = CalculateDayWorkTimeUseCase()
        useCase = CalculateDashboardMetricsUseCase(calculateDayWorkTime)
    }

    @Test
    fun `calculateForecast returns success message when quota is met`() {
        val quotaStatus = QuotaStatus(
            officeDays = 10,
            remainingWorkDays = 10,
            daysQuotaMet = true,
            percentQuotaMet = true
        )

        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = emptyList()
        )

        assertThat(forecast.isQuotaMet).isTrue()
        assertThat(forecast.quotaPacingText).contains("bereits erfüllt")
    }

    @Test
    fun `calculateForecast includes planned office days and shows projected quota success`() {
        val actualQuota = QuotaStatus(
            officeDays = 3,
            remainingWorkDays = 15,
            daysQuotaMet = false,
            percentQuotaMet = false
        )
        val plannedDay1 = WorkDay(
            date = LocalDate.of(2026, 10, 20),
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            isPlanned = true
        )
        val plannedDay2 = WorkDay(
            date = LocalDate.of(2026, 10, 21),
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            isPlanned = true
        )
        val plannedDay3 = WorkDay(
            date = LocalDate.of(2026, 10, 22),
            dayType = DayType.WORK,
            location = WorkLocation.HOME_OFFICE,
            isPlanned = true
        )
        val projectedQuota = QuotaStatus(
            officeDays = 5,
            homeOfficeDays = 1,
            remainingWorkDays = 15,
            daysQuotaMet = true, // Quota min days is 5
            percentQuotaMet = false
        )

        val forecast = useCase.calculateForecast(
            actualQuota = actualQuota,
            projectedQuota = projectedQuota,
            effectiveQuotaMinDays = 5,
            monthWorkDays = listOf(plannedDay1, plannedDay2, plannedDay3)
        )

        assertThat(forecast.isQuotaMet).isFalse()
        assertThat(forecast.isProjectedQuotaMet).isTrue()
        assertThat(forecast.plannedOfficeDays).isEqualTo(2)
        assertThat(forecast.plannedHomeOfficeDays).isEqualTo(1)
        assertThat(forecast.projectedOfficeDays).isEqualTo(5)
        assertThat(forecast.projectedQuotaText).contains("Mit 2 geplanten Büro-Tagen wird das Ziel am Monatsende erreicht")
    }

    @Test
    fun `calculateForecast includes planned office days when projected quota is still not met`() {
        val actualQuota = QuotaStatus(
            officeDays = 2,
            remainingWorkDays = 10,
            daysQuotaMet = false
        )
        val plannedDay1 = WorkDay(
            date = LocalDate.of(2026, 10, 20),
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            isPlanned = true
        )
        val projectedQuota = QuotaStatus(
            officeDays = 3,
            remainingWorkDays = 10,
            daysQuotaMet = false
        )

        val forecast = useCase.calculateForecast(
            actualQuota = actualQuota,
            projectedQuota = projectedQuota,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(plannedDay1)
        )

        assertThat(forecast.isQuotaMet).isFalse()
        assertThat(forecast.isProjectedQuotaMet).isFalse()
        assertThat(forecast.plannedOfficeDays).isEqualTo(1)
        assertThat(forecast.projectedOfficeDays).isEqualTo(3)
        assertThat(forecast.projectedQuotaText).contains("Inkl. 1 geplanten Tagen: 3 / 8 Tage. Es fehlen noch 5 Büro-Tage bis zum Ziel.")
    }

    @Test
    fun `calculateForecast calculates pacing when quota is not yet met`() {
        val quotaStatus = QuotaStatus(
            officeDays = 4,
            remainingWorkDays = 12,
            daysQuotaMet = false,
            percentQuotaMet = false
        )

        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = emptyList()
        )

        assertThat(forecast.isQuotaMet).isFalse()
        assertThat(forecast.quotaPacingText).contains("Noch 4 Büro-Tage")
        assertThat(forecast.quotaPacingText).contains("12 offenen Arbeitstagen")
        assertThat(forecast.quotaPacingText).contains("alle 3 Tage")
    }

    @Test
    fun `calculateForecast warns when remaining days are insufficient`() {
        val quotaStatus = QuotaStatus(
            officeDays = 2,
            remainingWorkDays = 3,
            daysQuotaMet = false,
            percentQuotaMet = false
        )

        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = emptyList()
        )

        assertThat(forecast.isQuotaMet).isFalse()
        assertThat(forecast.quotaPacingText).contains("Achtung")
        assertThat(forecast.quotaPacingText).contains("Noch 6 Büro-Tage nötig")
        assertThat(forecast.quotaPacingText).contains("nur noch 3 Arbeitstage")
    }

    @Test
    fun `calculateForecast calculates projected flextime based on daily average`() {
        // 2 worked days with 9h gross -> 30m break = 8h 30m (510m) net each, target 480m -> +30m/day
        val day1 = WorkDay(
            date = LocalDate.of(2026, 10, 1),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(17, 0)))
        )
        val day2 = WorkDay(
            date = LocalDate.of(2026, 10, 2),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(17, 0)))
        )
        val quotaStatus = QuotaStatus(
            officeDays = 2,
            remainingWorkDays = 18,
            daysQuotaMet = false
        )

        // currentMonthFlexDelta = 2 * 30m = +60m, avgDailyDelta = +30m, remaining = 18 -> +60 + 540 = +600m (+10h 0min)
        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(day1, day2),
            settings = Settings(dailyWorkMinutes = 480)
        )

        assertThat(forecast.projectedFlextimeText).isNotNull()
        assertThat(forecast.projectedFlextimeText).contains("+10h 0min")
    }

    @Test
    fun `calculateForecast projectedFlextimeText is unaffected by weekday public holiday`() {
        // May 2026: 2026-05-01 is Tag der Arbeit (Friday); 20 remaining Mo-Fri workdays minus 2 worked = 18
        val day1 = WorkDay(
            date = LocalDate.of(2026, 5, 4),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(17, 0)))
        )
        val day2 = WorkDay(
            date = LocalDate.of(2026, 5, 5),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(17, 0)))
        )
        val quotaStatus = QuotaStatus(officeDays = 2, remainingWorkDays = 18, daysQuotaMet = false)

        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(day1, day2),
            settings = Settings(dailyWorkMinutes = 480)
        )

        assertThat(forecast.projectedFlextimeText).contains("+10h 0min")
    }

    @Test
    fun `calculateForecast projectedFlextimeText is zero when working exact target with holiday`() {
        val day1 = WorkDay(
            date = LocalDate.of(2026, 5, 4),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 30)))
        )
        val day2 = WorkDay(
            date = LocalDate.of(2026, 5, 5),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 30)))
        )
        val quotaStatus = QuotaStatus(officeDays = 2, remainingWorkDays = 18, daysQuotaMet = false)

        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(day1, day2),
            settings = Settings(dailyWorkMinutes = 480)
        )

        assertThat(forecast.projectedFlextimeText).contains("+0h 0min")
    }

    @Test
    fun `calculateForecast projectedFlextimeText preserves currentMonthFlexDelta from FLEX_DAY and VACATION`() {
        val work1 = WorkDay(
            date = LocalDate.of(2026, 10, 1),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(17, 0)))
        )
        val work2 = WorkDay(
            date = LocalDate.of(2026, 10, 2),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(17, 0)))
        )
        val vacation = WorkDay(date = LocalDate.of(2026, 10, 5), dayType = DayType.VACATION)
        val flexDay = WorkDay(date = LocalDate.of(2026, 10, 6), dayType = DayType.FLEX_DAY)
        val quotaStatus = QuotaStatus(officeDays = 2, remainingWorkDays = 15, daysQuotaMet = false)

        // currentMonthFlexDelta = (30 + 30) - 480 = -420m; avgDailyDelta = +30m -> -420 + 15*30 = +30m
        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(work1, work2, vacation, flexDay),
            settings = Settings(dailyWorkMinutes = 480)
        )

        assertThat(forecast.projectedFlextimeText).contains("+0h 30min")
    }

    @Test
    fun `calculateForecast projectedFlextimeText handles SATURDAY_BONUS, BUSINESS_TRIP and WorkTimeRule`() {
        val rule = WorkTimeRule(
            id = 1L,
            validFrom = YearMonth.of(2026, 10),
            dailyWorkMinutes = 360,
            monthlyWorkMinutes = 7200,
            workDays = setOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY
            )
        )
        // Thu BUSINESS_TRIP: 08:00-15:02 = 422m unrounded gross - 30m break = 392m net (392 - 360 = +32m)
        val businessTrip = WorkDay(
            date = LocalDate.of(2026, 10, 1),
            dayType = DayType.BUSINESS_TRIP,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(15, 2)))
        )
        // Sat SATURDAY_BONUS: 240m net -> +240m flex delta, excluded from scheduledWorkedDays
        val saturdayBonus = WorkDay(
            date = LocalDate.of(2026, 10, 10),
            dayType = DayType.SATURDAY_BONUS,
            timeBlocks = listOf(
                TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0), isDuration = true)
            )
        )
        val quotaStatus = QuotaStatus(officeDays = 1, remainingWorkDays = 10, daysQuotaMet = false)

        // currentMonthFlexDelta = 32 + 240 = 272m; avgDailyDelta = 32m -> 272 + 10*32 = +592m (+9h 52min)
        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(businessTrip, saturdayBonus),
            settings = Settings(dailyWorkMinutes = 480),
            workTimeRules = listOf(rule)
        )

        assertThat(forecast.projectedFlextimeText).contains("+9h 52min")
    }

    @Test
    fun `calculateForecast projectedFlextimeText ignores isPlanned days and returns null when no actual work days`() {
        val plannedWork = WorkDay(
            date = LocalDate.of(2026, 10, 5),
            dayType = DayType.WORK,
            isPlanned = true,
            timeBlocks = listOf(
                TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 0), isDuration = true)
            )
        )
        val quotaStatus = QuotaStatus(officeDays = 0, remainingWorkDays = 10, daysQuotaMet = false)

        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(plannedWork),
            settings = Settings(dailyWorkMinutes = 480)
        )

        assertThat(forecast.projectedFlextimeText).isNull()
    }

    @Test
    fun `calculateForecast projectedFlextimeText handles negative average delta`() {
        // 08:00-15:30 = 450m gross -> 30m break = 420m net; target 480m -> -60m/day
        val day1 = WorkDay(
            date = LocalDate.of(2026, 10, 1),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(15, 30)))
        )
        val day2 = WorkDay(
            date = LocalDate.of(2026, 10, 2),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(15, 30)))
        )
        val quotaStatus = QuotaStatus(officeDays = 2, remainingWorkDays = 3, daysQuotaMet = false)

        // -120 + 3 * (-60) = -300m (-5h 0min)
        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(day1, day2),
            settings = Settings(dailyWorkMinutes = 480)
        )

        assertThat(forecast.projectedFlextimeText).contains("-5h 0min")
    }

    @Test
    fun `calculateForecast projectedFlextimeText returns null when remainingWorkDays is zero`() {
        val day1 = WorkDay(
            date = LocalDate.of(2026, 10, 1),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(17, 0)))
        )
        val quotaStatus = QuotaStatus(
            officeDays = 1,
            remainingWorkDays = 0,
            daysQuotaMet = false
        )

        val forecast = useCase.calculateForecast(
            quotaStatus = quotaStatus,
            effectiveQuotaMinDays = 8,
            monthWorkDays = listOf(day1),
            settings = Settings(dailyWorkMinutes = 480)
        )

        assertThat(forecast.projectedFlextimeText).isNull()
    }

    @Test
    fun `calculateUpcomingEvents finds future vacation, flex days, and holidays`() {
        val today = LocalDate.of(2026, 10, 12)
        val year = 2026

        val pastVacation = WorkDay(date = LocalDate.of(2026, 10, 5), dayType = DayType.VACATION)
        val futureVacation1 = WorkDay(date = LocalDate.of(2026, 10, 26), dayType = DayType.VACATION, isPlanned = true)
        val futureVacation2 = WorkDay(date = LocalDate.of(2026, 10, 27), dayType = DayType.VACATION, isPlanned = true)
        val futureVacation3 = WorkDay(date = LocalDate.of(2026, 10, 28), dayType = DayType.VACATION, isPlanned = true)
        val futureFlexDay = WorkDay(date = LocalDate.of(2026, 10, 16), dayType = DayType.FLEX_DAY, isPlanned = true)

        val events = useCase.calculateUpcomingEvents(
            today = today,
            yearDays = listOf(pastVacation, futureVacation1, futureVacation2, futureVacation3, futureFlexDay),
            year = year
        )

        assertThat(events).isNotEmpty()
        // First should be FlexDay on 16. Oct
        val flexEvent = events.find { it.eventType == UpcomingEventType.FLEX_DAY }
        assertThat(flexEvent).isNotNull()
        assertThat(flexEvent?.date).isEqualTo(LocalDate.of(2026, 10, 16))

        // Vacation block should be grouped
        val vacationEvent = events.find { it.eventType == UpcomingEventType.VACATION }
        assertThat(vacationEvent).isNotNull()
        assertThat(vacationEvent?.date).isEqualTo(LocalDate.of(2026, 10, 26))
        assertThat(vacationEvent?.endDate).isEqualTo(LocalDate.of(2026, 10, 28))
        assertThat(vacationEvent?.daysCount).isEqualTo(3)

        // Holiday (e.g. Reformationstag on 31. Oct)
        val holidayEvent = events.find { it.eventType == UpcomingEventType.PUBLIC_HOLIDAY }
        assertThat(holidayEvent).isNotNull()
    }

    @Test
    fun `calculateWorkHabits averages start time, end time, net minutes and break`() {
        val day1 = WorkDay(
            date = LocalDate.of(2026, 10, 1),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 30)))
        )
        val day2 = WorkDay(
            date = LocalDate.of(2026, 10, 2),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(9, 0), endTime = LocalTime.of(17, 30)))
        )

        val habits = useCase.calculateWorkHabits(listOf(day1, day2))

        // Avg start: (8:00 + 9:00) / 2 = 8:30
        assertThat(habits.avgStartTime).isEqualTo(LocalTime.of(8, 30))
        // Avg end: (16:30 + 17:30) / 2 = 17:00
        assertThat(habits.avgEndTime).isEqualTo(LocalTime.of(17, 0))
        // Net: 8h = 480m
        assertThat(habits.avgNetMinutes).isEqualTo(480L)
        // Break: 30m
        assertThat(habits.avgBreakMinutes).isEqualTo(30L)
    }

    @Test
    fun `calculateAbsenceSummary counts all absence types in year`() {
        val days = listOf(
            WorkDay(date = LocalDate.of(2026, 1, 5), dayType = DayType.VACATION),
            WorkDay(date = LocalDate.of(2026, 1, 6), dayType = DayType.VACATION),
            WorkDay(date = LocalDate.of(2026, 2, 10), dayType = DayType.SPECIAL_VACATION),
            WorkDay(date = LocalDate.of(2026, 3, 15), dayType = DayType.FLEX_DAY),
            WorkDay(date = LocalDate.of(2026, 4, 20), dayType = DayType.SICK_DAY),
            WorkDay(date = LocalDate.of(2026, 5, 25), dayType = DayType.BUSINESS_TRIP)
        )

        val summary = useCase.calculateAbsenceSummary(days)

        assertThat(summary.vacationDays).isEqualTo(2)
        assertThat(summary.specialVacationDays).isEqualTo(1)
        assertThat(summary.flexDays).isEqualTo(1)
        assertThat(summary.sickDays).isEqualTo(1)
        assertThat(summary.businessTripDays).isEqualTo(1)
    }

    @Test
    fun `calculateCurrentWeekStatus computes worked hours and office vs home office days`() {
        val today = LocalDate.of(2026, 10, 14) // Wednesday
        val mon = WorkDay(
            date = LocalDate.of(2026, 10, 12),
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 30), location = WorkLocation.OFFICE))
        )
        val tue = WorkDay(
            date = LocalDate.of(2026, 10, 13),
            dayType = DayType.WORK,
            location = WorkLocation.HOME_OFFICE,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 30), location = WorkLocation.HOME_OFFICE))
        )
        val wed = WorkDay(
            date = LocalDate.of(2026, 10, 14),
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            timeBlocks = listOf(TimeBlock(startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 30), location = WorkLocation.OFFICE))
        )

        val status = useCase.calculateCurrentWeekStatus(
            today = today,
            yearDays = listOf(mon, tue, wed),
            settings = Settings(dailyWorkMinutes = 480)
        )

        assertThat(status.workedMinutes).isEqualTo(480L * 3) // 24h = 1440m
        assertThat(status.targetMinutes).isEqualTo(2400L) // 40h = 2400m
        assertThat(status.officeDays).isEqualTo(2)
        assertThat(status.homeOfficeDays).isEqualTo(1)
    }

    @Test
    fun `calculateCurrentWeekStatus calculates targetMinutes using WorkTimeRule for each day in week`() {
        // Given: KW 42 in October 2026 (Mon 2026-10-12 .. Sun 2026-10-18)
        val today = LocalDate.of(2026, 10, 14) // Wednesday
        val rule = WorkTimeRule(
            id = 1,
            validFrom = YearMonth.of(2026, 10),
            dailyWorkMinutes = 324, // 5h 24m
            monthlyWorkMinutes = 7047,
            workDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        )

        // When
        val status = useCase.calculateCurrentWeekStatus(
            today = today,
            yearDays = emptyList(),
            settings = Settings(dailyWorkMinutes = 426), // 7h 6m fallback
            workTimeRules = listOf(rule)
        )

        // Then: 5 days * 324m = 1620m (27h 0m), not 5 * 426 = 2130m (35h 30m)
        assertThat(status.targetMinutes).isEqualTo(1620L)
    }

    @Test
    fun `calculateCurrentWeekStatus respects custom workDays like 4-day week in WorkTimeRule`() {
        // Given: 4-day week (Tue..Fri), 5h per day = 300 min
        val today = LocalDate.of(2026, 1, 14) // Wednesday
        val rule = WorkTimeRule(
            id = 1,
            validFrom = YearMonth.of(2026, 1),
            dailyWorkMinutes = 300, // 5h 0m
            monthlyWorkMinutes = 5220,
            workDays = setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        )

        // When
        val status = useCase.calculateCurrentWeekStatus(
            today = today,
            yearDays = emptyList(),
            settings = Settings(dailyWorkMinutes = 426),
            workTimeRules = listOf(rule)
        )

        // Then: 4 days * 300m = 1200m (20h 0m)
        assertThat(status.targetMinutes).isEqualTo(1200L)
    }

    @Test
    fun `calculateCurrentWeekStatus handles mid-week month transition with different rules`() {
        // Given: Week spanning September and October 2026 (KW 40: Mon 2026-09-28 .. Sun 2026-10-04)
        // Mon 28, Tue 29, Wed 30 are in September (Rule: 426m = 7h 6m)
        // Thu 01, Fri 02 are in October (Rule: 324m = 5h 24m)
        val today = LocalDate.of(2026, 10, 1) // Thursday
        val sepRule = WorkTimeRule(
            id = 1,
            validFrom = YearMonth.of(2026, 8),
            dailyWorkMinutes = 426,
            monthlyWorkMinutes = 9266,
            workDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        )
        val octRule = WorkTimeRule(
            id = 2,
            validFrom = YearMonth.of(2026, 10),
            dailyWorkMinutes = 324,
            monthlyWorkMinutes = 7047,
            workDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        )

        // When
        val status = useCase.calculateCurrentWeekStatus(
            today = today,
            yearDays = emptyList(),
            settings = Settings(dailyWorkMinutes = 480),
            workTimeRules = listOf(sepRule, octRule)
        )

        // Then: 3 days * 426m (Mon, Tue, Wed) + 2 days * 324m (Thu, Fri) = 1278 + 648 = 1926m (32h 6m)
        assertThat(status.targetMinutes).isEqualTo(1926L)
    }

    @Test
    fun `calculateCurrentWeekStatus handles mid-week month transition with different workDays`() {
        // Given: KW 14 in 2026 (Mon 2026-03-30 .. Sun 2026-04-05)
        // March: 5-day week (Mon..Fri), 240m -> Mon 30, Tue 31 = 2 days * 240m = 480m
        // April: 4-day week (Tue..Fri), 300m -> Wed 01, Thu 02 = 2 days * 300m = 600m (Fri 03 is Karfreitag)
        val today = LocalDate.of(2026, 4, 2) // Thursday
        val marchRule = WorkTimeRule(
            id = 1,
            validFrom = YearMonth.of(2026, 3),
            dailyWorkMinutes = 240,
            monthlyWorkMinutes = 5220,
            workDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        )
        val aprilRule = WorkTimeRule(
            id = 2,
            validFrom = YearMonth.of(2026, 4),
            dailyWorkMinutes = 300,
            monthlyWorkMinutes = 5220,
            workDays = setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        )

        // When
        val status = useCase.calculateCurrentWeekStatus(
            today = today,
            yearDays = emptyList(),
            settings = Settings(dailyWorkMinutes = 426),
            workTimeRules = listOf(marchRule, aprilRule)
        )

        // Then: 2 * 240m + 2 * 300m = 480 + 600 = 1080m (18h 0m, Karfreitag excluded)
        assertThat(status.targetMinutes).isEqualTo(1080L)
    }

    @Test
    fun `calculateCurrentWeekStatus excludes public holidays from weekly target`() {
        // Easter Monday 2026-04-06 is a public holiday in week 2026-04-06 .. 2026-04-12
        val today = LocalDate.of(2026, 4, 8) // Wednesday

        val status = useCase.calculateCurrentWeekStatus(
            today = today,
            yearDays = emptyList(),
            settings = Settings(dailyWorkMinutes = 426)
        )

        // 4 work days (Tue-Fri) * 426m = 1704m (Monday excluded)
        assertThat(status.targetMinutes).isEqualTo(4L * 426L)
    }

    @Test
    fun `calculateUpcomingEvents in December includes next year holidays`() {
        val today = LocalDate.of(2026, 12, 28)

        val events = useCase.calculateUpcomingEvents(
            today = today,
            yearDays = emptyList(),
            year = 2026
        )

        val neujahr = events.find { it.date == LocalDate.of(2027, 1, 1) }
        assertThat(neujahr).isNotNull()
        assertThat(neujahr?.title).isEqualTo("Neujahr")
        assertThat(neujahr?.eventType).isEqualTo(UpcomingEventType.PUBLIC_HOLIDAY)
    }
}
