package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.QuotaStatus
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.effectiveDailyTarget
import com.flex.domain.model.effectiveWorkDays
import com.flex.domain.model.getRuleForMonth
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

class CalculateQuotaUseCase @Inject constructor(
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase,
    private val clock: Clock = Clock.systemDefaultZone()
) {

    companion object {
        val NEUTRAL_DAY_TYPES = setOf(
            DayType.VACATION,
            DayType.SPECIAL_VACATION,
            DayType.FLEX_DAY,
            DayType.SICK_DAY,
            DayType.OVERTIME_DAY
        )
    }

    operator fun invoke(
        workDays: List<WorkDay>,
        settings: Settings,
        yearMonth: YearMonth,
        quotaPercent: Int = settings.officeQuotaPercent,
        quotaMinDays: Int = settings.officeQuotaMinDays,
        workTimeRules: List<WorkTimeRule> = emptyList()
    ): QuotaStatus {
        val neutralTypes = NEUTRAL_DAY_TYPES
        val workingDays = workDays.filter { it.dayType !in neutralTypes }

        var officeMinutes = 0L
        var homeOfficeMinutes = 0L
        var totalWorkedMinutes = 0L
        var officeDays = 0
        var homeOfficeDays = 0

        for (day in workingDays) {
            val dayResult = if (day.dayType == DayType.BUSINESS_TRIP) {
                calculateDayWorkTime(day.timeBlocks, isBusinessTrip = true)
            } else {
                calculateDayWorkTime(day.timeBlocks)
            }
            val split = CalculateDayWorkTimeUseCase.splitLocationMinutes(day, dayResult)
            totalWorkedMinutes += split.totalNetMinutes

            // Only count days that have at least one completed block
            val hasCompletedBlocks = day.timeBlocks.any { it.endTime != null }
            if (hasCompletedBlocks) {
                if (split.officeGrossMinutes >= split.homeOfficeGrossMinutes) officeDays++ else homeOfficeDays++
            }
            officeMinutes += split.officeNetMinutes
            homeOfficeMinutes += split.homeOfficeNetMinutes
        }

        fun getMonthlyTarget(ym: YearMonth): Int {
            return workTimeRules.getRuleForMonth(ym)?.monthlyWorkMinutes ?: settings.monthlyWorkMinutes
        }

        val neutralDays = workDays.filter { it.dayType in neutralTypes }
        val neutralDaysDeduction = neutralDays.sumOf { day ->
            if (day.date.dayOfWeek in workTimeRules.effectiveWorkDays(day.date)) {
                workTimeRules.effectiveDailyTarget(day.date, settings).toLong()
            } else 0L
        }
        val baseMonthlyTarget = getMonthlyTarget(yearMonth).toLong()
        val fixedTarget = (baseMonthlyTarget - neutralDaysDeduction).coerceAtLeast(0)
        val officePercent = if (fixedTarget > 0) {
            (officeMinutes.toDouble() / fixedTarget) * 100
        } else 0.0

        val percentQuotaMet = officePercent + 0.05 >= quotaPercent
        val daysQuotaMet = officeDays >= quotaMinDays

        val today = LocalDate.now(clock)
        val remainingWorkDays = if (yearMonth.isAfter(YearMonth.from(today)) ||
            yearMonth == YearMonth.from(today)
        ) {
            val startDay = if (yearMonth == YearMonth.from(today)) today.dayOfMonth + 1 else 1
            val endDay = yearMonth.lengthOfMonth()
            (startDay..endDay).count { dayNum ->
                val date = yearMonth.atDay(dayNum)
                date.dayOfWeek in workTimeRules.effectiveWorkDays(date) && !PublicHolidays.isHoliday(date)
            }
        } else 0

        val requiredOfficeDays = (quotaMinDays - officeDays).coerceAtLeast(0)
        val requiredOfficeMinutes = (fixedTarget * quotaPercent / 100.0).toLong()

        return QuotaStatus(
            officeMinutes = officeMinutes,
            homeOfficeMinutes = homeOfficeMinutes,
            officeDays = officeDays,
            homeOfficeDays = homeOfficeDays,
            officePercent = officePercent,
            percentQuotaMet = percentQuotaMet,
            daysQuotaMet = daysQuotaMet,
            remainingWorkDays = remainingWorkDays,
            requiredOfficeDaysForQuota = requiredOfficeDays,
            requiredOfficeMinutes = requiredOfficeMinutes,
            baseMonthlyTargetMinutes = baseMonthlyTarget,
            adjustedMonthlyTargetMinutes = fixedTarget,
            totalWorkedMinutes = totalWorkedMinutes
        )
    }
}
