package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.effectiveDailyTarget
import com.flex.domain.model.effectiveWorkDays
import com.flex.domain.model.getRuleForDate
import com.flex.domain.model.hasDailyWorkTarget
import java.time.YearMonth
import kotlin.math.roundToLong
import javax.inject.Inject

data class DayFlextimeDelta(
    val flextimeDeltaMinutes: Long,
    val overtimeDeltaMinutes: Long
)

class CalculateFlextimeUseCase @Inject constructor(
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase
) {

    fun calculateDayDelta(
        day: WorkDay,
        settings: Settings,
        availableOvertimeBefore: Long,
        workTimeRules: List<WorkTimeRule> = emptyList()
    ): DayFlextimeDelta = calculateDayDelta(
        day = day,
        settings = settings,
        availableOvertimeBefore = availableOvertimeBefore,
        workTimeRules = workTimeRules
    ) { blocks, isBusinessTrip ->
        if (isBusinessTrip) calculateDayWorkTime(blocks, isBusinessTrip = true)
        else calculateDayWorkTime(blocks)
    }

    operator fun invoke(
        workDays: List<WorkDay>,
        settings: Settings,
        yearMonth: YearMonth? = null,
        workTimeRules: List<WorkTimeRule> = emptyList()
    ): FlextimeBalance {
        var earnedMinutes = 0L
        var overtimeMinutes = 0L

        // Chronological order: an overtime day may only consume overtime earned before it.
        for (day in workDays.sortedBy { it.date }) {
            val delta = calculateDayDelta(
                day = day,
                settings = settings,
                availableOvertimeBefore = settings.initialOvertimeMinutes + overtimeMinutes,
                workTimeRules = workTimeRules
            )
            earnedMinutes += delta.flextimeDeltaMinutes
            overtimeMinutes += delta.overtimeDeltaMinutes
        }

        val total = settings.initialFlextimeMinutes + earnedMinutes

        // Dynamic target: actual work days per rule × daily target for each date
        var targetMinutes = 0L
        if (yearMonth != null) {
            for (day in 1..yearMonth.lengthOfMonth()) {
                val date = yearMonth.atDay(day)
                if (date.dayOfWeek in workTimeRules.effectiveWorkDays(date) && !PublicHolidays.isHoliday(date)) {
                    targetMinutes += workTimeRules.effectiveDailyTarget(date, settings)
                }
            }
        }

        return FlextimeBalance(
            initialMinutes = settings.initialFlextimeMinutes,
            earnedMinutes = earnedMinutes,
            totalMinutes = total,
            targetMinutes = targetMinutes,
            overtimeMinutes = settings.initialOvertimeMinutes + overtimeMinutes,
            earnedOvertimeMinutes = overtimeMinutes
        )
    }

    /**
     * Overtime balance at the start of [yearMonth]: the settings' initial balance plus all earlier
     * actual (non-planned) days. Days in [yearMonth] or later are ignored.
     */
    fun overtimeBalanceAtStart(
        workDays: List<WorkDay>,
        settings: Settings,
        yearMonth: YearMonth,
        workTimeRules: List<WorkTimeRule> = emptyList()
    ): Long {
        val earlier = workDays.filter { !it.isPlanned && YearMonth.from(it.date).isBefore(yearMonth) }
        return invoke(earlier, settings, null, workTimeRules).overtimeMinutes
    }

    companion object {
        /** Minutes of a daily target covered by the overtime balance; a balance <= 0 covers nothing. */
        fun overtimeCoverage(dailyTarget: Int, availableOvertime: Long): Long =
            minOf(maxOf(availableOvertime, 0L), dailyTarget.toLong())

        fun calculateDayDelta(
            day: WorkDay,
            settings: Settings,
            availableOvertimeBefore: Long,
            workTimeRules: List<WorkTimeRule> = emptyList(),
            dayWorkTime: (List<com.flex.domain.model.TimeBlock>, Boolean) -> DayWorkTimeResult
        ): DayFlextimeDelta {
            val dailyTarget = workTimeRules.effectiveDailyTarget(day.date, settings)
            return when (day.dayType) {
                DayType.WORK, DayType.BUSINESS_TRIP -> {
                    val result = dayWorkTime(day.timeBlocks, day.dayType == DayType.BUSINESS_TRIP)
                    val isNonWorkingDay = day.date.dayOfWeek !in workTimeRules.effectiveWorkDays(day.date)
                    val flexDelta = if (isNonWorkingDay) result.netMinutes else result.netMinutes - dailyTarget
                    DayFlextimeDelta(flextimeDeltaMinutes = flexDelta, overtimeDeltaMinutes = 0L)
                }
                DayType.SATURDAY_BONUS -> {
                    val result = dayWorkTime(day.timeBlocks, false)
                    DayFlextimeDelta(
                        flextimeDeltaMinutes = result.netMinutes,
                        overtimeDeltaMinutes = (result.netMinutes * 0.5).roundToLong()
                    )
                }
                DayType.FLEX_DAY -> DayFlextimeDelta(
                    flextimeDeltaMinutes = -dailyTarget.toLong(),
                    overtimeDeltaMinutes = 0L
                )
                DayType.OVERTIME_DAY -> {
                    val ruleForDate = workTimeRules.getRuleForDate(day.date)
                    if (hasDailyWorkTarget(day.date, settings.dailyWorkMinutes, ruleForDate)) {
                        val covered = overtimeCoverage(dailyTarget, availableOvertimeBefore)
                        DayFlextimeDelta(
                            flextimeDeltaMinutes = -(dailyTarget.toLong() - covered),
                            overtimeDeltaMinutes = -covered
                        )
                    } else {
                        DayFlextimeDelta(0L, 0L)
                    }
                }
                DayType.VACATION, DayType.SPECIAL_VACATION, DayType.SICK_DAY -> DayFlextimeDelta(0L, 0L)
            }
        }
    }
}
