package com.flex.ui.month.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flex.domain.model.DEFAULT_WORK_DAYS
import com.flex.domain.model.DayType
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.getRuleForDate
import com.flex.ui.components.diagonalHatch
import com.flex.ui.components.getDayCellBackgroundColor
import com.flex.ui.theme.BusinessTripColor
import com.flex.ui.theme.FlexDayColor
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.OfficeColor
import com.flex.ui.theme.OvertimeDayColor
import com.flex.ui.theme.PublicHolidayColor
import com.flex.ui.theme.SaturdayBonusColor
import com.flex.ui.theme.SickDayColor
import com.flex.ui.theme.SpecialVacationColor
import com.flex.ui.theme.VacationColor
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MonthCalendarGrid(
    yearMonth: YearMonth,
    today: LocalDate,
    workDays: List<WorkDay>,
    workTimeRules: List<WorkTimeRule>,
    breakViolationDates: Set<LocalDate>,
    overlappingDates: Set<LocalDate>,
    dailyFlextimeByDate: Map<LocalDate, Long>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (LocalDate) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 48.dp.toPx() }
    var totalDragOffset by remember { mutableFloatStateOf(0f) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(yearMonth) {
                detectHorizontalDragGestures(
                    onDragStart = { totalDragOffset = 0f },
                    onDragEnd = {
                        if (totalDragOffset > swipeThreshold) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPreviousMonth()
                        } else if (totalDragOffset < -swipeThreshold) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextMonth()
                        }
                        totalDragOffset = 0f
                    },
                    onDragCancel = {
                        totalDragOffset = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        totalDragOffset += dragAmount
                    }
                )
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            AnimatedContent(
                targetState = yearMonth,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { width -> width / 2 } + fadeIn(tween(220)))
                            .togetherWith(slideOutHorizontally(tween(200)) { width -> -width / 2 } + fadeOut(tween(160)))
                    } else {
                        (slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { width -> -width / 2 } + fadeIn(tween(220)))
                            .togetherWith(slideOutHorizontally(tween(200)) { width -> width / 2 } + fadeOut(tween(160)))
                    }
                },
                label = "month_calendar_transition"
            ) { currentMonth ->
                Column {
                    // Day of week headers
                    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach { day ->
                            Text(
                                text = day,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Calendar grid — non-lazy grid (safe inside verticalScroll), max 42 cells
                    val firstDay = currentMonth.atDay(1)
                    val startOffset = (firstDay.dayOfWeek.value - 1)
                    val daysInMonth = currentMonth.lengthOfMonth()
                    val workDayMap = workDays.associateBy { it.date }

                    val totalCells = startOffset + daysInMonth
                    val rowCount = (totalCells + 6) / 7
                    val allCells = List(rowCount * 7) { index ->
                        when {
                            index < startOffset -> null
                            index < startOffset + daysInMonth -> currentMonth.atDay(index - startOffset + 1)
                            else -> null
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        allCells.chunked(7).forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                week.forEach { date ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (date != null) {
                                            val dayWorkDay = workDayMap[date]
                                            val showDailyFlex = dayWorkDay != null && (
                                                dayWorkDay.dayType in listOf(DayType.WORK, DayType.SATURDAY_BONUS, DayType.BUSINESS_TRIP, DayType.FLEX_DAY)
                                            )
                                            val rule = workTimeRules.getRuleForDate(date)
                                            val activeWorkDays = rule?.workDays ?: DEFAULT_WORK_DAYS
                                            val isOffDay = date.dayOfWeek !in activeWorkDays

                                            DayCell(
                                                date = date,
                                                workDay = dayWorkDay,
                                                isToday = date == today,
                                                isOffDay = isOffDay,
                                                hasBreakViolation = breakViolationDates.contains(date),
                                                hasOverlap = overlappingDates.contains(date),
                                                flextime = if (showDailyFlex) dailyFlextimeByDate[date] else null,
                                                onClick = { onSelectDay(date) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Legend — FlowRow so it wraps on narrow screens
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LegendItem(color = OfficeColor, label = "Büro")
        LegendItem(color = HomeOfficeColor, label = "HO")
        LegendItem(color = BusinessTripColor, label = "Dienstgang / Dienstreise")
        LegendItem(color = VacationColor, label = "Urlaub")
        LegendItem(color = SpecialVacationColor, label = "Sonderurlaub")
        LegendItem(color = OvertimeDayColor, label = "Überstundentag")
        LegendItem(color = FlexDayColor, label = "Gleittag")
        LegendItem(color = SaturdayBonusColor, label = "Samstag+")
        LegendItem(color = SickDayColor, label = "Krank")
        LegendItem(color = PublicHolidayColor, label = "Feiertag")
    }
}

@Composable
fun DayCell(
    date: LocalDate,
    workDay: WorkDay?,
    isToday: Boolean,
    isOffDay: Boolean = false,
    hasBreakViolation: Boolean = false,
    hasOverlap: Boolean = false,
    flextime: Long? = null,
    onClick: () -> Unit
) {
    val holidayName = PublicHolidays.getHolidayName(date)
    val bgColor = getDayCellBackgroundColor(date, workDay, isWeekend = isOffDay)

    val hatchColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val borderMod = if (workDay?.isPlanned == true) {
        Modifier.diagonalHatch(hatchColor)
    } else Modifier

    val hasOfficeBlock = workDay?.timeBlocks?.any { it.location == WorkLocation.OFFICE } == true
    val hasHomeOfficeBlock = workDay?.timeBlocks?.any { it.location == WorkLocation.HOME_OFFICE } == true
    val isSplitLocation = hasOfficeBlock && hasHomeOfficeBlock

    val todayBorder = if (isToday) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else null

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = todayBorder,
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .then(borderMod)
            .clickable(enabled = holidayName == null, onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) MaterialTheme.colorScheme.primary
                    else if (holidayName != null) PublicHolidayColor
                    else if (isOffDay) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
                )
                if (flextime != null) {
                    val sign = if (flextime > 0) "+" else if (flextime < 0) "-" else ""
                    val absFlex = abs(flextime)
                    val color = if (flextime < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    Text(
                        text = "$sign${absFlex / 60}:${(absFlex % 60).toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 8.sp),
                        color = color
                    )
                }
                if (isSplitLocation) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .size(width = 16.dp, height = 3.5.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(OfficeColor)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(HomeOfficeColor)
                        )
                    }
                } else if (hasOfficeBlock && !isToday) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 10.dp, height = 3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(OfficeColor.copy(alpha = 0.85f))
                    )
                } else if (hasHomeOfficeBlock && !isToday) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(width = 10.dp, height = 3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(HomeOfficeColor.copy(alpha = 0.85f))
                    )
                } else if (isToday) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            if (hasBreakViolation || hasOverlap) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                )
            }
        }
    }
}

@Composable
fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}
