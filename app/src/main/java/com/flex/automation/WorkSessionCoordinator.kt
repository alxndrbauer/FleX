package com.flex.automation

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
import android.util.Log
import com.flex.data.local.PausePreferences
import com.flex.domain.events.DataChangeEvent
import com.flex.domain.events.DataChangeEventBus
import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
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
import com.flex.notification.WorkTimerService
import com.flex.tile.QuickSettingsTileService
import com.flex.widget.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkSessionCoordinator @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val clock: Clock,
    private val workDayRepository: WorkDayRepository,
    private val settingsRepository: SettingsRepository,
    private val pausePreferences: PausePreferences,
    private val clockInUseCase: ClockInUseCase,
    private val autoClockInUseCase: AutoClockInUseCase,
    private val autoClockOutUseCase: AutoClockOutUseCase,
    private val pauseWorkUseCase: PauseWorkUseCase,
    private val switchLocationUseCase: SwitchLocationUseCase,
    private val undoAutoClockUseCase: UndoAutoClockUseCase,
    private val breakWarningScheduler: BreakWarningScheduler,
    private val dataChangeEventBus: DataChangeEventBus,
    private val widgetUpdater: WidgetUpdater
) {
    private val actionMutex = Mutex()

    suspend fun clockIn(locationOverride: WorkLocation? = null): Boolean = actionMutex.withLock {
        clockInInternal(locationOverride)
    }

    suspend fun autoClockIn(): Long? = actionMutex.withLock {
        val blockId = autoClockInUseCase() ?: return@withLock null
        syncSystemStateInternal(isRunning = true, isPaused = false)
        blockId
    }

    suspend fun clockOut(): Boolean = actionMutex.withLock {
        val clockedOut = autoClockOutUseCase()
        if (!clockedOut) return@withLock false
        syncSystemStateInternal(isRunning = false, isPaused = false)
        true
    }

    suspend fun pause(): Boolean = actionMutex.withLock {
        val paused = pauseWorkUseCase()
        if (!paused) return@withLock false
        syncSystemStateInternal(isRunning = false, isPaused = true)
        true
    }

    suspend fun resume(locationOverride: WorkLocation? = null): Boolean = actionMutex.withLock {
        clockInInternal(locationOverride)
    }

    suspend fun switchLocation(targetLocation: WorkLocation? = null): Boolean = actionMutex.withLock {
        val switched = switchLocationUseCase(targetLocation)
        if (!switched) return@withLock false
        syncSystemStateInternal(isRunning = true, isPaused = false)
        true
    }

    suspend fun undoAutoClock() = actionMutex.withLock {
        undoAutoClockUseCase()
        syncSystemStateInternal()
    }

    fun startWorkTimerIfEnabled(settings: Settings) {
        if (!settings.workTimerNotificationEnabled) return
        try {
            context.startForegroundService(
                Intent(context, WorkTimerService::class.java).apply {
                    action = WorkTimerService.ACTION_UPDATE
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start WorkTimerService", e)
        }
    }

    suspend fun syncSystemState(
        isRunning: Boolean? = null,
        isPaused: Boolean? = null,
        runningBlockStartTime: LocalTime? = null,
        isBusinessTrip: Boolean? = null,
        settings: Settings? = null,
        emitDataChange: Boolean = true
    ) = actionMutex.withLock {
        syncSystemStateInternal(
            isRunning = isRunning,
            isPaused = isPaused,
            runningBlockStartTime = runningBlockStartTime,
            isBusinessTrip = isBusinessTrip,
            settings = settings,
            emitDataChange = emitDataChange
        )
    }

    private suspend fun clockInInternal(locationOverride: WorkLocation? = null): Boolean {
        val clockedIn = clockInUseCase(locationOverride)
        if (!clockedIn) return false
        syncSystemStateInternal(isRunning = true, isPaused = false)
        return true
    }

    private suspend fun syncSystemStateInternal(
        isRunning: Boolean? = null,
        isPaused: Boolean? = null,
        runningBlockStartTime: LocalTime? = null,
        isBusinessTrip: Boolean? = null,
        settings: Settings? = null,
        emitDataChange: Boolean = true
    ) {
        val workDay = loadWorkDayIfNeeded(isRunning, runningBlockStartTime, isBusinessTrip)
        val runningBlock = workDay?.timeBlocks?.find { it.endTime == null }
        val effectiveRunning = isRunning ?: (runningBlock != null)
        val effectivePaused = isPaused ?: pausePreferences.isPaused

        syncTimerAndBreakWarning(
            isRunning = effectiveRunning,
            isPaused = effectivePaused,
            runningBlockStartTime = runningBlockStartTime ?: runningBlock?.startTime,
            isBusinessTrip = isBusinessTrip ?: (workDay?.dayType == DayType.BUSINESS_TRIP),
            settings = settings
        )
        requestTileUpdate()

        if (emitDataChange) {
            dataChangeEventBus.emit(DataChangeEvent.WorkDayChanged)
        } else {
            runCatching { widgetUpdater.updateAll() }
                .onFailure { Log.e(TAG, "Failed to update widgets", it) }
        }
    }

    private suspend fun loadWorkDayIfNeeded(
        isRunning: Boolean?,
        runningBlockStartTime: LocalTime?,
        isBusinessTrip: Boolean?
    ): WorkDay? {
        val needsWorkDay = isRunning == null ||
            (isRunning && (runningBlockStartTime == null || isBusinessTrip == null))
        return if (needsWorkDay) {
            workDayRepository.getWorkDay(LocalDate.now(clock)).first()
        } else {
            null
        }
    }

    private suspend fun syncTimerAndBreakWarning(
        isRunning: Boolean,
        isPaused: Boolean,
        runningBlockStartTime: LocalTime?,
        isBusinessTrip: Boolean,
        settings: Settings?
    ) {
        when {
            isRunning -> {
                val effectiveSettings = settings ?: settingsRepository.getSettings().first()
                val effectiveStartTime = runningBlockStartTime
                    ?: LocalTime.now(clock).withSecond(0).withNano(0)
                if (effectiveSettings.breakWarningEnabled && !isBusinessTrip) {
                    breakWarningScheduler.scheduleWarning(effectiveStartTime)
                } else {
                    breakWarningScheduler.cancelWarning()
                }
                startWorkTimerIfEnabled(effectiveSettings)
            }
            isPaused -> {
                val effectiveSettings = settings ?: settingsRepository.getSettings().first()
                breakWarningScheduler.cancelWarning()
                startWorkTimerIfEnabled(effectiveSettings)
            }
            else -> {
                breakWarningScheduler.cancelWarning()
                runCatching {
                    context.stopService(Intent(context, WorkTimerService::class.java))
                }.onFailure { e ->
                    Log.e(TAG, "Failed to stop WorkTimerService", e)
                }
            }
        }
    }

    private fun requestTileUpdate() {
        runCatching {
            TileService.requestListeningState(
                context,
                ComponentName(context, QuickSettingsTileService::class.java)
            )
        }.onFailure { e ->
            Log.w(TAG, "Failed to request tile listening state", e)
        }
    }

    private companion object {
        const val TAG = "WorkSessionCoordinator"
    }
}
