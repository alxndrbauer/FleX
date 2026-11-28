package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.PauseStateRepository
import com.flex.domain.repository.WorkDayRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

class ClockInUseCase @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val pauseStateRepository: PauseStateRepository,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    suspend operator fun invoke(locationOverride: WorkLocation? = null): Boolean {
        val today = LocalDate.now(clock)
        if (PublicHolidays.isHoliday(today)) return false
        return clockInOnWorkday(today, locationOverride)
    }

    private suspend fun clockInOnWorkday(today: LocalDate, locationOverride: WorkLocation?): Boolean {
        val existingDay = workDayRepository.getWorkDay(today).first()
        if (existingDay?.timeBlocks?.any { it.endTime == null } == true) return false

        pauseStateRepository.clearPause()

        val isBT = existingDay?.dayType == DayType.BUSINESS_TRIP
        val location = if (isBT) {
            WorkLocation.OFFICE
        } else {
            locationOverride
                ?: existingDay?.timeBlocks?.lastOrNull()?.location
                ?: existingDay?.location
                ?: WorkLocation.OFFICE
        }
        val now = LocalTime.now(clock).withSecond(0).withNano(0)

        existingDay
            ?.takeIf { it.isPlanned }
            ?.timeBlocks
            ?.filter { it.isDuration }
            ?.forEach { workDayRepository.deleteTimeBlock(it) }

        val workDayId = if (existingDay == null) {
            workDayRepository.saveWorkDay(
                WorkDay(date = today, location = location, dayType = DayType.WORK)
            )
        } else {
            if (existingDay.isPlanned || existingDay.location != location) {
                workDayRepository.saveWorkDay(
                    existingDay.copy(isPlanned = false, location = location)
                )
            }
            existingDay.id
        }

        workDayRepository.saveTimeBlock(
            TimeBlock(workDayId = workDayId, startTime = now, location = location)
        )
        return true
    }
}
