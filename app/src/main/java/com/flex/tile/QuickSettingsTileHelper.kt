package com.flex.tile

import com.flex.automation.WorkSessionCoordinator
import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

private const val MINUTES_PER_HOUR = 60L

internal data class TilePresentation(
    val isActive: Boolean,
    val subtitle: String
)

internal fun resolveTilePresentation(
    workDay: WorkDay?,
    isPaused: Boolean,
    today: LocalDate,
    now: LocalTime,
    calculateDayWorkTime: CalculateDayWorkTimeUseCase
): TilePresentation {
    val runningBlock = workDay?.timeBlocks?.find { it.endTime == null }
    return when {
        runningBlock != null -> {
            val isBusinessTrip = workDay.dayType == DayType.BUSINESS_TRIP
            val blocks = workDay.timeBlocks.map {
                if (it.endTime == null) it.copy(endTime = now) else it
            }
            val netMinutes = calculateDayWorkTime(blocks, isBusinessTrip = isBusinessTrip).netMinutes
            val loc = when {
                isBusinessTrip -> "Dienstreise"
                runningBlock.location == WorkLocation.HOME_OFFICE -> "Home-Office"
                else -> "Büro"
            }
            val h = netMinutes / MINUTES_PER_HOUR
            val m = netMinutes % MINUTES_PER_HOUR
            val dur = String.format(Locale.getDefault(), "%d:%02d h", h, m)
            TilePresentation(isActive = true, subtitle = "$dur · $loc")
        }
        isPaused -> TilePresentation(isActive = false, subtitle = "In Pause")
        PublicHolidays.isHoliday(today) -> TilePresentation(isActive = false, subtitle = "Feiertag")
        else -> TilePresentation(isActive = false, subtitle = "Ausgestempelt")
    }
}

internal suspend fun observeTileWorkDay(
    workDayRepository: WorkDayRepository,
    today: LocalDate,
    onWorkDay: (WorkDay?) -> Unit
) {
    workDayRepository.getWorkDay(today).collect { workDay ->
        onWorkDay(workDay)
    }
}

internal suspend fun handleTileClick(
    today: LocalDate,
    workDayRepository: WorkDayRepository,
    workSessionCoordinator: WorkSessionCoordinator,
    onHolidayBlocked: () -> Unit,
    onUpdatedWorkDay: (WorkDay?) -> Unit
) {
    val workDay = runCatching {
        workDayRepository.getWorkDay(today).first()
    }.getOrNull()
    val isClockRunning = workDay?.timeBlocks?.any { it.endTime == null } == true

    if (isClockRunning) {
        workSessionCoordinator.clockOut()
    } else {
        val clockedIn = workSessionCoordinator.clockIn()
        if (!clockedIn && PublicHolidays.isHoliday(today)) {
            onHolidayBlocked()
        }
    }

    val updatedWorkDay = runCatching {
        workDayRepository.getWorkDay(today).first()
    }.getOrNull()
    onUpdatedWorkDay(updatedWorkDay)
}
