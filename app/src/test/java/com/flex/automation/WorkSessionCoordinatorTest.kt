package com.flex.automation

import android.content.Context
import android.content.Intent
import com.flex.data.local.PausePreferences
import com.flex.domain.events.DataChangeEvent
import com.flex.domain.events.DataChangeEventBus
import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.AutoClockInUseCase
import com.flex.domain.usecase.AutoClockOutUseCase
import com.flex.domain.usecase.ClockInUseCase
import com.flex.domain.usecase.PauseWorkUseCase
import com.flex.domain.usecase.SwitchLocationUseCase
import com.flex.domain.usecase.UndoAutoClockUseCase
import com.flex.notification.BreakWarningScheduler
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.flex.widget.WidgetUpdater
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalTime

class WorkSessionCoordinatorTest {

    private val context: Context = mock()
    private val clock = fixedClock(date = TestDates.FRIDAY, time = LocalTime.of(9, 15))
    private val workDayRepository: WorkDayRepository = mock()
    private val settingsRepository: SettingsRepository = mock()
    private val pausePreferences: PausePreferences = mock()
    private val clockInUseCase: ClockInUseCase = mock()
    private val autoClockInUseCase: AutoClockInUseCase = mock()
    private val autoClockOutUseCase: AutoClockOutUseCase = mock()
    private val pauseWorkUseCase: PauseWorkUseCase = mock()
    private val switchLocationUseCase: SwitchLocationUseCase = mock()
    private val undoAutoClockUseCase: UndoAutoClockUseCase = mock()
    private val breakWarningScheduler: BreakWarningScheduler = mock()
    private val dataChangeEventBus: DataChangeEventBus = mock()
    private val widgetUpdater: WidgetUpdater = mock()

    private lateinit var coordinator: WorkSessionCoordinator

    private val runningBlock = TimeBlock(
        id = 1L,
        workDayId = 10L,
        startTime = LocalTime.of(9, 15),
        endTime = null,
        location = WorkLocation.OFFICE
    )

    private val runningWorkDay = WorkDay(
        id = 10L,
        date = TestDates.FRIDAY,
        location = WorkLocation.OFFICE,
        dayType = DayType.WORK,
        timeBlocks = listOf(runningBlock)
    )

    @BeforeEach
    fun setUp() {
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(flowOf(null))
        whenever(settingsRepository.getSettings()).thenReturn(
            flowOf(Settings(workTimerNotificationEnabled = true, breakWarningEnabled = true))
        )
        whenever(pausePreferences.isPaused).thenReturn(false)

        coordinator = WorkSessionCoordinator(
            context = context,
            clock = clock,
            workDayRepository = workDayRepository,
            settingsRepository = settingsRepository,
            pausePreferences = pausePreferences,
            clockInUseCase = clockInUseCase,
            autoClockInUseCase = autoClockInUseCase,
            autoClockOutUseCase = autoClockOutUseCase,
            pauseWorkUseCase = pauseWorkUseCase,
            switchLocationUseCase = switchLocationUseCase,
            undoAutoClockUseCase = undoAutoClockUseCase,
            breakWarningScheduler = breakWarningScheduler,
            dataChangeEventBus = dataChangeEventBus,
            widgetUpdater = widgetUpdater
        )
    }

    // ========== clockIn ==========

