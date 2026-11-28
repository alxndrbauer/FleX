package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.Settings
import com.flex.domain.model.SyncPlannedDaysResult
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.effectiveDailyTarget
import com.flex.domain.model.effectiveWorkDays
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import java.time.YearMonth
import javax.inject.Inject

class SyncPlannedDaysWithWorkTimeRuleUseCase @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val settingsRepository: SettingsRepository,
    private val getSettings: GetSettingsUseCase,
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase
) {

    suspend fun syncMonth(
        month: YearMonth,
        removeNonWorkDays: Boolean = false,
        previousDailyMinutes: Int? = null
    ): SyncPlannedDaysResult {
        val settings = getSettings().first()
        val rules = settingsRepository.getWorkTimeRules().first()
        val days = workDayRepository.getWorkDaysForMonth(month).firstOrNull() ?: emptyList()
        val plannedDays = days.filter { it.isPlanned && it.dayType.isWorkLike }

        var updatedCount = 0
        var removedCount = 0
        var untouchedCustomCount = 0

        val knownStandardDurations = (rules.map { it.dailyWorkMinutes } +
            settings.dailyWorkMinutes +
            listOfNotNull(previousDailyMinutes)
        ).toSet()

        for (day in plannedDays) {
            val activeWorkDays = rules.effectiveWorkDays(day.date)
            val targetDailyMinutes = rules.effectiveDailyTarget(day.date, settings)
            val isPublicHoliday = PublicHolidays.isHoliday(day.date)
            val isNonWorkDay = day.date.dayOfWeek !in activeWorkDays &&
                day.dayType != DayType.SATURDAY_BONUS

            if (isPublicHoliday || (removeNonWorkDays && isNonWorkDay)) {
                workDayRepository.deleteWorkDay(day)
                removedCount++
            } else {
                val currentNetMinutes = netMinutesFor(day)
                if (currentNetMinutes == targetDailyMinutes.toLong() && day.timeBlocks.isNotEmpty()) {
                    // Tag entspricht bereits der aktuellen Regel
                    continue
                }

                val isStandard = isStandardDuration(
                    day = day,
                    currentNetMinutes = currentNetMinutes,
                    targetDailyMinutes = targetDailyMinutes,
                    previousDailyMinutes = previousDailyMinutes,
                    knownStandardDurations = knownStandardDurations
                )

                if (!isStandard) {
                    untouchedCustomCount++
                } else {
                    replacePlannedTimeBlock(day, settings, targetDailyMinutes)
                    updatedCount++
                }
            }
        }

        return SyncPlannedDaysResult(
            updatedDaysCount = updatedCount,
            removedDaysCount = removedCount,
            untouchedCustomDaysCount = untouchedCustomCount
        )
    }

    suspend fun syncRange(
        fromMonth: YearMonth,
        toMonth: YearMonth? = null,
        removeNonWorkDays: Boolean = false,
        previousDailyMinutes: Int? = null
    ): SyncPlannedDaysResult {
        val endMonth = toMonth ?: fromMonth.plusMonths(11)
        var updated = 0
        var removed = 0
        var untouched = 0
        var current = fromMonth

        while (!current.isAfter(endMonth)) {
            val result = syncMonth(current, removeNonWorkDays, previousDailyMinutes)
            updated += result.updatedDaysCount
            removed += result.removedDaysCount
            untouched += result.untouchedCustomDaysCount
            current = current.plusMonths(1)
        }

        return SyncPlannedDaysResult(
            updatedDaysCount = updated,
            removedDaysCount = removed,
            untouchedCustomDaysCount = untouched
        )
    }

    suspend fun countAffectedPlannedDays(
        fromMonth: YearMonth,
        toMonth: YearMonth? = null
    ): Int {
        val endMonth = toMonth ?: fromMonth.plusMonths(11)
        var count = 0
        var current = fromMonth

        while (!current.isAfter(endMonth)) {
            val days = workDayRepository.getWorkDaysForMonth(current).firstOrNull() ?: emptyList()
            count += days.count { it.isPlanned && it.dayType.isWorkLike }
            current = current.plusMonths(1)
        }

        return count
    }

    /**
     * Returns true if [days] in [month] contain planned work-like days that deviate
     * from [workTimeRules] / [settings] (either on non-workdays or with a syncable duration).
     */
    fun canSyncPlannedDays(
        days: List<WorkDay>,
        month: YearMonth,
        workTimeRules: List<WorkTimeRule>,
        settings: Settings
    ): Boolean {
        val plannedWorkDays = days.filter {
            it.isPlanned && it.dayType.isWorkLike && YearMonth.from(it.date) == month
        }
        if (plannedWorkDays.isEmpty()) return false

        if (plannedWorkDays.any {
                PublicHolidays.isHoliday(it.date) ||
                    (it.date.dayOfWeek !in workTimeRules.effectiveWorkDays(it.date) &&
                        it.dayType != DayType.SATURDAY_BONUS)
            }
        ) {
            return true
        }

        if (plannedWorkDays.any { it.timeBlocks.isEmpty() }) return true

        return syncCandidateGroups(plannedWorkDays, workTimeRules, settings).isNotEmpty()
    }

    /**
     * Detects the most frequent deviating standard/repeated daily duration among planned
     * work-like days in [month], to pass as `previousDailyMinutes` to [syncMonth].
     */
    fun detectPreviousDailyMinutes(
        days: List<WorkDay>,
        month: YearMonth,
        workTimeRules: List<WorkTimeRule>,
        settings: Settings
    ): Int? {
        val plannedWorkDays = days.filter {
            it.isPlanned && it.dayType.isWorkLike && YearMonth.from(it.date) == month
        }
        return syncCandidateGroups(plannedWorkDays, workTimeRules, settings)
            .maxByOrNull { it.value }
            ?.key
    }

    private fun syncCandidateGroups(
        plannedWorkDays: List<WorkDay>,
        workTimeRules: List<WorkTimeRule>,
        settings: Settings
    ): Map<Int, Int> {
        val knownStandardDurations = (
            workTimeRules.map { it.dailyWorkMinutes } + settings.dailyWorkMinutes
            ).toSet()

        return plannedWorkDays
            .filter { !PublicHolidays.isHoliday(it.date) && it.timeBlocks.isNotEmpty() }
            .mapNotNull { day ->
                val targetDailyMinutes = workTimeRules.effectiveDailyTarget(day.date, settings)
                val netMinutes = netMinutesFor(day).toInt()
                netMinutes.takeIf { it != targetDailyMinutes }
            }
            .groupingBy { it }
            .eachCount()
            .filter { (duration, count) -> duration in knownStandardDurations || count > 1 }
    }

    private fun isStandardDuration(
        day: WorkDay,
        currentNetMinutes: Long,
        targetDailyMinutes: Int,
        previousDailyMinutes: Int?,
        knownStandardDurations: Set<Int>
    ): Boolean {
        val duration = currentNetMinutes.toInt()
        val effectivePrevious = previousDailyMinutes?.takeIf { it != targetDailyMinutes }
        return day.timeBlocks.isEmpty() || if (effectivePrevious != null) {
            duration == effectivePrevious || duration in knownStandardDurations
        } else {
            duration in knownStandardDurations
        }
    }

    private suspend fun replacePlannedTimeBlock(
        day: WorkDay,
        settings: Settings,
        targetDailyMinutes: Int
    ) {
        day.timeBlocks.forEach { workDayRepository.deleteTimeBlock(it) }
        val start = settings.defaultStartTime
        val end = start.plusMinutes(targetDailyMinutes.toLong())
        workDayRepository.saveTimeBlock(
            TimeBlock(
                workDayId = day.id,
                startTime = start,
                endTime = end,
                isDuration = true,
                location = day.location
            )
        )
    }

    private fun netMinutesFor(day: WorkDay): Long =
        if (day.dayType == DayType.BUSINESS_TRIP) {
            calculateDayWorkTime(day.timeBlocks, isBusinessTrip = true).netMinutes
        } else {
            calculateDayWorkTime(day.timeBlocks).netMinutes
        }
}
