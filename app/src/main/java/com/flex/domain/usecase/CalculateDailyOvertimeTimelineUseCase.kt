package com.flex.domain.usecase

import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import java.time.LocalDate
import javax.inject.Inject

data class DailyOvertimeTimeline(
    val baseFlextimeMinutes: Long,
    val overtimeAtStart: Long,
    val overtimeAfterDate: Map<LocalDate, Long>,
    val dailyFlextimeByDate: Map<LocalDate, Long>,
    val cumulativeFlextimeByDate: Map<LocalDate, Long>
) {
    fun overtimeMinutesBefore(date: LocalDate): Long =
        CalculateDailyOvertimeTimelineUseCase.overtimeMinutesBefore(
            date = date,
            overtimeAtStart = overtimeAtStart,
            overtimeAfterDate = overtimeAfterDate
        )
}

/**
 * Computes day-by-day flextime and overtime progression across [monthDays] starting from
 * the balances accumulated in [previousDays].
 */
class CalculateDailyOvertimeTimelineUseCase @Inject constructor(
    private val calculateFlextime: CalculateFlextimeUseCase
) {

    operator fun invoke(
        previousDays: List<WorkDay>,
        monthDays: List<WorkDay>,
        settings: Settings,
        workTimeRules: List<WorkTimeRule> = emptyList()
    ): DailyOvertimeTimeline {
        val baseFlex = calculateFlextime(previousDays, settings, null, workTimeRules)
        val baseFlextimeMinutes = baseFlex.totalMinutes
        val overtimeAtStart = baseFlex.overtimeMinutes

        var currentFlex = baseFlextimeMinutes
        var runningOvertime = overtimeAtStart
        val overtimeAfterDate = mutableMapOf<LocalDate, Long>()
        val dailyFlextimeByDate = mutableMapOf<LocalDate, Long>()
        val cumulativeFlextimeByDate = mutableMapOf<LocalDate, Long>()

        for (day in monthDays.sortedBy { it.date }) {
            val delta = calculateFlextime.calculateDayDelta(
                day = day,
                settings = settings,
                availableOvertimeBefore = runningOvertime,
                workTimeRules = workTimeRules
            )
            val singleDayEarned = delta.flextimeDeltaMinutes
            runningOvertime += delta.overtimeDeltaMinutes
            currentFlex += singleDayEarned
            overtimeAfterDate[day.date] = runningOvertime
            dailyFlextimeByDate[day.date] = singleDayEarned
            cumulativeFlextimeByDate[day.date] = currentFlex
        }

        return DailyOvertimeTimeline(
            baseFlextimeMinutes = baseFlextimeMinutes,
            overtimeAtStart = overtimeAtStart,
            overtimeAfterDate = overtimeAfterDate,
            dailyFlextimeByDate = dailyFlextimeByDate,
            cumulativeFlextimeByDate = cumulativeFlextimeByDate
        )
    }

    companion object {
        fun overtimeMinutesBefore(
            date: LocalDate,
            overtimeAtStart: Long,
            overtimeAfterDate: Map<LocalDate, Long>
        ): Long = overtimeAfterDate.entries
            .filter { it.key.isBefore(date) }
            .maxByOrNull { it.key }
            ?.value
            ?: overtimeAtStart
    }
}
