package com.flex.domain.usecase

import com.flex.domain.model.DEFAULT_WORK_DAYS
import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.YearClosing
import com.flex.domain.model.getRuleForDate
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class YearHeatmapDay(
    val date: LocalDate,
    val dayType: DayType?,
    val isPublicHoliday: Boolean,
    val holidayName: String?,
    val netMinutes: Long,
    val location: WorkLocation,
    val isPlanned: Boolean,
    val isScheduledWorkDay: Boolean,
    val dailyTargetMinutes: Int
)

data class YearSummaryData(
    val year: Int,
    val totalWorkDays: Int,
    val totalWorkMinutes: Long,
    val vacationDays: Int,
    val specialVacationDays: Int,
    val specialVacationPaidOut: Boolean,
    val sickDays: Int,
    val flexDays: Int,
    val saturdayBonusDays: Int,
    val businessTripDays: Int,
    val publicHolidayCount: Int,
    val officeWorkDays: Int,
    val homeOfficeWorkDays: Int
)

data class YearMonthTileSummary(
    val yearMonth: YearMonth,
    val workDays: Int,
    val totalWorkMinutes: Long,
    val officeDays: Int,
    val homeOfficeDays: Int,
    val vacationDays: Int,
    val isFuture: Boolean
)

data class YearOverviewData(
    val year: Int,
    val heatmapEntries: Map<LocalDate, YearHeatmapDay>,
    val summary: YearSummaryData,
    val monthTiles: List<YearMonthTileSummary>,
    val dailyWorkMinutes: Int
)

class BuildYearOverviewUseCase @Inject constructor(
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase
) {
    operator fun invoke(
        year: Int,
        workDays: List<WorkDay>,
        settings: Settings,
        workTimeRules: List<WorkTimeRule>,
        closings: List<YearClosing>,
        currentMonth: YearMonth
    ): YearOverviewData {
        val closing = closings.find { it.year == year }
        val holidays = PublicHolidays.getHolidaysForYear(year)
        val actualDays = workDays.filter { !it.isPlanned }
        val workDayMap = actualDays.associateBy { it.date }

        val entries = mutableMapOf<LocalDate, YearHeatmapDay>()
        val jan1 = LocalDate.of(year, 1, 1)
        val dec31 = LocalDate.of(year, 12, 31)
        var d = jan1
        while (!d.isAfter(dec31)) {
            val wd = workDayMap[d]
            val holidayName = holidays[d]
            val netMin = if (wd != null) netMinutesFor(wd) else 0L

            val rule = workTimeRules.getRuleForDate(d)
            val activeWorkDays = rule?.workDays ?: DEFAULT_WORK_DAYS
            val isScheduledWorkDay = d.dayOfWeek in activeWorkDays
            val dailyTarget = rule?.dailyWorkMinutes ?: settings.dailyWorkMinutes

            entries[d] = YearHeatmapDay(
                date = d,
                dayType = wd?.dayType,
                isPublicHoliday = holidayName != null,
                holidayName = holidayName,
                netMinutes = netMin,
                location = wd?.location ?: WorkLocation.HOME_OFFICE,
                isPlanned = wd?.isPlanned ?: false,
                isScheduledWorkDay = isScheduledWorkDay,
                dailyTargetMinutes = dailyTarget
            )
            d = d.plusDays(1)
        }

        val (officeDays, hoDays) = calculateOfficeAndHoDays(actualDays)
        val summary = YearSummaryData(
            year = year,
            totalWorkDays = actualDays.count { it.dayType == DayType.WORK },
            totalWorkMinutes = actualDays.filter { it.dayType.isWorkLike }.sumOf(::netMinutesFor),
            vacationDays = actualDays.count { it.dayType == DayType.VACATION },
            specialVacationDays = actualDays.count { it.dayType == DayType.SPECIAL_VACATION },
            specialVacationPaidOut = closing?.specialVacationPaidOut
                ?: (settings.specialVacationPaidOut && settings.settingsYear == year),
            sickDays = actualDays.count { it.dayType == DayType.SICK_DAY },
            flexDays = actualDays.count { it.dayType == DayType.FLEX_DAY },
            saturdayBonusDays = actualDays.count { it.dayType == DayType.SATURDAY_BONUS },
            businessTripDays = actualDays.count { it.dayType == DayType.BUSINESS_TRIP },
            publicHolidayCount = holidays.count { it.key.year == year },
            officeWorkDays = officeDays,
            homeOfficeWorkDays = hoDays
        )

        val actualDaysByMonth = actualDays.groupBy { it.date.monthValue }
        val monthTiles = (1..12).map { monthNum ->
            val ym = YearMonth.of(year, monthNum)
            val mDays = actualDaysByMonth[monthNum] ?: emptyList()
            val (mOfficeDays, mHoDays) = calculateOfficeAndHoDays(mDays)
            YearMonthTileSummary(
                yearMonth = ym,
                workDays = mDays.count { it.dayType == DayType.WORK },
                totalWorkMinutes = mDays.filter { it.dayType.isWorkLike }.sumOf(::netMinutesFor),
                officeDays = mOfficeDays,
                homeOfficeDays = mHoDays,
                vacationDays = mDays.count { it.dayType == DayType.VACATION },
                isFuture = ym.isAfter(currentMonth)
            )
        }

        return YearOverviewData(
            year = year,
            heatmapEntries = entries,
            summary = summary,
            monthTiles = monthTiles,
            dailyWorkMinutes = settings.dailyWorkMinutes
        )
    }

    private fun netMinutesFor(workDay: WorkDay): Long =
        if (workDay.dayType == DayType.BUSINESS_TRIP) {
            calculateDayWorkTime(workDay.timeBlocks, isBusinessTrip = true).netMinutes
        } else {
            calculateDayWorkTime(workDay.timeBlocks).netMinutes
        }

    private fun calculateOfficeAndHoDays(days: List<WorkDay>): Pair<Int, Int> {
        var officeDays = 0
        var hoDays = 0
        days.filter { it.dayType == DayType.WORK }.forEach { day ->
            val blocks = day.timeBlocks.filter { it.endTime != null }
            if (blocks.isEmpty()) {
                if (day.location == WorkLocation.OFFICE) officeDays++ else hoDays++
            } else {
                val offMin = blocks.filter { it.location == WorkLocation.OFFICE }
                    .sumOf { Duration.between(it.startTime, it.endTime!!).toMinutes() }
                val hoMin = blocks.filter { it.location == WorkLocation.HOME_OFFICE }
                    .sumOf { Duration.between(it.startTime, it.endTime!!).toMinutes() }
                if (offMin >= hoMin) officeDays++ else hoDays++
            }
        }
        return officeDays to hoDays
    }
}
