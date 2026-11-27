package com.flex.data.repository

import com.flex.calendar.CalendarSyncService
import com.flex.calendar.VacationGroupUtil
import com.flex.calendar.VacationGroupUtil.VACATION_TYPES
import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.data.local.entity.TimeBlockEntity
import com.flex.data.local.entity.WorkDayEntity
import com.flex.domain.model.DayType
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.firstOrNull
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkDayCalendarSyncCoordinator @Inject constructor(
    private val workDayDao: WorkDayDao,
    private val timeBlockDao: TimeBlockDao,
    private val calendarSyncService: CalendarSyncService,
    private val settingsRepository: SettingsRepository
) {
    suspend fun syncAfterSaveWorkDay(savedWorkDay: WorkDay) {
        val settings = settingsRepository.getSettings().firstOrNull() ?: return
        if (!settings.calendarSyncEnabled) return

        if (savedWorkDay.dayType in VACATION_TYPES) {
            val run = findVacationRun(savedWorkDay)
            calendarSyncService.syncVacationGroup(run, settings)
        } else {
            val blocks = timeBlockDao.getTimeBlocksForDays(listOf(savedWorkDay.id))
            val workDayWithBlocks = savedWorkDay.copy(timeBlocks = blocks.map { it.toDomain() })
            calendarSyncService.syncWorkDay(workDayWithBlocks, settings)
        }
    }

    suspend fun deleteAndSyncWorkDay(workDay: WorkDay, deleteEntity: suspend () -> Unit) {
        val settings = settingsRepository.getSettings().firstOrNull()
        if (settings != null && settings.calendarSyncEnabled && workDay.dayType in VACATION_TYPES) {
            val remainingIds = calendarSyncService.deleteGroupEventForWorkDay(workDay.id)
            deleteEntity()
            if (remainingIds.isNotEmpty()) {
                val remainingDays = remainingIds.mapNotNull { workDayDao.getWorkDayById(it)?.toDomain() }
                val runs = VacationGroupUtil.groupConsecutiveRuns(remainingDays)
                runs.forEach { calendarSyncService.syncVacationGroup(it, settings) }
            }
        } else {
            val prefix = settings?.calendarEventPrefix ?: "FleX"
            calendarSyncService.deleteCalendarEvent(workDay, prefix)
            deleteEntity()
        }
    }

    suspend fun syncAfterTimeBlockChange(workDayId: Long) {
        val settings = settingsRepository.getSettings().firstOrNull()
        val workDayEntity = workDayDao.getWorkDayById(workDayId)
        if (settings != null && settings.calendarSyncEnabled && workDayEntity != null) {
            val allBlocks = timeBlockDao.getTimeBlocksForDays(listOf(workDayId))
            val workDay = workDayEntity.toDomain().copy(
                timeBlocks = allBlocks.map { it.toDomain() }
            )
            calendarSyncService.syncWorkDay(workDay, settings)
        }
    }

    private suspend fun findVacationRun(workDay: WorkDay): List<WorkDay> {
        val allOfType = workDayDao.getWorkDaysByType(workDay.dayType.name).map { it.toDomain() }
        val runs = VacationGroupUtil.groupConsecutiveRuns(allOfType)
        return runs.find { run -> run.any { it.id == workDay.id } } ?: listOf(workDay)
    }

    private fun WorkDayEntity.toDomain() = WorkDay(
        id = id,
        date = LocalDate.parse(date),
        location = WorkLocation.valueOf(location),
        dayType = DayType.valueOf(dayType),
        isPlanned = isPlanned,
        note = note
    )

    private fun TimeBlockEntity.toDomain() = TimeBlock(
        id = id,
        workDayId = workDayId,
        startTime = LocalTime.parse(startTime),
        endTime = endTime?.let { LocalTime.parse(it) },
        isDuration = isDuration,
        location = WorkLocation.valueOf(location)
    )
}
