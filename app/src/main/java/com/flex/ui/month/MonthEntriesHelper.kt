package com.flex.ui.month

import androidx.compose.ui.graphics.Color
import com.flex.domain.model.DayType
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.ui.format.TimeFormatters
import com.flex.ui.model.toUi
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

enum class MonthEntriesFilter(val label: String) {
    ALL("Alle"),
    OFFICE("Büro"),
    HOME_OFFICE("Homeoffice"),
    ABSENCES("Abwesenheit")
}

data class DayTypeBadgeInfo(
    val icon: String,
    val label: String,
    val accentColor: Color,
    val isOffice: Boolean
)

object MonthEntriesHelper {

    fun filterWorkDays(
        days: List<WorkDay>,
        filter: MonthEntriesFilter
    ): List<WorkDay> {
        val sorted = days.sortedBy { it.date }
        return when (filter) {
            MonthEntriesFilter.ALL -> sorted
            MonthEntriesFilter.OFFICE -> sorted.filter { day ->
                day.dayType == DayType.BUSINESS_TRIP || (
                    day.dayType in listOf(DayType.WORK, DayType.SATURDAY_BONUS) && (
                        if (day.timeBlocks.isNotEmpty()) {
                            day.timeBlocks.any { it.location == WorkLocation.OFFICE }
                        } else {
                            day.location == WorkLocation.OFFICE
                        }
                    )
                )
            }
            MonthEntriesFilter.HOME_OFFICE -> sorted.filter { day ->
                day.dayType in listOf(DayType.WORK, DayType.SATURDAY_BONUS) && (
                    if (day.timeBlocks.isNotEmpty()) {
                        day.timeBlocks.any { it.location == WorkLocation.HOME_OFFICE }
                    } else {
                        day.location == WorkLocation.HOME_OFFICE
                    }
                )
            }
            MonthEntriesFilter.ABSENCES -> sorted.filter { day ->
                day.dayType in listOf(
                    DayType.VACATION,
                    DayType.SPECIAL_VACATION,
                    DayType.FLEX_DAY,
                    DayType.SICK_DAY,
                    DayType.OVERTIME_DAY
                )
            }
        }
    }

    fun formatMonthEntriesSummary(count: Int, totalNetMinutes: Long): String {
        val entriesText = if (count == 1) "1 Eintrag" else "$count Einträge"
        if (count == 0) return entriesText
        return "$entriesText • ${TimeFormatters.formatWorkTime(totalNetMinutes)} Netto"
    }

    fun formatDailyFlextime(dailyFlextime: Long): String =
        TimeFormatters.formatFlextimeBalance(dailyFlextime)

    fun formatCumulativeFlextime(flextime: Long): String =
        "Stand: ${TimeFormatters.formatFlextimeBalance(flextime)}"

    fun formatNetWorkTime(netMinutes: Long): String {
        if (netMinutes <= 0) return ""
        val h = netMinutes / 60
        val m = netMinutes % 60
        return if (m == 0L) "${h}h" else TimeFormatters.formatWorkTime(netMinutes)
    }

    fun formatWorkDayHeaderDate(date: LocalDate): Pair<String, String> {
        val dayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMAN).trimEnd('.')
        val monthShort = date.format(TimeFormatters.MONTH_SHORT_DE).trimEnd('.')
        return Pair("$dayShort, ", "${date.dayOfMonth}. $monthShort.")
    }

    fun isCompoundBadgeIcon(icon: String): Boolean = icon.contains("/")

    fun getDayTypeBadgeInfo(
        workDay: WorkDay,
        now: LocalTime = LocalTime.of(12, 0)
    ): DayTypeBadgeInfo {
        val ui = workDay.dayType.toUi()
        var officeMin = 0L
        var hoMin = 0L
        if (ui.isWorkType && workDay.timeBlocks.isNotEmpty()) {
            for (b in workDay.timeBlocks) {
                val end = b.endTime ?: now
                val duration = Duration.between(b.startTime, end).toMinutes().coerceAtLeast(0)
                val effectiveMin = if (duration > 0) duration else 1L
                if (b.location == WorkLocation.OFFICE) officeMin += effectiveMin else hoMin += effectiveMin
            }
        }

        return when (workDay.dayType) {
            DayType.BUSINESS_TRIP -> DayTypeBadgeInfo(ui.emoji, ui.label, ui.accentColor, isOffice = true)
            DayType.WORK, DayType.SATURDAY_BONUS -> {
                val hasBlocks = workDay.timeBlocks.isNotEmpty()
                val isMixed = hasBlocks && officeMin > 0 && hoMin > 0
                val isOffice = if (!hasBlocks) workDay.location == WorkLocation.OFFICE else officeMin >= hoMin
                val dominantLocUi = (if (isOffice) WorkLocation.OFFICE else WorkLocation.HOME_OFFICE).toUi()
                val label = if (isMixed) "Gemischt" else dominantLocUi.label
                val icon = if (isMixed) {
                    "${WorkLocation.OFFICE.toUi().emoji}/${WorkLocation.HOME_OFFICE.toUi().emoji}"
                } else {
                    dominantLocUi.emoji
                }
                val accentColor = if (workDay.dayType == DayType.SATURDAY_BONUS) {
                    ui.accentColor
                } else {
                    dominantLocUi.accentColor
                }
                DayTypeBadgeInfo(icon, label, accentColor, isOffice)
            }
            else -> DayTypeBadgeInfo(ui.emoji, ui.label, ui.accentColor, isOffice = false)
        }
    }

    fun getAccessibleBadgeTextColor(
        dayType: DayType,
        isOffice: Boolean,
        isDark: Boolean
    ): Color = dayType.toUi().accessibleTextColor(isDark = isDark, isOffice = isOffice)

    fun getAccessibleLocationTextColor(
        location: WorkLocation,
        isDark: Boolean
    ): Color = location.toUi().accessibleTextColor(isDark = isDark)
}
