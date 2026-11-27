package com.flex.domain.usecase

import com.flex.domain.model.AnalyticsData
import com.flex.domain.model.DayType
import com.flex.domain.model.LocationDistribution
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeRange
import com.flex.domain.model.TimeSeriesPoint
import com.flex.domain.model.WeeklyWorkHours
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import java.time.YearMonth
import java.time.temporal.IsoFields
import javax.inject.Inject

class CalculateAnalyticsUseCase @Inject constructor(
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase,
    private val calculateFlextimeUseCase: CalculateFlextimeUseCase
) {

    private fun dayWorkTime(day: WorkDay) =
        if (day.dayType == DayType.BUSINESS_TRIP) {
            calculateDayWorkTime(day.timeBlocks, isBusinessTrip = true)
        } else {
            calculateDayWorkTime(day.timeBlocks)
        }

    operator fun invoke(
        workDays: List<WorkDay>,
        settings: Settings,
        timeRange: TimeRange,
        workTimeRules: List<WorkTimeRule> = emptyList(),
        priorWorkDays: List<WorkDay> = emptyList()
    ): AnalyticsData {
        // Filter out planned days - only analyze actual work
        val actualWorkDays = workDays.filter { !it.isPlanned }
        val actualPriorDays = priorWorkDays.filter { !it.isPlanned }

        if (actualWorkDays.isEmpty()) {
            return AnalyticsData(
                flextimeSeries = emptyList(),
                overtimeSeries = emptyList(),
                weeklyHours = emptyList(),
                monthlyHours = emptyList(),
                locationDistribution = LocationDistribution(0, 0)
            )
        }

        // Balances at the start of the analyzed period; prior days precede actualWorkDays.
        val priorBalance = if (actualPriorDays.isNotEmpty()) {
            calculateFlextimeUseCase(actualPriorDays, settings, null, workTimeRules)
        } else {
            null
        }
        val initialFlextime = priorBalance?.totalMinutes ?: settings.initialFlextimeMinutes.toLong()
        val initialOvertime = priorBalance?.overtimeMinutes ?: settings.initialOvertimeMinutes.toLong()

        val (flextimeSeries, overtimeSeries) = calculateFlextimeAndOvertimeSeries(
            workDays = actualWorkDays,
            settings = settings,
            timeRange = timeRange,
            workTimeRules = workTimeRules,
            initialFlextime = initialFlextime,
            initialOvertime = initialOvertime
        )

        return AnalyticsData(
            flextimeSeries = flextimeSeries,
            overtimeSeries = overtimeSeries,
            weeklyHours = calculateWeeklyHours(actualWorkDays),
            monthlyHours = calculateMonthlyHours(actualWorkDays, timeRange),
            locationDistribution = calculateLocationDistribution(actualWorkDays)
        )
    }

    private fun calculateFlextimeAndOvertimeSeries(
        workDays: List<WorkDay>,
        settings: Settings,
        timeRange: TimeRange,
        workTimeRules: List<WorkTimeRule>,
        initialFlextime: Long,
        initialOvertime: Long
    ): Pair<List<TimeSeriesPoint>, List<TimeSeriesPoint>> {
        return when (timeRange) {
            is TimeRange.Month -> {
                val sortedDays = workDays.sortedBy { it.date }
                var cumulativeFlextime = initialFlextime
                var cumulativeOvertime = initialOvertime
                val flexSeries = ArrayList<TimeSeriesPoint>(sortedDays.size)
                val overtimeSeries = ArrayList<TimeSeriesPoint>(sortedDays.size)
                for (day in sortedDays) {
                    val delta = CalculateFlextimeUseCase.calculateDayDelta(
                        day = day,
                        settings = settings,
                        availableOvertimeBefore = cumulativeOvertime,
                        workTimeRules = workTimeRules
                    ) { blocks, isBusinessTrip ->
                        if (isBusinessTrip) calculateDayWorkTime(blocks, isBusinessTrip = true)
                        else calculateDayWorkTime(blocks)
                    }
                    cumulativeFlextime += delta.flextimeDeltaMinutes
                    cumulativeOvertime += delta.overtimeDeltaMinutes
                    flexSeries.add(TimeSeriesPoint(day.date, cumulativeFlextime))
                    overtimeSeries.add(TimeSeriesPoint(day.date, cumulativeOvertime))
                }
                flexSeries to overtimeSeries
            }
            else -> {
                val monthlyGroups = workDays.groupBy { YearMonth.from(it.date) }.toSortedMap()
                var cumulativeFlextime = initialFlextime
                var cumulativeOvertime = initialOvertime
                val flexSeries = ArrayList<TimeSeriesPoint>(monthlyGroups.size)
                val overtimeSeries = ArrayList<TimeSeriesPoint>(monthlyGroups.size)
                for ((yearMonth, daysInMonth) in monthlyGroups) {
                    val balance = calculateFlextimeUseCase(
                        daysInMonth,
                        settings.copy(initialOvertimeMinutes = cumulativeOvertime.toInt()),
                        yearMonth,
                        workTimeRules
                    )
                    cumulativeFlextime += balance.earnedMinutes
                    cumulativeOvertime += balance.earnedOvertimeMinutes
                    val pointDate = yearMonth.atDay(1)
                    flexSeries.add(TimeSeriesPoint(pointDate, cumulativeFlextime))
                    overtimeSeries.add(TimeSeriesPoint(pointDate, cumulativeOvertime))
                }
                flexSeries to overtimeSeries
            }
        }
    }

    private fun calculateWeeklyHours(workDays: List<WorkDay>): List<WeeklyWorkHours> {
        val weeklyGroups = workDays.groupBy { day ->
            val weekOfYear = day.date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
            val year = day.date.get(IsoFields.WEEK_BASED_YEAR)
            year to weekOfYear
        }

        return weeklyGroups.map { (weekKey, daysInWeek) ->
            val (year, weekOfYear) = weekKey
            var totalMinutes = 0L
            var officeMinutes = 0L
            var homeOfficeMinutes = 0L

            for (day in daysInWeek) {
                val split = CalculateDayWorkTimeUseCase.splitLocationMinutes(day, dayWorkTime(day))
                totalMinutes += split.totalNetMinutes
                officeMinutes += split.officeNetMinutes
                homeOfficeMinutes += split.homeOfficeNetMinutes
            }

            WeeklyWorkHours(
                weekOfYear = weekOfYear,
                year = year,
                totalMinutes = totalMinutes,
                officeMinutes = officeMinutes,
                homeOfficeMinutes = homeOfficeMinutes
            )
        }.sortedWith(compareBy({ it.year }, { it.weekOfYear }))
    }

    private fun calculateMonthlyHours(workDays: List<WorkDay>, timeRange: TimeRange): List<TimeSeriesPoint> {
        val monthlyGroups = workDays.groupBy { YearMonth.from(it.date) }
        return when (timeRange) {
            is TimeRange.Year -> {
                (1..12).map { month ->
                    val yearMonth = YearMonth.of(timeRange.year, month)
                    val daysInMonth = monthlyGroups[yearMonth] ?: emptyList()
                    val totalMinutes = daysInMonth.sumOf { day ->
                        dayWorkTime(day).netMinutes
                    }
                    TimeSeriesPoint(yearMonth.atDay(1), totalMinutes)
                }
            }
            is TimeRange.Custom -> {
                val startYm = YearMonth.from(timeRange.start)
                val endYm = YearMonth.from(timeRange.end)
                val months = mutableListOf<YearMonth>()
                var curr = startYm
                while (!curr.isAfter(endYm)) {
                    months.add(curr)
                    curr = curr.plusMonths(1)
                }
                months.map { yearMonth ->
                    val daysInMonth = monthlyGroups[yearMonth] ?: emptyList()
                    val totalMinutes = daysInMonth.sumOf { day ->
                        dayWorkTime(day).netMinutes
                    }
                    TimeSeriesPoint(yearMonth.atDay(1), totalMinutes)
                }
            }
            is TimeRange.Month -> {
                val yearMonth = timeRange.yearMonth
                val daysInMonth = monthlyGroups[yearMonth] ?: emptyList()
                val totalMinutes = daysInMonth.sumOf { day ->
                    dayWorkTime(day).netMinutes
                }
                listOf(TimeSeriesPoint(yearMonth.atDay(1), totalMinutes))
            }
        }
    }

    private fun calculateLocationDistribution(workDays: List<WorkDay>): LocationDistribution {
        var officeMinutes = 0L
        var homeOfficeMinutes = 0L

        for (day in workDays) {
            val split = CalculateDayWorkTimeUseCase.splitLocationMinutes(day, dayWorkTime(day))
            officeMinutes += split.officeNetMinutes
            homeOfficeMinutes += split.homeOfficeNetMinutes
        }

        return LocationDistribution(
            officeMinutes = officeMinutes,
            homeOfficeMinutes = homeOfficeMinutes
        )
    }
}
