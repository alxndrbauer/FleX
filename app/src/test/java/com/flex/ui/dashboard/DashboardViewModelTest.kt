package com.flex.ui.dashboard

import com.flex.BaseUnitTest
import com.flex.MainDispatcherExtension
import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.domain.model.QuotaRule
import com.flex.domain.model.QuotaStatus
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.flex.domain.usecase.CalculateQuotaUseCase
import com.flex.domain.usecase.GetMonthWorkDaysUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.kotlin.any
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalDate
import java.time.YearMonth

@ExtendWith(MainDispatcherExtension::class)
@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest : BaseUnitTest() {

    @Mock
    private lateinit var getMonthWorkDays: GetMonthWorkDaysUseCase

    @Mock
    private lateinit var getSettings: GetSettingsUseCase

    @Mock
    private lateinit var workDayRepository: WorkDayRepository

    @Mock
    private lateinit var settingsRepository: SettingsRepository

    @Mock
    private lateinit var calculateQuota: CalculateQuotaUseCase

    @Mock
    private lateinit var calculateFlextime: CalculateFlextimeUseCase

    private lateinit var viewModel: DashboardViewModel

    @BeforeEach
    override fun setUp() {
        super.setUp()
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(emptyList()))
        whenever(getSettings()).thenReturn(flowOf(Settings()))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(emptyList()))
        whenever(settingsRepository.getWorkTimeRules()).thenReturn(flowOf(emptyList()))
        whenever(workDayRepository.getWorkDaysForYear(any())).thenReturn(flowOf(emptyList()))
        whenever(calculateQuota(any(), any(), any(), any(), any(), any())).thenReturn(QuotaStatus())
        whenever(calculateFlextime(any(), any(), any(), any())).thenReturn(FlextimeBalance())
    }

    private fun createViewModel(): DashboardViewModel {
        return DashboardViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateQuota, calculateFlextime,
            clock = fixedClock()
        )
    }

    @Test
    fun `initial state uses current year and current yearMonth`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val currentYear = TestDates.FRIDAY.year
        val currentYearMonth = YearMonth.from(TestDates.FRIDAY)

        assertThat(viewModel.uiState.value.selectedYear).isEqualTo(currentYear)
        assertThat(viewModel.uiState.value.selectedYearMonth).isEqualTo(currentYearMonth)
    }

    @Test
    fun `previousYear decrements selectedYear and updates selectedYearMonth`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val initialYear = viewModel.uiState.value.selectedYear
        val initialMonth = viewModel.uiState.value.selectedYearMonth.monthValue

        viewModel.previousYear()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedYear).isEqualTo(initialYear - 1)
        assertThat(viewModel.uiState.value.selectedYearMonth).isEqualTo(YearMonth.of(initialYear - 1, initialMonth))
    }

    @Test
    fun `nextYear increments selectedYear and updates selectedYearMonth`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val initialYear = viewModel.uiState.value.selectedYear
        val initialMonth = viewModel.uiState.value.selectedYearMonth.monthValue

        viewModel.nextYear()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedYear).isEqualTo(initialYear + 1)
        assertThat(viewModel.uiState.value.selectedYearMonth).isEqualTo(YearMonth.of(initialYear + 1, initialMonth))
    }

    @Test
    fun `selectYear sets selectedYear directly`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val initialMonth = viewModel.uiState.value.selectedYearMonth.monthValue

        viewModel.selectYear(2025)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedYear).isEqualTo(2025)
        assertThat(viewModel.uiState.value.selectedYearMonth).isEqualTo(YearMonth.of(2025, initialMonth))
    }

    @Test
    fun `previousMonth decrements month and synchronizes year across year boundary`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.selectMonth(YearMonth.of(2026, 1))
        advanceUntilIdle()

        viewModel.previousMonth()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedYearMonth).isEqualTo(YearMonth.of(2025, 12))
        assertThat(viewModel.uiState.value.selectedYear).isEqualTo(2025)
    }

    @Test
    fun `nextMonth increments month and synchronizes year across year boundary`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.selectMonth(YearMonth.of(2025, 12))
        advanceUntilIdle()

        viewModel.nextMonth()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedYearMonth).isEqualTo(YearMonth.of(2026, 1))
        assertThat(viewModel.uiState.value.selectedYear).isEqualTo(2026)
    }

    @Test
    fun `selectMonth updates selectedYear when month belongs to different year`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.selectMonth(YearMonth.of(2024, 6))
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedYearMonth).isEqualTo(YearMonth.of(2024, 6))
        assertThat(viewModel.uiState.value.selectedYear).isEqualTo(2024)
    }

    @Test
    fun `switching year reloads work days for that year`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.selectYear(2025)
        advanceUntilIdle()

        verify(workDayRepository).getWorkDaysForYear(2025)
    }

    @Test
    fun `selectFlextimePeriod switches between MONTH and YEAR`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedFlextimePeriod).isEqualTo(com.flex.domain.model.FlextimeChartPeriod.MONTH)

        viewModel.selectFlextimePeriod(com.flex.domain.model.FlextimeChartPeriod.YEAR)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedFlextimePeriod).isEqualTo(com.flex.domain.model.FlextimeChartPeriod.YEAR)

        viewModel.selectFlextimePeriod(com.flex.domain.model.FlextimeChartPeriod.MONTH)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.selectedFlextimePeriod).isEqualTo(com.flex.domain.model.FlextimeChartPeriod.MONTH)
    }

    @Test
    fun `flextime series are calculated for month and year when work days are present`() = runTest {
        val testDate = LocalDate.of(2026, 10, 5)
        val workDay = WorkDay(
            date = testDate,
            dayType = DayType.WORK,
            timeBlocks = listOf(
                com.flex.domain.model.TimeBlock(
                    startTime = java.time.LocalTime.of(8, 0),
                    endTime = java.time.LocalTime.of(17, 0),
                    location = com.flex.domain.model.WorkLocation.OFFICE
                )
            ),
            isPlanned = false
        )
        whenever(getMonthWorkDays(YearMonth.of(2026, 10))).thenReturn(flowOf(listOf(workDay)))
        whenever(workDayRepository.getWorkDaysForYear(2026)).thenReturn(flowOf(listOf(workDay)))

        viewModel = createViewModel()
        viewModel.selectYear(2026)
        viewModel.selectMonth(YearMonth.of(2026, 10))
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.monthFlextimeSeries).isNotEmpty()
        assertThat(viewModel.uiState.value.yearFlextimeSeries).isNotEmpty()
    }

    @Test
    fun `quotaStatus reflects actual days and projectedQuotaStatus includes planned days`() = runTest {
        val actualDay = WorkDay(
            date = LocalDate.of(2026, 10, 5),
            dayType = DayType.WORK,
            isPlanned = false
        )
        val plannedDay = WorkDay(
            date = LocalDate.of(2026, 10, 15),
            dayType = DayType.WORK,
            location = com.flex.domain.model.WorkLocation.OFFICE,
            isPlanned = true
        )
        val actualQuota = QuotaStatus(officeDays = 1)
        val projectedQuota = QuotaStatus(officeDays = 2)

        whenever(getMonthWorkDays(YearMonth.of(2026, 10))).thenReturn(flowOf(listOf(actualDay, plannedDay)))
        whenever(calculateQuota(org.mockito.kotlin.argThat { size == 1 && none { it.isPlanned } }, any(), any(), any(), any(), any())).thenReturn(actualQuota)
        whenever(calculateQuota(org.mockito.kotlin.argThat { size == 2 }, any(), any(), any(), any(), any())).thenReturn(projectedQuota)

        viewModel = createViewModel()
        viewModel.selectYear(2026)
        viewModel.selectMonth(YearMonth.of(2026, 10))
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.quotaStatus.officeDays).isEqualTo(1)
        assertThat(viewModel.uiState.value.projectedQuotaStatus.officeDays).isEqualTo(2)
        assertThat(viewModel.uiState.value.forecast?.plannedOfficeDays).isEqualTo(1)
    }

    @Test
    fun `planned Saturday bonus retains its scheduled work duration in projected quota`() = runTest {
        val month = YearMonth.of(2025, 1)
        val plannedSaturdayBonus = WorkDay(
            id = 17L,
            date = LocalDate.of(2025, 1, 4),
            dayType = DayType.SATURDAY_BONUS,
            location = com.flex.domain.model.WorkLocation.OFFICE,
            isPlanned = true
        )
        whenever(getSettings()).thenReturn(flowOf(Settings(dailyWorkMinutes = 480)))
        whenever(getMonthWorkDays(month)).thenReturn(flowOf(listOf(plannedSaturdayBonus)))

        var preparedBonusDay: WorkDay? = null
        whenever(calculateQuota(any(), any(), any(), any(), any(), any())).thenAnswer { invocation ->
            val days = invocation.getArgument<List<WorkDay>>(0)
            preparedBonusDay = days.find { it.id == plannedSaturdayBonus.id && it.isPlanned }
            QuotaStatus()
        }

        viewModel = createViewModel()
        viewModel.selectMonth(month)
        advanceUntilIdle()

        val preparedBlock = preparedBonusDay?.timeBlocks?.single()
        assertThat(preparedBlock).isNotNull()
        assertThat(preparedBlock?.endTime).isEqualTo(LocalDate.of(2025, 1, 4).atTime(16, 0).toLocalTime())
    }

    @Test
    fun `calculateFlextime and currentWeekStatus receive workTimeRules when available`() = runTest {
        val rule = com.flex.domain.model.WorkTimeRule(
            id = 1,
            validFrom = YearMonth.of(2026, 10),
            dailyWorkMinutes = 324, // 5h 24m
            monthlyWorkMinutes = 7047
        )
        whenever(settingsRepository.getWorkTimeRules()).thenReturn(flowOf(listOf(rule)))

        viewModel = createViewModel()
        advanceUntilIdle()

        verify(calculateFlextime).invoke(any(), any(), any(), org.mockito.kotlin.eq(listOf(rule)))
        val currentWeek = viewModel.uiState.value.currentWeekStatus
        assertThat(currentWeek).isNotNull()
        assertThat(currentWeek?.targetMinutes).isEqualTo(5 * 324L)
    }

    @Test
    fun `navigating to closed past year uses YearClosing snapshot without double counting and blocks payout modification`() = runTest {
        val realCalc = CalculateFlextimeUseCase(com.flex.domain.usecase.CalculateDayWorkTimeUseCase())
        val settings2026 = Settings(
            dailyWorkMinutes = 420,
            settingsYear = 2026,
            initialFlextimeMinutes = 360,
            initialOvertimeMinutes = 0,
            annualVacationDays = 30,
            carryOverVacationDays = 2,
            specialVacationDays = 0,
            specialVacationPaidOut = false
        )
        val closing2025 = com.flex.domain.model.YearClosing(
            year = 2025,
            annualVacationDays = 28,
            carryOverVacationDays = 4,
            specialVacationDays = 5,
            specialVacationPaidOut = true,
            startFlextimeMinutes = 60,
            startOvertimeMinutes = 0,
            endFlextimeMinutes = 360,
            endOvertimeMinutes = 0,
            usedVacationDays = 20
        )
        val day2025 = WorkDay(
            id = 1L,
            date = LocalDate.of(2025, 3, 3),
            dayType = DayType.BUSINESS_TRIP,
            location = com.flex.domain.model.WorkLocation.OFFICE,
            isPlanned = false,
            timeBlocks = listOf(
                com.flex.domain.model.TimeBlock(
                    workDayId = 1L,
                    startTime = java.time.LocalTime.of(8, 0),
                    endTime = java.time.LocalTime.of(20, 0),
                    isDuration = true
                )
            )
        )
        whenever(getSettings()).thenReturn(flowOf(settings2026))
        whenever(settingsRepository.getYearClosings()).thenReturn(flowOf(listOf(closing2025)))
        whenever(workDayRepository.getWorkDaysForYear(2025)).thenReturn(flowOf(listOf(day2025)))
        whenever(calculateFlextime.invoke(any(), any(), any(), any())).thenAnswer { inv ->
            realCalc(
                inv.getArgument(0),
                inv.getArgument(1),
                inv.getArgument(2),
                inv.getArgument(3)
            )
        }

        viewModel = createViewModel()
        viewModel.selectYear(2025)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.flextimeBalance.totalMinutes).isEqualTo(360L)
        assertThat(state.vacationInfo.annualDays).isEqualTo(28)
        assertThat(state.vacationInfo.carryOverDays).isEqualTo(4)
        assertThat(state.vacationInfo.specialDays).isEqualTo(5)
        assertThat(state.vacationInfo.isSpecialPaidOut).isTrue()
        assertThat(state.vacationInfo.canModifySpecialVacationPayout).isFalse()
        assertThat(state.vacationInfo.canPayoutSpecialDays).isFalse()
    }

    @Test
    fun `uiState is initialized from clock before flows emit`() = runTest {
        whenever(getSettings()).thenReturn(MutableSharedFlow())
        val clock2027 = fixedClock(date = LocalDate.of(2027, 3, 15))

        viewModel = DashboardViewModel(
            getMonthWorkDays,
            getSettings,
            workDayRepository,
            settingsRepository,
            calculateQuota,
            calculateFlextime,
            clock = clock2027
        )

        val initial = viewModel.uiState.value
        assertThat(initial.selectedYear).isEqualTo(2027)
        assertThat(initial.selectedYearMonth).isEqualTo(YearMonth.of(2027, 3))
        assertThat(initial.today).isEqualTo(LocalDate.of(2027, 3, 15))
    }

    @Test
    fun `calculateForecast receives settings and workTimeRules`() = runTest {
        val mockMetrics = org.mockito.Mockito.mock(
            com.flex.domain.usecase.CalculateDashboardMetricsUseCase::class.java
        )
        whenever(
            mockMetrics.calculateForecast(
                actualQuota = any(),
                projectedQuota = any(),
                effectiveQuotaMinDays = any(),
                monthWorkDays = any(),
                settings = any(),
                workTimeRules = any()
            )
        ).thenReturn(com.flex.domain.model.DashboardForecast(quotaPacingText = "", isQuotaMet = false))
        whenever(mockMetrics.calculateUpcomingEvents(any(), any(), any())).thenReturn(emptyList())
        whenever(mockMetrics.calculateWorkHabits(any())).thenReturn(com.flex.domain.model.WorkHabits())
        whenever(mockMetrics.calculateAbsenceSummary(any())).thenReturn(com.flex.domain.model.AbsenceSummary())
        whenever(mockMetrics.calculateCurrentWeekStatus(any(), any(), any(), any())).thenReturn(null)
        val expectedSettings = Settings(dailyWorkMinutes = 450, settingsYear = 2026)
        val expectedRule = com.flex.domain.model.WorkTimeRule(
            id = 1L,
            validFrom = YearMonth.of(2026, 10),
            dailyWorkMinutes = 400,
            monthlyWorkMinutes = 8000
        )
        whenever(getSettings()).thenReturn(flowOf(expectedSettings))
        whenever(settingsRepository.getWorkTimeRules()).thenReturn(flowOf(listOf(expectedRule)))

        viewModel = DashboardViewModel(
            getMonthWorkDays,
            getSettings,
            workDayRepository,
            settingsRepository,
            calculateQuota,
            calculateFlextime,
            calculateDashboardMetrics = mockMetrics,
            clock = fixedClock()
        )
        advanceUntilIdle()

        verify(mockMetrics).calculateForecast(
            actualQuota = any(),
            projectedQuota = any(),
            effectiveQuotaMinDays = any(),
            monthWorkDays = any(),
            settings = org.mockito.kotlin.eq(expectedSettings),
            workTimeRules = org.mockito.kotlin.eq(listOf(expectedRule))
        )
    }
}
