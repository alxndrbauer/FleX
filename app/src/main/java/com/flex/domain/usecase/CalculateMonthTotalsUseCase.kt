package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.effectiveDailyTarget
import com.flex.domain.model.effectiveWorkDays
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
            if (day.date.dayOfWeek in workTimeRules.effectiveWorkDays(day.date) &&
                !PublicHolidays.isHoliday(day.date)
            ) {
                workTimeRules.effectiveDailyTarget(day.date, settings).toLong()
            } else {
                0L
            }
        }

        var holidayCreditMinutes = 0L
        var targetMinutes = 0L
        var targetMinutesToDate = 0L

        for (day in 1..month.lengthOfMonth()) {
            val date = month.atDay(day)
            if (date.dayOfWeek in workTimeRules.effectiveWorkDays(date)) {
                val dailyTarget = workTimeRules.effectiveDailyTarget(date, settings).toLong()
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
