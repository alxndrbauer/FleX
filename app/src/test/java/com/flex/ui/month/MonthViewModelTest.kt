package com.flex.ui.month

import com.google.common.truth.Truth.assertThat
import com.flex.BaseUnitTest
import com.flex.MainDispatcherExtension
import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.domain.model.QuotaStatus
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.flex.domain.usecase.CalculateQuotaUseCase
import com.flex.domain.usecase.DayFlextimeDelta
import com.flex.domain.usecase.DayWorkTimeResult
import com.flex.domain.usecase.GetMonthWorkDaysUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.domain.usecase.BuildPrognosisDaysUseCase
import com.flex.domain.usecase.PrepareExportDataUseCase
import com.flex.domain.events.DataChangeEventBus
import com.flex.domain.model.BreakCheckResult
import com.flex.domain.usecase.CheckBreakViolationUseCase
import com.flex.data.export.ExportService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import android.content.ContentResolver
import android.net.Uri
import com.flex.domain.model.ExportData
import com.flex.notification.ExportNotificationHelper
import com.flex.support.TestDates
import com.flex.support.fixedClock
import org.mockito.Mock
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/**
 * Unit tests for MonthViewModel.
 * Tests month navigation, day editing, saving/deleting work days, and calculations.
 */
@ExtendWith(MainDispatcherExtension::class)
@OptIn(ExperimentalCoroutinesApi::class)
class MonthViewModelTest : BaseUnitTest() {

    @Mock
    private lateinit var getMonthWorkDays: GetMonthWorkDaysUseCase

    @Mock
    private lateinit var getSettings: GetSettingsUseCase

    @Mock
    private lateinit var workDayRepository: WorkDayRepository

    @Mock
    private lateinit var settingsRepository: SettingsRepository

    @Mock
    private lateinit var calculateDayWorkTime: CalculateDayWorkTimeUseCase

    @Mock
    private lateinit var calculateQuota: CalculateQuotaUseCase

    @Mock
    private lateinit var calculateFlextime: CalculateFlextimeUseCase

    @Mock
    private lateinit var dataChangeEventBus: DataChangeEventBus

    @Mock
    private lateinit var prepareExportData: PrepareExportDataUseCase

    @Mock
    private lateinit var exportService: ExportService

    @Mock
    private lateinit var checkBreakViolation: CheckBreakViolationUseCase

    @Mock
    private lateinit var buildPrognosisDays: BuildPrognosisDaysUseCase

    @Mock
    private lateinit var exportNotificationHelper: ExportNotificationHelper

    @Mock
    private lateinit var contentResolver: ContentResolver

    @Mock
    private lateinit var uri: Uri

    private lateinit var viewModel: MonthViewModel