    @Test
    fun `clockIn syncs timer service, break warning, widgets, and event bus when successful`() = runTest {
        whenever(clockInUseCase(WorkLocation.HOME_OFFICE)).thenReturn(true)
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(flowOf(runningWorkDay))

        val result = coordinator.clockIn(WorkLocation.HOME_OFFICE)

        assertThat(result).isTrue()
        verify(clockInUseCase).invoke(WorkLocation.HOME_OFFICE)
        verify(context).startForegroundService(any<Intent>())
        verify(breakWarningScheduler).scheduleWarning(LocalTime.of(9, 15))
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @Test
    fun `clockIn skips WorkTimerService when workTimerNotificationEnabled is false`() = runTest {
        whenever(clockInUseCase(null)).thenReturn(true)
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(flowOf(runningWorkDay))
        whenever(settingsRepository.getSettings()).thenReturn(
            flowOf(Settings(workTimerNotificationEnabled = false, breakWarningEnabled = true))
        )

        val result = coordinator.clockIn()

        assertThat(result).isTrue()
        verify(context, never()).startForegroundService(any())
        verify(breakWarningScheduler).scheduleWarning(LocalTime.of(9, 15))
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @Test
    fun `clockIn suppresses break warning on BUSINESS_TRIP`() = runTest {
        whenever(clockInUseCase(null)).thenReturn(true)
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(
            flowOf(runningWorkDay.copy(dayType = DayType.BUSINESS_TRIP))
        )

        coordinator.clockIn()

        verify(breakWarningScheduler, never()).scheduleWarning(any())
        verify(breakWarningScheduler).cancelWarning()
        verify(context).startForegroundService(any())
    }

    @Test
    fun `clockIn does not sync system state when already clocked in`() = runTest {
        whenever(clockInUseCase(WorkLocation.OFFICE)).thenReturn(false)

        val result = coordinator.clockIn(WorkLocation.OFFICE)

        assertThat(result).isFalse()
        verify(context, never()).startForegroundService(any())
        verify(breakWarningScheduler, never()).scheduleWarning(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus, never()).emit(any())
    }

    // ========== autoClockIn ==========

    @Test
    fun `autoClockIn returns blockId and syncs system state when successful`() = runTest {
        whenever(autoClockInUseCase()).thenReturn(42L)
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(flowOf(runningWorkDay))

        val blockId = coordinator.autoClockIn()

        assertThat(blockId).isEqualTo(42L)
        verify(context).startForegroundService(any())
        verify(breakWarningScheduler).scheduleWarning(LocalTime.of(9, 15))
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @Test
    fun `autoClockIn returns null and skips sync when skipped`() = runTest {
        whenever(autoClockInUseCase()).thenReturn(null)

        val blockId = coordinator.autoClockIn()

        assertThat(blockId).isNull()
        verify(context, never()).startForegroundService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus, never()).emit(any())
    }

    // ========== clockOut ==========

    @Test
    fun `clockOut cancels break warning, stops service, updates widgets, and emits event`() = runTest {
        whenever(autoClockOutUseCase()).thenReturn(true)

        val result = coordinator.clockOut()

        assertThat(result).isTrue()
        verify(breakWarningScheduler).cancelWarning()
        verify(context).stopService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @Test
    fun `clockOut returns false and skips sync when nothing was running or paused`() = runTest {
        whenever(autoClockOutUseCase()).thenReturn(false)

        val result = coordinator.clockOut()

        assertThat(result).isFalse()
        verify(breakWarningScheduler, never()).cancelWarning()
        verify(context, never()).stopService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus, never()).emit(any())
    }

    // ========== pause & resume ==========

    @Test
    fun `pause cancels break warning, updates timer service when enabled, updates widgets, and emits event`() = runTest {
        whenever(pauseWorkUseCase()).thenReturn(true)

        val result = coordinator.pause()

        assertThat(result).isTrue()
        verify(breakWarningScheduler).cancelWarning()
        verify(context).startForegroundService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @Test
    fun `pause skips timer service when workTimerNotificationEnabled is false`() = runTest {
        whenever(pauseWorkUseCase()).thenReturn(true)
        whenever(settingsRepository.getSettings()).thenReturn(
            flowOf(Settings(workTimerNotificationEnabled = false))
        )

        val result = coordinator.pause()

        assertThat(result).isTrue()
        verify(breakWarningScheduler).cancelWarning()
        verify(context, never()).startForegroundService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @Test
    fun `pause returns false and skips sync when not running`() = runTest {
        whenever(pauseWorkUseCase()).thenReturn(false)

        val result = coordinator.pause()

        assertThat(result).isFalse()
        verify(context, never()).startForegroundService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus, never()).emit(any())
    }

    @Test
    fun `resume delegates to clockIn and syncs system state`() = runTest {
        whenever(clockInUseCase(null)).thenReturn(true)
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(flowOf(runningWorkDay))

        val result = coordinator.resume()

        assertThat(result).isTrue()
        verify(clockInUseCase).invoke(null)
        verify(context).startForegroundService(any())
        verify(breakWarningScheduler).scheduleWarning(LocalTime.of(9, 15))
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    // ========== switchLocation ==========

    @Test
    fun `switchLocation syncs system state when location changed`() = runTest {
        whenever(switchLocationUseCase(WorkLocation.HOME_OFFICE)).thenReturn(true)
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(flowOf(runningWorkDay))

        val result = coordinator.switchLocation(WorkLocation.HOME_OFFICE)

        assertThat(result).isTrue()
        verify(context).startForegroundService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @Test
    fun `switchLocation returns false and skips sync when unchanged`() = runTest {
        whenever(switchLocationUseCase(null)).thenReturn(false)

        val result = coordinator.switchLocation()

        assertThat(result).isFalse()
        verify(context, never()).startForegroundService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus, never()).emit(any())
    }

    // ========== undoAutoClock ==========

    @Test
    fun `undoAutoClock invokes use case and syncs system state`() = runTest {
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(flowOf(null))
        whenever(pausePreferences.isPaused).thenReturn(false)

        coordinator.undoAutoClock()

        verify(undoAutoClockUseCase).invoke()
        verify(breakWarningScheduler).cancelWarning()
        verify(context).stopService(any())
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    // ========== syncSystemState resilience ==========

    @Test
    fun `syncSystemState still updates widgets and emits event if startForegroundService throws`() = runTest {
        whenever(context.startForegroundService(any())).thenThrow(IllegalStateException("background restriction"))

        coordinator.syncSystemState(
            isRunning = true,
            isPaused = false,
            runningBlockStartTime = LocalTime.of(9, 15),
            isBusinessTrip = false,
            settings = Settings(workTimerNotificationEnabled = true, breakWarningEnabled = true)
        )

        verify(breakWarningScheduler).scheduleWarning(LocalTime.of(9, 15))
        verify(widgetUpdater, never()).updateAll()
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @Test
    fun `syncSystemState updates widgets directly and skips event bus when emitDataChange is false`() = runTest {
        coordinator.syncSystemState(
            isRunning = false,
            isPaused = false,
            settings = Settings(workTimerNotificationEnabled = true, breakWarningEnabled = true),
            emitDataChange = false
        )

        verify(widgetUpdater).updateAll()
        verify(dataChangeEventBus, never()).emit(any())
    }

    @Test
    fun `resume delegates to clockIn without deadlocking on mutex`() = runTest {
        whenever(clockInUseCase(null)).thenReturn(true)
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(
            flow {
                delay(10)
                emit(runningWorkDay)
            }
        )

        val result = coordinator.resume()

        assertThat(result).isTrue()
        verify(clockInUseCase).invoke(null)
        verify(dataChangeEventBus).emit(DataChangeEvent.WorkDayChanged)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `concurrent clockIn and clockOut are serialized by mutex without interleaving`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var clockOutStartedDuringClockIn = false
        var clockInFinished = false

        whenever(clockInUseCase(null)).thenReturn(true)
        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(
            flow {
                gate.await()
                clockInFinished = true
                emit(runningWorkDay)
            }
        )
        whenever(autoClockOutUseCase()).doAnswer {
            if (!clockInFinished) {
                clockOutStartedDuringClockIn = true
            }
            true
        }

        val job1 = async { coordinator.clockIn() }
        runCurrent()
        val job2 = async { coordinator.clockOut() }
        runCurrent()

        assertThat(clockOutStartedDuringClockIn).isFalse()

        gate.complete(Unit)
        assertThat(job1.await()).isTrue()
        assertThat(job2.await()).isTrue()
        assertThat(clockOutStartedDuringClockIn).isFalse()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `concurrent syncSystemState and clockOut are serialized by mutex`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var syncFinished = false
        var clockOutStartedDuringSync = false

        whenever(workDayRepository.getWorkDay(TestDates.FRIDAY)).thenReturn(
            flow {
                gate.await()
                syncFinished = true
                emit(runningWorkDay)
            }
        )
        whenever(autoClockOutUseCase()).doAnswer {
            if (!syncFinished) {
                clockOutStartedDuringSync = true
            }
            true
        }

        val job1 = async { coordinator.syncSystemState() }
        runCurrent()
        val job2 = async { coordinator.clockOut() }
        runCurrent()

        assertThat(clockOutStartedDuringSync).isFalse()

        gate.complete(Unit)
        job1.await()
        assertThat(job2.await()).isTrue()
        assertThat(clockOutStartedDuringSync).isFalse()
    }
}
