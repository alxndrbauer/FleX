package com.flex.domain.usecase

import com.flex.domain.model.DEFAULT_WORK_DAYS
import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.getRuleForDate
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class MonthTotals(
    val actualWorkedMinutes: Long,
    val creditMinutes: Long,
    val holidayCreditMinutes: Long,
    val workedMinutes: Long,
    val targetMinutes: Long,
    val targetMinutesToDate: Long
)

class CalculateMonthTotalsUseCase @Inject constructor(
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase
) {
    operator fun invoke(
        month: YearMonth,
        daysForCalc: List<WorkDay>,
        settings: Settings,
        workTimeRules: List<WorkTimeRule> = emptyList(),
        today: LocalDate,
        isCurrentOrPast: Boolean
    ): MonthTotals {
        val workingDaysMonth = daysForCalc.filter { it.dayType.isWorkLike }
        val creditDaysInMonth = daysForCalc.filter { it.dayType in CREDIT_DAY_TYPES }

        val actualWorkedMinutes = workingDaysMonth.sumOf { day ->
            if (day.dayType == DayType.BUSINESS_TRIP) {
                calculateDayWorkTime(day.timeBlocks, isBusinessTrip = true).netMinutes
            } else {
                calculateDayWorkTime(day.timeBlocks).netMinutes
            }
        }

        val creditMinutes = creditDaysInMonth.sumOf { day ->
            val rule = workTimeRules.getRuleForDate(day.date)
            val isWorkDay = if (rule != null) day.date.dayOfWeek in rule.workDays else true
            if (isWorkDay) {
                (rule?.dailyWorkMinutes ?: settings.dailyWorkMinutes).toLong()
            } else {
                0L
            }
        }

        var holidayCreditMinutes = 0L
        var targetMinutes = 0L
        var targetMinutesToDate = 0L

        for (day in 1..month.lengthOfMonth()) {
            val date = month.atDay(day)
            val ruleForDate = workTimeRules.getRuleForDate(date)
            val activeWorkDays = ruleForDate?.workDays ?: DEFAULT_WORK_DAYS
            if (date.dayOfWeek in activeWorkDays) {
                val dailyTarget = (ruleForDate?.dailyWorkMinutes ?: settings.dailyWorkMinutes).toLong()
                targetMinutes += dailyTarget
                if (isCurrentOrPast && !date.isAfter(today)) {
                    targetMinutesToDate += dailyTarget
                }
                if ((!isCurrentOrPast || !date.isAfter(today)) && PublicHolidays.isHoliday(date)) {
                    holidayCreditMinutes += dailyTarget
                }
            }
        }

        return MonthTotals(
            actualWorkedMinutes = actualWorkedMinutes,
            creditMinutes = creditMinutes,
            holidayCreditMinutes = holidayCreditMinutes,
            workedMinutes = actualWorkedMinutes + creditMinutes + holidayCreditMinutes,
            targetMinutes = targetMinutes,
            targetMinutesToDate = targetMinutesToDate
        )
    }

    companion object {
        private val CREDIT_DAY_TYPES = setOf(
            DayType.VACATION,
            DayType.SPECIAL_VACATION,
            DayType.SICK_DAY
        )
    }
}
