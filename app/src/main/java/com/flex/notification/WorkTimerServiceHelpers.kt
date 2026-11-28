package com.flex.notification

import com.flex.data.local.PausePreferences
import com.flex.domain.model.DayType
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Clock
import java.time.LocalDate

internal data class PauseStartCommandState(
    val isPaused: Boolean,
    val pauseStartTime: Long
)

internal sealed interface TimerCollectAction {
    data object StopService : TimerCollectAction
    data object Running : TimerCollectAction
    data class Paused(
        val netMinutes: Long,
        val location: WorkLocation,
        val isBusinessTrip: Boolean
    ) : TimerCollectAction
}

internal fun prepareStartCommandPauseState(
    pausePreferences: PausePreferences
): PauseStartCommandState {
    pausePreferences.clearIfStale()
    return PauseStartCommandState(
        isPaused = pausePreferences.isPaused,
        pauseStartTime = pausePreferences.pauseStartTime
    )
}

internal fun refreshDateAndPauseState(
    clock: Clock,
    currentDate: MutableStateFlow<LocalDate>,
    pausePreferences: PausePreferences
) {
    val today = LocalDate.now(clock)
    if (currentDate.value != today) {
        currentDate.value = today
    }
    pausePreferences.clearIfStale()
}

internal fun resolveTimerCollectAction(
    workDay: WorkDay?,
    pausePreferences: PausePreferences,
    calculateDayWorkTime: CalculateDayWorkTimeUseCase
): TimerCollectAction {
    pausePreferences.clearIfStale()
    val allBlocks = workDay?.timeBlocks ?: emptyList()
    val runningBlock = allBlocks.find { it.endTime == null }
    val currentPaused = pausePreferences.isPaused

    return when {
        runningBlock == null && !currentPaused -> TimerCollectAction.StopService
        runningBlock != null -> TimerCollectAction.Running
        else -> {
            val isBusinessTrip = workDay?.dayType == DayType.BUSINESS_TRIP
            val workTimeResult = calculateDayWorkTime(allBlocks, isBusinessTrip = isBusinessTrip)
            val lastLocation = allBlocks.lastOrNull()?.location ?: workDay?.location ?: WorkLocation.OFFICE
            TimerCollectAction.Paused(
                netMinutes = workTimeResult.netMinutes,
                location = lastLocation,
                isBusinessTrip = isBusinessTrip
            )
        }
    }
}
