package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.model.YearClosing
import com.flex.domain.repository.WorkDayRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.LocalDate
import java.time.LocalTime

class ObserveYearContextUseCaseTest {

    private lateinit var workDayRepository: WorkDayRepository
    private lateinit var yearContextResolver: YearContextResolver
    private lateinit var useCase: ObserveYearContextUseCase

    @BeforeEach
    fun setUp() {
        workDayRepository = mock()
        yearContextResolver = YearContextResolver(CalculateFlextimeUseCase(CalculateDayWorkTimeUseCase()))
        useCase = ObserveYearContextUseCase(workDayRepository, yearContextResolver)
    }

    @Test
    fun `observeForFlextime returns targetYear days and settings unchanged when targetYear equals settingsYear`() = runTest {
        val settings = Settings(settingsYear = 2026, initialFlextimeMinutes = 120)
        val day2026 = WorkDay(date = LocalDate.of(2026, 5, 4), dayType = DayType.WORK)
        whenever(workDayRepository.getWorkDaysForYear(2026)).thenReturn(flowOf(listOf(day2026)))

        val context = useCase.observeForFlextime(
            targetYear = 2026,
            settings = settings,
            closingsByYear = emptyMap(),
            workTimeRules = emptyList()
        ).first()

        assertThat(context.effectiveSettings).isEqualTo(settings)
        assertThat(context.targetYearDays).containsExactly(day2026)
        assertThat(context.flextimeWorkDays).containsExactly(day2026)
    }

    @Test
    fun `observeForFlextime chains prior unclosed years for future targetYear`() = runTest {
        val settings = Settings(settingsYear = 2026, initialFlextimeMinutes = 60)
        val day2026 = WorkDay(date = LocalDate.of(2026, 6, 1), dayType = DayType.WORK)
        val day2027 = WorkDay(date = LocalDate.of(2027, 1, 4), dayType = DayType.WORK)
        whenever(workDayRepository.getWorkDaysForYear(2026)).thenReturn(flowOf(listOf(day2026)))
        whenever(workDayRepository.getWorkDaysForYear(2027)).thenReturn(flowOf(listOf(day2027)))

        val context = useCase.observeForFlextime(
            targetYear = 2027,
            settings = settings,
            closingsByYear = emptyMap(),
            workTimeRules = emptyList()
        ).first()

        assertThat(context.effectiveSettings).isEqualTo(settings)
        assertThat(context.targetYearDays).containsExactly(day2027)
        assertThat(context.flextimeWorkDays).containsExactly(day2026, day2027).inOrder()
    }

    @Test
    fun `observeResolvedSettings resolves forward balances for future year`() = runTest {
        val settings = Settings(settingsYear = 2026, dailyWorkMinutes = 420, initialFlextimeMinutes = 60)
        val day2026 = WorkDay(
            date = LocalDate.of(2026, 6, 1),
            dayType = DayType.WORK,
            timeBlocks = listOf(TimeBlock(workDayId = 1, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 0), location = WorkLocation.OFFICE))
        )
        val day2027 = WorkDay(date = LocalDate.of(2027, 1, 4), dayType = DayType.WORK)
        whenever(workDayRepository.getWorkDaysForYear(2026)).thenReturn(flowOf(listOf(day2026)))
        whenever(workDayRepository.getWorkDaysForYear(2027)).thenReturn(flowOf(listOf(day2027)))

        val context = useCase.observeResolvedSettings(
            targetYear = 2027,
            settings = settings,
            closingsByYear = emptyMap(),
            workTimeRules = emptyList(),
            includeForwardBalances = true
        ).first()

        assertThat(context.effectiveSettings.settingsYear).isEqualTo(2027)
        assertThat(context.effectiveSettings.initialFlextimeMinutes).isGreaterThan(60)
        assertThat(context.targetYearDays).containsExactly(day2027)
    }

    @Test
    fun `observeForFlextime restores closed past year without querying extra years`() = runTest {
        val settings = Settings(settingsYear = 2026, initialFlextimeMinutes = 200)
        val closing2025 = YearClosing(
            year = 2025,
            startFlextimeMinutes = 45,
            startOvertimeMinutes = 15,
            endFlextimeMinutes = 200,
            endOvertimeMinutes = 0,
            usedVacationDays = 28,
            annualVacationDays = 30,
            carryOverVacationDays = 2,
            specialVacationDays = 5,
            specialVacationPaidOut = true,
            closedAt = 1000L
        )
        val day2025 = WorkDay(date = LocalDate.of(2025, 3, 10), dayType = DayType.WORK)
        whenever(workDayRepository.getWorkDaysForYear(2025)).thenReturn(flowOf(listOf(day2025)))

        val context = useCase.observeForFlextime(
            targetYear = 2025,
            settings = settings,
            closingsByYear = mapOf(2025 to closing2025),
            workTimeRules = emptyList()
        ).first()

        assertThat(context.effectiveSettings.settingsYear).isEqualTo(2025)
        assertThat(context.effectiveSettings.initialFlextimeMinutes).isEqualTo(45)
        assertThat(context.effectiveSettings.specialVacationPaidOut).isTrue()
        assertThat(context.flextimeWorkDays).containsExactly(day2025)
    }
}
