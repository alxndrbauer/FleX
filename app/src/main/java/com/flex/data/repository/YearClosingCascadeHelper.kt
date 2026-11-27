package com.flex.data.repository

import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.data.local.entity.TimeBlockEntity
import com.flex.data.local.entity.WorkDayEntity
import com.flex.domain.model.DayType
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import kotlinx.coroutines.flow.firstOrNull
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YearClosingCascadeHelper @Inject constructor(
    private val workDayDao: WorkDayDao,
    private val timeBlockDao: TimeBlockDao,
    private val settingsRepository: SettingsRepository,
    private val calculateFlextime: CalculateFlextimeUseCase = CalculateFlextimeUseCase(CalculateDayWorkTimeUseCase())
) {
    suspend fun cascadeIfNeeded(affectedYear: Int) {
        val settings = settingsRepository.getSettings().firstOrNull() ?: return
        if (affectedYear >= settings.settingsYear) return

        val closings = runCatching { settingsRepository.getYearClosings() }.getOrNull()
            ?.firstOrNull()
            .orEmpty()
            .associateBy { it.year }
        if (closings.isEmpty()) return

        val startYear = closings.keys
            .filter { it >= affectedYear && it < settings.settingsYear }
            .minOrNull() ?: return

        val workTimeRules = settingsRepository.getWorkTimeRules().firstOrNull().orEmpty()

        var prevEndFlex = closings[startYear]?.startFlextimeMinutes ?: 0
        var prevEndOvertime = closings[startYear]?.startOvertimeMinutes ?: 0
        var prevRemaining = 0
        var prevManual = false

        for (y in startYear until settings.settingsYear) {
            val existing = closings[y]
            val startFlex = if (y == startYear) existing?.startFlextimeMinutes ?: prevEndFlex else prevEndFlex
            val startOvertime = if (y == startYear) existing?.startOvertimeMinutes ?: prevEndOvertime else prevEndOvertime
            val carryOver = if (y == startYear || prevManual) {
                existing?.carryOverVacationDays ?: prevRemaining
            } else {
                prevRemaining
            }
            val annual = existing?.annualVacationDays ?: settings.annualVacationDays
            val special = existing?.specialVacationDays ?: settings.specialVacationDays
            val specialPaidOut = existing?.specialVacationPaidOut ?: false

            val startStr = LocalDate.of(y, 1, 1).toString()
            val endStr = LocalDate.of(y, 12, 31).toString()
            val dayEntities = workDayDao.getWorkDaysBetweenSync(startStr, endStr)
            val blocksByDayId = if (dayEntities.isEmpty()) {
                emptyMap()
            } else {
                dayEntities.map { it.id }
                    .chunked(500)
                    .flatMap { chunk -> timeBlockDao.getTimeBlocksForDays(chunk) }
                    .groupBy { it.workDayId }
            }
            val actualDays = dayEntities
                .filter { !it.isPlanned }
                .map { entity ->
                    entity.toDomain().copy(
                        timeBlocks = blocksByDayId[entity.id]?.map { it.toDomain() } ?: emptyList()
                    )
                }

            val usedVacation = actualDays.count { it.dayType == DayType.VACATION }
            val yearSettings = settings.copy(
                settingsYear = y,
                annualVacationDays = annual,
                carryOverVacationDays = carryOver,
                specialVacationDays = special,
                specialVacationPaidOut = specialPaidOut,
                initialFlextimeMinutes = startFlex,
                initialOvertimeMinutes = startOvertime
            )
            val balance = calculateFlextime(actualDays, yearSettings, null, workTimeRules)
            val endFlex = balance.totalMinutes.toInt()
            val endOvertime = balance.overtimeMinutes.toInt()
            val remaining = maxOf(0, annual + carryOver - usedVacation)
            val manual = existing?.carryOverToNextYearManual ?: false

            if (existing != null) {
                val updated = existing.copy(
                    carryOverVacationDays = carryOver,
                    startFlextimeMinutes = startFlex,
                    startOvertimeMinutes = startOvertime,
                    endFlextimeMinutes = endFlex,
                    endOvertimeMinutes = endOvertime,
                    usedVacationDays = usedVacation
                )
                settingsRepository.saveYearClosing(updated)
            }

            prevEndFlex = endFlex
            prevEndOvertime = endOvertime
            prevRemaining = remaining
            prevManual = manual
        }

        val updatedCarryOver = if (prevManual) settings.carryOverVacationDays else prevRemaining
        settingsRepository.saveSettings(
            settings.copy(
                initialFlextimeMinutes = prevEndFlex,
                initialOvertimeMinutes = prevEndOvertime,
                carryOverVacationDays = updatedCarryOver
            )
        )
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
