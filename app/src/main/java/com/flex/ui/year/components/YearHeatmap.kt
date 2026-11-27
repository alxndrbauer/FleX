package com.flex.ui.year.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.flex.ui.theme.BusinessTripColor
import com.flex.ui.theme.FlexDayColor
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.LocalFlexColors
import com.flex.ui.theme.OfficeColor
import com.flex.ui.theme.OvertimeDayColor
import com.flex.ui.theme.PublicHolidayColor
import com.flex.ui.theme.SaturdayBonusColor
import com.flex.ui.theme.SickDayColor
import com.flex.ui.theme.SpecialVacationColor
import com.flex.ui.theme.VacationColor
import com.flex.ui.year.DayHeatmapEntry
import com.flex.ui.year.cellColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val CELL_SIZE = 14.dp
private val CELL_SPACING = 2.dp
private val WEEKDAY_LABEL_WIDTH = 28.dp
private val MONTH_LABEL_HEIGHT = 18.dp

@Composable
internal fun YearHeatmapCard(
    year: Int,
    heatmapEntries: Map<LocalDate, DayHeatmapEntry>,
    dailyWorkMinutes: Int,
    today: LocalDate
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Jahres-Heatmap",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            YearHeatmap(
                year = year,
                heatmapEntries = heatmapEntries,
                dailyWorkMinutes = dailyWorkMinutes,
                today = today
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                thickness = 0.5.dp
            )

            HeatmapLegend()
        }
    }
}

@Composable
internal fun YearHeatmap(
    year: Int,
    heatmapEntries: Map<LocalDate, DayHeatmapEntry>,
    dailyWorkMinutes: Int,
    today: LocalDate
) {
    val jan1 = LocalDate.of(year, 1, 1)
    val dec31 = LocalDate.of(year, 12, 31)

    val startDay = jan1.with(DayOfWeek.MONDAY).let {
        if (it.isAfter(jan1)) it.minusWeeks(1) else it
    }
    val endDay = dec31.with(DayOfWeek.SUNDAY).let {
        if (it.isBefore(dec31)) it.plusWeeks(1) else it
    }

    val totalDays = startDay.until(endDay, ChronoUnit.DAYS).toInt() + 1
    val totalWeeks = (totalDays + 6) / 7

    val weekDayLabels = listOf("Mo", "", "Mi", "", "Fr", "", "")
    val currentMonthWeekIndex = if (year == today.year) {
        val currentMonthStart = LocalDate.of(year, today.month, 1)
        val currentMonthWeekStart = currentMonthStart.with(
            TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
        )
        ChronoUnit.WEEKS
            .between(startDay, currentMonthWeekStart)
            .toInt()
            .coerceIn(0, totalWeeks - 1)
    } else {
        0
    }
    val lazyRowState = rememberLazyListState(initialFirstVisibleItemIndex = currentMonthWeekIndex)

    LaunchedEffect(year, today.year, today.month) {
        lazyRowState.scrollToItem(currentMonthWeekIndex)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.padding(top = MONTH_LABEL_HEIGHT + CELL_SPACING)
        ) {
            weekDayLabels.forEach { label ->
                Box(
                    modifier = Modifier
                        .size(WEEKDAY_LABEL_WIDTH, CELL_SIZE)
                        .padding(end = 2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (label.isNotEmpty()) {
                        Text(
                            text = label,
                            fontSize = 8.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
                if (label != weekDayLabels.last()) {
                    Spacer(modifier = Modifier.height(CELL_SPACING))
                }
            }
        }

        LazyRow(
            state = lazyRowState,
            horizontalArrangement = Arrangement.spacedBy(CELL_SPACING)
        ) {
            items(totalWeeks) { weekIndex ->
                val weekStart = startDay.plusWeeks(weekIndex.toLong())

                val prevWeekStart = if (weekIndex > 0) startDay.plusWeeks((weekIndex - 1).toLong()) else null
                val showMonthLabel = if (prevWeekStart == null) {
                    true
                } else {
                    val prevWeekMonths = (0..6).map { prevWeekStart.plusDays(it.toLong()) }
                        .filter { it.year == year }
                        .map { it.month }
                        .toSet()
                    (0..6).map { weekStart.plusDays(it.toLong()) }
                        .filter { it.year == year }
                        .any { d -> d.dayOfMonth == 1 || d.month !in prevWeekMonths }
                }

                val monthLabel = if (showMonthLabel) {
                    val inYearDays = (0..6).map { weekStart.plusDays(it.toLong()) }
                        .filter { it.year == year }
                    val firstOfMonth = inYearDays.firstOrNull { it.dayOfMonth == 1 }
                    (firstOfMonth ?: inYearDays.firstOrNull())
                        ?.month?.getDisplayName(TextStyle.SHORT, Locale.GERMAN)
                } else null

                Column(
                    modifier = Modifier.zIndex(if (monthLabel != null) 1f else 0f),
                    verticalArrangement = Arrangement.spacedBy(CELL_SPACING)
                ) {
                    Box(
                        modifier = Modifier
                            .width(CELL_SIZE)
                            .height(MONTH_LABEL_HEIGHT),
                        contentAlignment = Alignment.TopStart
                    ) {
                        if (monthLabel != null) {
                            Text(
                                text = monthLabel,
                                fontSize = 8.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                modifier = Modifier.wrapContentWidth(unbounded = true)
                            )
                        }
                    }

                    for (dayOffset in 0..6) {
                        val date = weekStart.plusDays(dayOffset.toLong())
                        val isInYear = date.year == year
                        val entry = if (isInYear) heatmapEntries[date] else null
                        val isOffDay = entry?.let { !it.isScheduledWorkDay }
                            ?: (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY)
                        val isSurface = isInYear && entry?.dayType == null && !isOffDay
                        val isOffDayNoEntry = isInYear && isOffDay && entry?.dayType == null && entry?.isPublicHoliday != true

                        val targetMinutes = entry?.dailyTargetMinutes ?: dailyWorkMinutes
                        val bgColor = when {
                            !isInYear -> Color.Transparent
                            isOffDayNoEntry -> LocalFlexColors.current.neutralMutedSurface.copy(alpha = 0.08f)
                            else -> cellColor(entry, targetMinutes, isSurface)
                        }

                        val isToday = date == today
                        val borderModifier = if (isToday) {
                            Modifier.border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(2.dp)
                            )
                        } else {
                            Modifier
                        }

                        Box(
                            modifier = Modifier
                                .size(CELL_SIZE)
                                .background(
                                    color = bgColor,
                                    shape = RoundedCornerShape(2.dp)
                                )
                                .then(borderModifier)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HeatmapLegend() {
    val legendItems = listOf(
        "Büro" to OfficeColor,
        "Home-Office" to HomeOfficeColor,
        "Dienstgang / Dienstreise" to BusinessTripColor,
        "Urlaub" to VacationColor,
        "Sonderurlaub" to SpecialVacationColor,
        "Gleittag" to FlexDayColor,
        "Krank" to SickDayColor,
        "Samstag+" to SaturdayBonusColor,
        "Überstunden" to OvertimeDayColor,
        "Feiertag" to PublicHolidayColor
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        legendItems.forEach { (label, color) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.85f))
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