    @BeforeEach
    override fun setUp() {
        super.setUp()
        // Default mock behavior
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(emptyList()))
        whenever(getSettings()).thenReturn(flowOf(Settings()))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(emptyList()))
        whenever(settingsRepository.getWorkTimeRules()).thenReturn(flowOf(emptyList()))
        whenever(workDayRepository.getWorkDaysForYear(any())).thenReturn(flowOf(emptyList()))
        whenever(calculateQuota(any(), any(), any(), any(), any(), any())).thenReturn(QuotaStatus())
        whenever(calculateFlextime(any(), any(), anyOrNull(), any())).thenReturn(FlextimeBalance())
        whenever(calculateFlextime.calculateDayDelta(any(), any(), any(), any()))
            .thenReturn(DayFlextimeDelta(0L, 0L))
        whenever(calculateDayWorkTime(any())).thenReturn(DayWorkTimeResult(0, 0, 0, false))
        whenever(calculateDayWorkTime(any(), any())).thenReturn(DayWorkTimeResult(0, 0, 0, false))
        whenever(checkBreakViolation(any(), any())).thenReturn(BreakCheckResult(emptyList(), skipped = false))
        whenever(checkBreakViolation(any(), any(), any())).thenReturn(BreakCheckResult(emptyList(), skipped = false))
        whenever(buildPrognosisDays(any(), any(), any(), any())).thenAnswer { inv -> inv.getArgument(1) }
    }

    // ========== Initial State Tests ==========

    @Test
    fun `initial state uses current YearMonth`() = runTest {
        // When: ViewModel is created
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // Then: State should have current YearMonth
        assertThat(viewModel.uiState.value.yearMonth).isEqualTo(YearMonth.from(TestDates.FRIDAY))
    }

    @Test
    fun `initial state has empty workDays list`() = runTest {
        // Given: Repository returns empty list
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(emptyList()))

        // When: ViewModel is created
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // Then: State should have empty workDays
        assertThat(viewModel.uiState.value.workDays).isEmpty()
    }

    @Test
    fun `initial state loads workDays from repository`() = runTest {
        // Given: Repository returns work days
        val today = TestDates.FRIDAY
        val workDays = listOf(
            WorkDay(id = 1, date = today, location = WorkLocation.OFFICE, dayType = DayType.WORK)
        )
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(workDays))

        // When: ViewModel is created
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // Then: State should have work days
        assertThat(viewModel.uiState.value.workDays).hasSize(1)
        assertThat(viewModel.uiState.value.workDays[0].id).isEqualTo(1)
    }

    // ========== Navigation Tests ==========

    @Test
    fun `previousMonth updates yearMonth to previous month`() = runTest {
        // Given: ViewModel initialized
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        val initialMonth = viewModel.uiState.value.yearMonth

        // When: Navigate to previous month
        viewModel.previousMonth()
        advanceUntilIdle()

        // Then: YearMonth should be one month earlier
        assertThat(viewModel.uiState.value.yearMonth).isEqualTo(initialMonth.minusMonths(1))
    }

    @Test
    fun `nextMonth updates yearMonth to next month`() = runTest {
        // Given: ViewModel initialized
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        val initialMonth = viewModel.uiState.value.yearMonth

        // When: Navigate to next month
        viewModel.nextMonth()
        advanceUntilIdle()

        // Then: YearMonth should be one month later
        assertThat(viewModel.uiState.value.yearMonth).isEqualTo(initialMonth.plusMonths(1))
    }

    @Test
    fun `previousMonth then nextMonth returns to original month`() = runTest {
        // Given: ViewModel initialized
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        val originalMonth = viewModel.uiState.value.yearMonth

        // When: Navigate backward then forward
        viewModel.previousMonth()
        advanceUntilIdle()
        viewModel.nextMonth()
        advanceUntilIdle()

        // Then: Should be back to original month
        assertThat(viewModel.uiState.value.yearMonth).isEqualTo(originalMonth)
    }

    // ========== selectDay Tests ==========

    @Test
    fun `selectDay sets editingDay when day exists`() = runTest {
        // Given: ViewModel with existing work day (fixed date — not a public holiday)
        val date = LocalDate.of(2026, 4, 7)
        val workDay = WorkDay(
            id = 1,
            date = date,
            location = WorkLocation.OFFICE,
            timeBlocks = listOf(TimeBlock(workDayId = 1, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(17, 0)))
        )
        whenever(workDayRepository.getWorkDay(date)).thenReturn(flowOf(workDay))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // When: Selecting a day
        viewModel.selectDay(date)
        advanceUntilIdle()

        // Then: editingDay should be set
        assertThat(viewModel.uiState.value.editingDay).isNotNull()
        assertThat(viewModel.uiState.value.editingDay?.id).isEqualTo(1)
        assertThat(viewModel.uiState.value.editingTimeBlocks).hasSize(1)
    }

    @Test
    fun `selectDay sets editingDay to new WorkDay when day does not exist`() = runTest {
        // Given: ViewModel with no work day for selected date
        val date = LocalDate.of(2026, 2, 10)
        whenever(workDayRepository.getWorkDay(date)).thenReturn(flowOf(null))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // When: Selecting a day
        viewModel.selectDay(date)
        advanceUntilIdle()

        // Then: editingDay should be new WorkDay
        assertThat(viewModel.uiState.value.editingDay).isNotNull()
        assertThat(viewModel.uiState.value.editingDay?.id).isEqualTo(0)
        assertThat(viewModel.uiState.value.editingDay?.date).isEqualTo(date)
        assertThat(viewModel.uiState.value.editingTimeBlocks).isEmpty()
    }

    // ========== clearEditing Tests ==========

    @Test
    fun `clearEditing sets editingDay to null`() = runTest {
        // Given: ViewModel with editing day set
        val today = TestDates.FRIDAY
        val workDay = WorkDay(id = 1, date = today)
        whenever(workDayRepository.getWorkDay(today)).thenReturn(flowOf(workDay))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.selectDay(today)
        advanceUntilIdle()

        // When: Clearing editing
        viewModel.clearEditing()

        // Then: editingDay should be null
        assertThat(viewModel.uiState.value.editingDay).isNull()
        assertThat(viewModel.uiState.value.editingTimeBlocks).isEmpty()
    }

    // ========== saveDay Tests ==========

    @Test
    fun `saveDay persists WorkDay with correct data`() = runTest {
        // Given: ViewModel initialized
        val date = LocalDate.of(2026, 2, 15)
        whenever(workDayRepository.getWorkDay(date)).thenReturn(flowOf(null))
        whenever(workDayRepository.saveWorkDay(any())).thenReturn(1L)

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.selectDay(date)
        advanceUntilIdle()

        val timeBlocks = listOf(
            TimeBlockInput(LocalTime.of(9, 0), LocalTime.of(12, 0), WorkLocation.OFFICE, isDuration = false),
            TimeBlockInput(LocalTime.of(13, 0), LocalTime.of(17, 0), WorkLocation.OFFICE, isDuration = false)
        )

        // When: Saving day
        viewModel.saveDay(
            date = date,
            dayType = DayType.WORK,
            note = "Test note",
            timeBlocks = timeBlocks
        )
        advanceUntilIdle()

        // Then: Repository should be called
        verify(workDayRepository).saveWorkDay(any())
        verify(workDayRepository, org.mockito.kotlin.times(2)).saveTimeBlock(any())
    }

    @Test
    fun `saveDay deletes existing time blocks before saving new ones`() = runTest {
        // Given: ViewModel with existing work day and time blocks
        val date = LocalDate.of(2026, 2, 15)
        val existingTimeBlock = TimeBlock(id = 1, workDayId = 1, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 0))
        val existingWorkDay = WorkDay(
            id = 1,
            date = date,
            timeBlocks = listOf(existingTimeBlock)
        )
        whenever(workDayRepository.getWorkDay(date)).thenReturn(flowOf(existingWorkDay))
        whenever(workDayRepository.saveWorkDay(any())).thenReturn(1L)

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.selectDay(date)
        advanceUntilIdle()

        val newTimeBlocks = listOf(
            TimeBlockInput(LocalTime.of(9, 0), LocalTime.of(17, 0), WorkLocation.HOME_OFFICE, isDuration = false)
        )

        // When: Saving day with new time blocks
        viewModel.saveDay(
            date = date,
            dayType = DayType.WORK,
            note = null,
            timeBlocks = newTimeBlocks
        )
        advanceUntilIdle()

        // Then: Existing time blocks should be deleted
        verify(workDayRepository).deleteTimeBlock(existingTimeBlock)
        verify(workDayRepository).saveTimeBlock(any())
    }

    @Test
    fun `saveDay clears editing state after save`() = runTest {
        // Given: ViewModel with editing day
        val date = LocalDate.of(2026, 2, 15)
        whenever(workDayRepository.getWorkDay(date)).thenReturn(flowOf(null))
        whenever(workDayRepository.saveWorkDay(any())).thenReturn(1L)

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.selectDay(date)
        advanceUntilIdle()

        // When: Saving day
        viewModel.saveDay(
            date = date,
            dayType = DayType.WORK,
            note = null,
            timeBlocks = listOf(TimeBlockInput(LocalTime.of(9, 0), LocalTime.of(17, 0), WorkLocation.OFFICE, isDuration = false))
        )
        advanceUntilIdle()

        // Then: Editing state should be cleared
        assertThat(viewModel.uiState.value.editingDay).isNull()
        assertThat(viewModel.uiState.value.editingTimeBlocks).isEmpty()
    }

    // ========== deleteDay Tests ==========

    @Test
    fun `deleteDay removes WorkDay and TimeBlocks from repository`() = runTest {
        // Given: ViewModel initialized
        val timeBlock1 = TimeBlock(id = 1, workDayId = 1, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(12, 0))
        val timeBlock2 = TimeBlock(id = 2, workDayId = 1, startTime = LocalTime.of(13, 0), endTime = LocalTime.of(17, 0))
        val workDay = WorkDay(
            id = 1,
            date = TestDates.FRIDAY,
            timeBlocks = listOf(timeBlock1, timeBlock2)
        )

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // When: Deleting day
        viewModel.deleteDay(workDay)
        advanceUntilIdle()

        // Then: All time blocks and work day should be deleted
        verify(workDayRepository).deleteTimeBlock(timeBlock1)
        verify(workDayRepository).deleteTimeBlock(timeBlock2)
        verify(workDayRepository).deleteWorkDay(workDay)
    }

    @Test
    fun `deleteDay clears editing state`() = runTest {
        // Given: ViewModel with editing state
        val today = TestDates.FRIDAY
        val workDay = WorkDay(id = 1, date = today)
        whenever(workDayRepository.getWorkDay(today)).thenReturn(flowOf(workDay))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.selectDay(today)
        advanceUntilIdle()

        // When: Deleting day
        viewModel.deleteDay(workDay)
        advanceUntilIdle()

        // Then: Editing state should be cleared
        assertThat(viewModel.uiState.value.editingDay).isNull()
        assertThat(viewModel.uiState.value.editingTimeBlocks).isEmpty()
    }

    // ========== Calculations Tests ==========

    @Test
    fun `state includes calculated quota status`() = runTest {
        // Given: Calculate quota returns specific result
        val expectedQuota = QuotaStatus(
            officeMinutes = 1200,
            officeDays = 8,
            percentQuotaMet = true,
            daysQuotaMet = true
        )
        whenever(calculateQuota(any(), any(), any(), any(), any(), any())).thenReturn(expectedQuota)

        // When: ViewModel is created
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // Then: State should contain calculated quota
        assertThat(viewModel.uiState.value.prognosisQuota).isEqualTo(expectedQuota)
    }

    @Test
    fun `state includes calculated flextime balance`() = runTest {
        // Given: Calculate flextime returns specific result
        val expectedFlextime = FlextimeBalance(
            initialMinutes = 0,
            earnedMinutes = 120,
            totalMinutes = 120,
            targetMinutes = 0,
            overtimeMinutes = 120
        )
        whenever(calculateFlextime(any(), any(), anyOrNull(), any())).thenReturn(expectedFlextime)

        // When: ViewModel is created
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // Then: State should contain calculated flextime
        assertThat(viewModel.uiState.value.prognosisFlextime).isEqualTo(expectedFlextime)
    }

    // ========== Edge Cases ==========

    @Test
    fun `empty timeBlocks list is handled correctly in saveDay`() = runTest {
        // Given: ViewModel initialized
        val date = LocalDate.of(2026, 2, 15)
        whenever(workDayRepository.getWorkDay(date)).thenReturn(flowOf(null))
        whenever(workDayRepository.saveWorkDay(any())).thenReturn(1L)

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.selectDay(date)
        advanceUntilIdle()

        // When: Saving day with no time blocks
        viewModel.saveDay(
            date = date,
            dayType = DayType.VACATION,
            note = null,
            timeBlocks = emptyList()
        )
        advanceUntilIdle()

        // Then: WorkDay should still be saved
        verify(workDayRepository).saveWorkDay(any())
    }

    @Test
    fun `deleteDay with no timeBlocks completes successfully`() = runTest {
        // Given: WorkDay with no time blocks
        val workDay = WorkDay(
            id = 1,
            date = TestDates.FRIDAY,
            dayType = DayType.VACATION,
            timeBlocks = emptyList()
        )

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        // When: Deleting day
        viewModel.deleteDay(workDay)
        advanceUntilIdle()

        // Then: Only work day should be deleted
        verify(workDayRepository).deleteWorkDay(workDay)
    }

    @Test
    fun `overlappingDates is empty when no time blocks overlap`() = runTest {
        val testDate = YearMonth.from(TestDates.FRIDAY).atDay(10)
        val workDay = WorkDay(
            id = 1,
            date = testDate,
            dayType = DayType.WORK,
            timeBlocks = listOf(
                TimeBlock(id = 1, workDayId = 1, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0)),
                TimeBlock(id = 2, workDayId = 1, startTime = LocalTime.of(12, 30), endTime = LocalTime.of(16, 30))
            )
        )
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(listOf(workDay)))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.overlappingDates).isEmpty()
    }

    @Test
    fun `overlappingDates contains dates with overlapping time blocks`() = runTest {
        val testDate = YearMonth.from(TestDates.FRIDAY).atDay(15)
        val workDay = WorkDay(
            id = 2,
            date = testDate,
            dayType = DayType.WORK,
            timeBlocks = listOf(
                TimeBlock(id = 1, workDayId = 2, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0)),
                TimeBlock(id = 2, workDayId = 2, startTime = LocalTime.of(11, 0), endTime = LocalTime.of(15, 0))
            )
        )
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(listOf(workDay)))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.overlappingDates).containsExactly(testDate)
    }

    @Test
    fun `overlappingDates ignores planned days`() = runTest {
        val testDate = YearMonth.from(TestDates.FRIDAY).atDay(20)
        val plannedWorkDay = WorkDay(
            id = 3,
            date = testDate,
            dayType = DayType.WORK,
            isPlanned = true,
            timeBlocks = listOf(
                TimeBlock(id = 1, workDayId = 3, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0)),
                TimeBlock(id = 2, workDayId = 3, startTime = LocalTime.of(11, 0), endTime = LocalTime.of(15, 0))
            )
        )
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(listOf(plannedWorkDay)))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.overlappingDates).isEmpty()
    }

    // ========== Export Notification Tests ==========

    @Test
    fun `exportToUri calls exportNotificationHelper showExportNotification on successful CSV export`() = runTest {
        val exportData = ExportData(YearMonth.from(TestDates.FRIDAY), emptyList(), 0, 0, Settings())
        whenever(prepareExportData(any())).thenReturn(exportData)

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            exportNotificationHelper = exportNotificationHelper,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.exportToUri(uri, ExportFormat.CSV, contentResolver)
        advanceUntilIdle()

        verify(exportService).exportToCsv(exportData, uri, contentResolver)
        verify(exportNotificationHelper).showExportNotification(uri, ExportFormat.CSV)
        assertThat(viewModel.uiState.value.exportMessage).isEqualTo("Export erfolgreich gespeichert")
    }

    @Test
    fun `exportToUri calls exportNotificationHelper showExportNotification on successful PDF export`() = runTest {
        val exportData = ExportData(YearMonth.from(TestDates.FRIDAY), emptyList(), 0, 0, Settings())
        whenever(prepareExportData(any())).thenReturn(exportData)

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            exportNotificationHelper = exportNotificationHelper,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.exportToUri(uri, ExportFormat.PDF, contentResolver)
        advanceUntilIdle()

        verify(exportService).exportToPdf(exportData, uri, contentResolver)
        verify(exportNotificationHelper).showExportNotification(uri, ExportFormat.PDF)
        assertThat(viewModel.uiState.value.exportMessage).isEqualTo("Export erfolgreich gespeichert")
    }

    @Test
    fun `exportToUri does NOT call exportNotificationHelper showExportNotification when exportService throws an exception`() = runTest {
        val exportData = ExportData(YearMonth.from(TestDates.FRIDAY), emptyList(), 0, 0, Settings())
        whenever(prepareExportData(any())).thenReturn(exportData)
        whenever(exportService.exportToCsv(any(), any(), any())).thenThrow(RuntimeException("Disk error"))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            exportNotificationHelper = exportNotificationHelper,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.exportToUri(uri, ExportFormat.CSV, contentResolver)
        advanceUntilIdle()

        verify(exportNotificationHelper, never()).showExportNotification(any(), any())
        assertThat(viewModel.uiState.value.exportMessage).contains("Export fehlgeschlagen: Disk error")
    }

    @Test
    fun `actualWorkedMinutesMonth includes BUSINESS_TRIP days`() = runTest {
        val today = TestDates.FRIDAY
        val btDay = com.flex.domain.model.WorkDay(
            id = 1,
            date = today,
            location = com.flex.domain.model.WorkLocation.OFFICE,
            dayType = DayType.BUSINESS_TRIP,
            timeBlocks = listOf(
                com.flex.domain.model.TimeBlock(id = 1, workDayId = 1, startTime = java.time.LocalTime.of(8, 0), endTime = java.time.LocalTime.of(16, 0))
            )
        )
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(listOf(btDay)))
        whenever(calculateDayWorkTime(org.mockito.kotlin.eq(btDay.timeBlocks), org.mockito.kotlin.eq(true))).thenReturn(
            DayWorkTimeResult(grossMinutes = 480, netMinutes = 480, breakMinutes = 0, exceedsMaxHours = false)
        )

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.actualWorkedMinutesMonth).isEqualTo(480L)
    }

    @Test
    fun `dailyFlextimeByDate populates single-day earned flextime for each day`() = runTest {
        val date1 = java.time.LocalDate.of(2026, 4, 1)
        val date2 = java.time.LocalDate.of(2026, 4, 2)
        val day1 = com.flex.domain.model.WorkDay(id = 1, date = date1, location = com.flex.domain.model.WorkLocation.OFFICE, dayType = DayType.WORK)
        val day2 = com.flex.domain.model.WorkDay(id = 2, date = date2, location = com.flex.domain.model.WorkLocation.HOME_OFFICE, dayType = DayType.WORK)
        whenever(getMonthWorkDays(any())).thenReturn(flowOf(listOf(day1, day2)))
        whenever(buildPrognosisDays(any(), any(), any(), any())).thenReturn(listOf(day1, day2))

        whenever(calculateFlextime(any(), any(), anyOrNull(), any())).thenAnswer { invocation ->
            val days = invocation.getArgument<List<com.flex.domain.model.WorkDay>>(0)
            if (days.size == 1 && days[0].date == date1) {
                FlextimeBalance(totalMinutes = 19L)
            } else if (days.size == 1 && days[0].date == date2) {
                FlextimeBalance(totalMinutes = 99L)
            } else {
                FlextimeBalance(totalMinutes = 0L)
            }
        }
        whenever(calculateFlextime.calculateDayDelta(any(), any(), any(), any())).thenAnswer { invocation ->
            val day = invocation.getArgument<WorkDay>(0)
            when (day.date) {
                date1 -> DayFlextimeDelta(flextimeDeltaMinutes = 19L, overtimeDeltaMinutes = 0L)
                date2 -> DayFlextimeDelta(flextimeDeltaMinutes = 99L, overtimeDeltaMinutes = 0L)
                else -> DayFlextimeDelta(0L, 0L)
            }
        }

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.dailyFlextimeByDate[date1]).isEqualTo(19L)
        assertThat(viewModel.uiState.value.dailyFlextimeByDate[date2]).isEqualTo(99L)
        assertThat(viewModel.uiState.value.flextimeByDate[date1]).isEqualTo(19L)
        assertThat(viewModel.uiState.value.flextimeByDate[date2]).isEqualTo(118L)
    }

    @Test
    fun `baseFlextimeMinutes represents balance from previous months`() = runTest {
        val selectedMonth = YearMonth.from(TestDates.FRIDAY)
        val priorMonthDay = WorkDay(
            id = 1L,
            date = selectedMonth.minusMonths(1).atDay(10),
            dayType = DayType.WORK,
            isPlanned = false
        )

        whenever(workDayRepository.getWorkDaysForYear(selectedMonth.year)).thenReturn(flowOf(listOf(priorMonthDay)))
        whenever(calculateFlextime(eq(listOf(priorMonthDay)), any(), isNull(), any())).thenReturn(
            FlextimeBalance(totalMinutes = 240L)
        )

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.baseFlextimeMinutes).isEqualTo(240L)
    }

    @Test
    fun `targetMinutesToDate matches targetMinutesMonth for past month and calculates differenceMinutesMonth`() = runTest {
        val pastMonth = YearMonth.from(TestDates.FRIDAY).minusMonths(2)
        whenever(workDayRepository.getWorkDaysForYear(pastMonth.year)).thenReturn(flowOf(emptyList()))
        whenever(getMonthWorkDays(pastMonth)).thenReturn(flowOf(emptyList()))
        whenever(calculateFlextime(any(), any(), any(), any())).thenReturn(FlextimeBalance(totalMinutes = 0L))

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        viewModel.selectMonth(pastMonth)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.yearMonth).isEqualTo(pastMonth)
        assertThat(state.targetMinutesToDate).isEqualTo(state.targetMinutesMonth)
        assertThat(state.targetMinutesMonth).isGreaterThan(0L)
    }

    @Test
    fun `exportToUri dispatches prepareExportData and exportService onto ioDispatcher`() = runTest {
        var onIoDispatcher = false
        var dispatchCount = 0
        val recordingIoDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) {
                dispatchCount++
                onIoDispatcher = true
                try {
                    block.run()
                } finally {
                    onIoDispatcher = false
                }
            }
        }

        val exportData = ExportData(YearMonth.from(TestDates.FRIDAY), emptyList(), 0, 0, Settings())
        var prepareOnIo = false
        var exportOnIo = false
        whenever(prepareExportData(any())).thenAnswer {
            prepareOnIo = onIoDispatcher
            exportData
        }
        whenever(exportService.exportToCsv(any(), any(), any())).thenAnswer {
            exportOnIo = onIoDispatcher
            Unit
        }

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            exportNotificationHelper = exportNotificationHelper,
            ioDispatcher = recordingIoDispatcher,
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.exportToUri(uri, ExportFormat.CSV, contentResolver)
        advanceUntilIdle()

        assertThat(dispatchCount).isAtLeast(1)
        assertThat(prepareOnIo).isTrue()
        assertThat(exportOnIo).isTrue()
        verify(exportNotificationHelper).showExportNotification(uri, ExportFormat.CSV)
    }

    @Test
    fun `saveDay ignores public holiday`() = runTest {
        val holiday = LocalDate.of(2026, 5, 1) // Tag der Arbeit
        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.saveDay(
            date = holiday,
            dayType = DayType.VACATION,
            note = null,
            timeBlocks = emptyList()
        )
        advanceUntilIdle()

        verify(workDayRepository, never()).saveWorkDay(any())
        verify(workDayRepository, never()).saveTimeBlock(any())
    }

    @Test
    fun `saveDay normalizes BUSINESS_TRIP location to WorkLocation OFFICE on WorkDay and TimeBlocks`() = runTest {
        val date = LocalDate.of(2026, 4, 7)
        val existingDay = WorkDay(
            id = 5L,
            date = date,
            location = WorkLocation.HOME_OFFICE,
            dayType = DayType.WORK
        )
        whenever(workDayRepository.getWorkDay(date)).thenReturn(flowOf(existingDay))
        whenever(workDayRepository.saveWorkDay(any())).thenReturn(5L)

        viewModel = MonthViewModel(
            getMonthWorkDays, getSettings, workDayRepository,
            settingsRepository, calculateDayWorkTime, calculateQuota, calculateFlextime, dataChangeEventBus,
            prepareExportData, exportService, checkBreakViolation, buildPrognosisDays,
            ioDispatcher = UnconfinedTestDispatcher(),
            clock = fixedClock()
        )
        advanceUntilIdle()

        viewModel.selectDay(date)
        advanceUntilIdle()

        viewModel.saveDay(
            date = date,
            dayType = DayType.BUSINESS_TRIP,
            note = "Kundentermin",
            timeBlocks = listOf(
                TimeBlockInput(LocalTime.of(8, 0), LocalTime.of(16, 0), WorkLocation.HOME_OFFICE, isDuration = false)
            )
        )
        advanceUntilIdle()

        val workDayCaptor = argumentCaptor<WorkDay>()
        val blockCaptor = argumentCaptor<TimeBlock>()
        verify(workDayRepository).saveWorkDay(workDayCaptor.capture())
        verify(workDayRepository).saveTimeBlock(blockCaptor.capture())

        assertThat(workDayCaptor.firstValue.location).isEqualTo(WorkLocation.OFFICE)
        assertThat(blockCaptor.firstValue.location).isEqualTo(WorkLocation.OFFICE)

        // Also when timeBlocks is empty and existingDay had HOME_OFFICE
        viewModel.selectDay(date)
        advanceUntilIdle()
        viewModel.saveDay(
            date = date,
            dayType = DayType.BUSINESS_TRIP,
            note = "Ohne Blöcke",
            timeBlocks = emptyList()
        )
        advanceUntilIdle()

        val secondWorkDayCaptor = argumentCaptor<WorkDay>()
        verify(workDayRepository, org.mockito.kotlin.times(2)).saveWorkDay(secondWorkDayCaptor.capture())
        assertThat(secondWorkDayCaptor.secondValue.location).isEqualTo(WorkLocation.OFFICE)
    }
}

