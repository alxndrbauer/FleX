package com.flex.domain.usecase

import com.flex.domain.model.AutoClockInPlannedDaySnapshot
import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.AutoClockStateRepository
import com.flex.domain.repository.WorkDayRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

class AutoClockInUseCase @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val autoClockStateRepository: AutoClockStateRepository,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    suspend operator fun invoke(): Long? {
        val today = LocalDate.now(clock)
        if (PublicHolidays.isHoliday(today)) return null
        return clockInOnWorkday(today)
    }

    private suspend fun clockInOnWorkday(today: LocalDate): Long? {
        val existingDay = workDayRepository.getWorkDay(today).first()
        if (existingDay?.timeBlocks?.any { it.endTime == null } == true) return null

        val now = LocalTime.now(clock).withSecond(0).withNano(0)
        val plannedDurationBlocks = existingDay
            ?.takeIf { it.isPlanned }
            ?.timeBlocks
            ?.filter { it.isDuration }
            .orEmpty()

        autoClockStateRepository.lastAutoClockInPlannedDaySnapshot = existingDay
            ?.takeIf { it.isPlanned }
            ?.let {
                AutoClockInPlannedDaySnapshot(
                    workDayId = it.id,
                    date = it.date,
                    wasPlanned = it.isPlanned,
                    durationBlocks = plannedDurationBlocks
                )
            }
        plannedDurationBlocks.forEach { workDayRepository.deleteTimeBlock(it) }

        val workDayId = if (existingDay == null) {
            workDayRepository.saveWorkDay(
                WorkDay(date = today, location = WorkLocation.OFFICE, dayType = DayType.WORK)
            )
        } else {
            if (existingDay.isPlanned) {
                workDayRepository.saveWorkDay(
                    existingDay.copy(isPlanned = false)
                )
            }
            existingDay.id
        }

        val blockId = workDayRepository.saveTimeBlock(
            TimeBlock(workDayId = workDayId, startTime = now, location = WorkLocation.OFFICE)
        )
        autoClockStateRepository.lastAutoTimeBlockId = blockId
        return blockId
    }
}
