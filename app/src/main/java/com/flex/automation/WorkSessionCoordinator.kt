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
    suspend fun clockIn(locationOverride: WorkLocation? = null): Boolean {
        val clockedIn = clockInUseCase(locationOverride)
        if (!clockedIn) return false
        syncSystemState(isRunning = true, isPaused = false)
        return true
    }

    suspend fun autoClockIn(): Long? {
        val blockId = autoClockInUseCase() ?: return null
        syncSystemState(isRunning = true, isPaused = false)
        return blockId
    }

    suspend fun clockOut(): Boolean {
        val clockedOut = autoClockOutUseCase()
        if (!clockedOut) return false
        syncSystemState(isRunning = false, isPaused = false)
        return true
    }

    suspend fun pause(): Boolean {
        val paused = pauseWorkUseCase()
        if (!paused) return false
        syncSystemState(isRunning = false, isPaused = true)
        return true
    }

    suspend fun resume(locationOverride: WorkLocation? = null): Boolean {
        return clockIn(locationOverride)
    }

    suspend fun switchLocation(targetLocation: WorkLocation? = null): Boolean {
        val switched = switchLocationUseCase(targetLocation)
        if (!switched) return false
        syncSystemState(isRunning = true, isPaused = false)
        return true
    }

    suspend fun undoAutoClock() {
        undoAutoClockUseCase()
        syncSystemState()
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
    ) {
        val needsWorkDay = isRunning == null ||
            (isRunning && (runningBlockStartTime == null || isBusinessTrip == null))
        val workDay = if (needsWorkDay) {
            workDayRepository.getWorkDay(LocalDate.now(clock)).first()
        } else {
            null
        }
        val runningBlock = workDay?.timeBlocks?.find { it.endTime == null }
        val effectiveRunning = isRunning ?: (runningBlock != null)
        val effectivePaused = isPaused ?: pausePreferences.isPaused

        if (effectiveRunning) {
            val effectiveSettings = settings ?: settingsRepository.getSettings().first()
            val effectiveIsBusinessTrip = isBusinessTrip ?: (workDay?.dayType == DayType.BUSINESS_TRIP)
            val effectiveStartTime = runningBlockStartTime
                ?: runningBlock?.startTime
                ?: LocalTime.now(clock).withSecond(0).withNano(0)

            if (effectiveSettings.breakWarningEnabled && !effectiveIsBusinessTrip) {
                breakWarningScheduler.scheduleWarning(effectiveStartTime)
            } else {
                breakWarningScheduler.cancelWarning()
            }
            startWorkTimerIfEnabled(effectiveSettings)
        } else if (effectivePaused) {
            val effectiveSettings = settings ?: settingsRepository.getSettings().first()
            breakWarningScheduler.cancelWarning()
            startWorkTimerIfEnabled(effectiveSettings)
        } else {
            breakWarningScheduler.cancelWarning()
            try {
                context.stopService(Intent(context, WorkTimerService::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop WorkTimerService", e)
            }
        }

        try {
            TileService.requestListeningState(
                context,
                ComponentName(context, QuickSettingsTileService::class.java)
            )
        } catch (_: Exception) {}

        runCatching { widgetUpdater.updateAll() }
            .onFailure { Log.e(TAG, "Failed to update widgets", it) }

        if (emitDataChange) {
            dataChangeEventBus.emit(DataChangeEvent.WorkDayChanged)
        }
    }

    private companion object {
        const val TAG = "WorkSessionCoordinator"
    }
}
