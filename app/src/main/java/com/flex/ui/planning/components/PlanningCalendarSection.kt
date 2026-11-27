package com.flex.ui.planning.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flex.domain.model.DEFAULT_WORK_DAYS
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.getRuleForDate
import com.flex.ui.components.TOOLTIP_FLEXTIME_PROGNOSIS
import com.flex.ui.components.TOOLTIP_FLEXTIME_PROGNOSIS_TITLE
import com.flex.ui.components.TileCardHeader
import com.flex.ui.components.diagonalHatch
import com.flex.ui.components.getDayCellBackgroundColor
import com.flex.ui.format.TimeFormatters
import com.flex.ui.planning.PlanType
import com.flex.ui.planning.PlanningUiState
import com.flex.ui.theme.BusinessTripColor
import com.flex.ui.theme.FlexDayColor
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.OfficeColor
import com.flex.ui.theme.OvertimeDayColor
import com.flex.ui.theme.PublicHolidayColor
import com.flex.ui.theme.SaturdayBonusColor
import com.flex.ui.theme.SpecialVacationColor
import com.flex.ui.theme.VacationColor
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanTypeSelector(
    selectedPlanType: PlanType,
    isSpecialVacationBlocked: Boolean,
    hasOvertimeAvailable: Boolean,
    onSelectPlanType: (PlanType) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column {
        Text("Planungstyp", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            PlanType.entries.forEach { type ->
                val chipColor = when (type) {
                    PlanType.OFFICE -> OfficeColor
                    PlanType.HOME_OFFICE -> HomeOfficeColor
                    PlanType.VACATION -> VacationColor
                    PlanType.SPECIAL_VACATION -> SpecialVacationColor
                    PlanType.FLEX_DAY -> FlexDayColor
                    PlanType.SATURDAY_BONUS -> SaturdayBonusColor
                    PlanType.BUSINESS_TRIP -> BusinessTripColor
                    PlanType.OVERTIME_DAY -> OvertimeDayColor
                }
                val isEnabled = when (type) {
                    PlanType.SPECIAL_VACATION -> !isSpecialVacationBlocked
                    PlanType.OVERTIME_DAY -> hasOvertimeAvailable
                    else -> true
                }
                FilterChip(
                    selected = selectedPlanType == type,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectPlanType(type)
                    },
                    enabled = isEnabled,
                    label = { Text(type.label) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(chipColor)
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlanningCalendarGrid(
    state: PlanningUiState,
    onRemovePlan: (LocalDate) -> Unit,
    onPlanDay: (LocalDate) -> Unit,
    onOpenDayEditor: (LocalDate) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val firstDay = state.yearMonth.atDay(1)
        val startOffset = firstDay.dayOfWeek.value - 1
        val daysInMonth = state.yearMonth.lengthOfMonth()
        val workDayMap = state.workDays.associateBy { it.date }

        val totalCells = startOffset + daysInMonth
        val rowCount = (totalCells + 6) / 7
        val allCells = List(rowCount * 7) { index ->
            when {
                index < startOffset -> null
                index < startOffset + daysInMonth -> state.yearMonth.atDay(index - startOffset + 1)
                else -> null
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            allCells.chunked(7).forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    week.forEach { date ->
                        Box(modifier = Modifier.weight(1f)) {
                            if (date != null) {
                                val workDay = workDayMap[date]
                                val rule = state.workTimeRules.getRuleForDate(date)
                                val activeWorkDays = rule?.workDays ?: DEFAULT_WORK_DAYS
                                val isOffDay = date.dayOfWeek !in activeWorkDays
                                val isHoliday = PublicHolidays.isHoliday(date)

                                val bgColor = getDayCellBackgroundColor(date, workDay, isWeekend = isOffDay)

                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(bgColor)
                                        .then(
                                            if (workDay?.isPlanned == true)
                                                Modifier.diagonalHatch(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                            else Modifier
                                        )
                                        .combinedClickable(
                                            enabled = !isHoliday && !(
                                                state.selectedPlanType == PlanType.OVERTIME_DAY &&
                                                    !state.hasDailyTarget(date)
                                                ),
                                            onClick = {
                                                when {
                                                    workDay?.isPlanned == true -> {
                                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                        onRemovePlan(date)
                                                    }
                                                    workDay != null -> onOpenDayEditor(date)
                                                    else -> {
                                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                        onPlanDay(date)
                                                    }
                                                }
                                            },
                                            onLongClick = { onOpenDayEditor(date) }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isHoliday) PublicHolidayColor
                                            else if (isOffDay) MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        if ((workDay?.timeBlocks?.size ?: 0) > 1) {
                                            Text(
                                                text = "${workDay!!.timeBlocks.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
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
}

@Composable
internal fun PlanningQuickActions(
    canSyncPlannedDays: Boolean,
    onPlanRemainingHo: () -> Unit,
    onPlanRemainingOffice: () -> Unit,
    onSyncRuleClick: () -> Unit,
    onClearAllClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onPlanRemainingHo()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Rest als HO")
            }
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onPlanRemainingOffice()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Rest als Büro")
            }
        }
        FilledTonalButton(
            onClick = onSyncRuleClick,
            modifier = Modifier.fillMaxWidth(),
            enabled = canSyncPlannedDays
        ) {
            Icon(Icons.Default.Sync, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Zeiten an Regel anpassen")
        }
        FilledTonalButton(
            onClick = onClearAllClick,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        ) {
            Text("Alle geplanten Tage löschen")
        }
    }
}

@Composable
internal fun FlextimePrognosisCard(state: PlanningUiState) {
    val isPositive = state.flextimeBalance.isPositive
    val saldoColor = if (isPositive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            TileCardHeader(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                title = "Gleitzeit-Prognose",
                tooltipTitle = TOOLTIP_FLEXTIME_PROGNOSIS_TITLE,
                tooltipText = TOOLTIP_FLEXTIME_PROGNOSIS
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPositive) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.errorContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPositive) Icons.AutoMirrored.Filled.TrendingUp
                                else Icons.AutoMirrored.Filled.TrendingDown,
                                contentDescription = null,
                                tint = if (isPositive) MaterialTheme.colorScheme.onTertiaryContainer
                                else MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Prognostizierter Saldo",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isPositive) "Voraussichtliches Plus" else "Voraussichtliches Minus",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = TimeFormatters.formatFlextimeBalance(state.flextimeBalance.totalMinutes),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = saldoColor
                    )
                }
            }
            val planningFlexWarning = state.flextimeBalance.thresholdWarningMessage
            if (planningFlexWarning != null) {
                val planningFlexNegative = state.flextimeBalance.totalMinutes < 0L
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = (if (planningFlexNegative) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer).copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (planningFlexNegative) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = planningFlexWarning,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (planningFlexNegative) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Ist-Stand",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Bereits erfasster Saldo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val istPos = state.actualFlextimeMinutes >= 0L
                        Text(
                            text = TimeFormatters.formatFlextimeBalance(state.actualFlextimeMinutes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (istPos) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        thickness = 0.5.dp
                    )

                    val plannedCount = state.workDays.count { it.isPlanned }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Geplante Tage",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val daysLabel = when (plannedCount) {
                                0 -> "Keine Tage geplant"
                                1 -> "1 Tag geplant"
                                else -> "$plannedCount Tage geplant"
                            }
                            Text(
                                text = daysLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val contrib = state.plannedContributionMinutes
                        val contribColor = when {
                            contrib > 0L -> MaterialTheme.colorScheme.tertiary
                            contrib < 0L -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val contribText = when {
                            contrib > 0L -> "+${TimeFormatters.formatWorkTime(contrib)}"
                            contrib < 0L -> "-${TimeFormatters.formatWorkTime(-contrib)}"
                            else -> "±0m"
                        }
                        Text(
                            text = contribText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = contribColor
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        thickness = 0.5.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Monatssoll",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Arbeitszeit-Ziel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = TimeFormatters.formatWorkTime(state.flextimeBalance.targetMinutes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ClearAllPlannedDialog(
    plannedCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alle geplanten Tage löschen?") },
        text = {
            Text(
                if (plannedCount == 0) "Es gibt keine geplanten Tage in diesem Monat."
                else "$plannedCount ${if (plannedCount == 1) "geplanter Tag" else "geplante Tage"} werden entfernt. " +
                    "Tage mit echten Stempeleinträgen bleiben erhalten."
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onConfirm()
                },
                enabled = plannedCount > 0
            ) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
internal fun SyncRuleDialog(
    plannedCount: Int,
    monthName: String,
    onDismiss: () -> Unit,
    onConfirm: (removeNonWorkDays: Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var removeNonWorkDays by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Geplante Zeiten anpassen?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Soll-Zeiten von $plannedCount geplanten Tagen für $monthName an die aktuelle Arbeitszeit-Regel anpassen?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = removeNonWorkDays,
                        onCheckedChange = { removeNonWorkDays = it }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Tage auf Nicht-Arbeitstagen entfernen",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    "Hinweis: Manuell angepasste Tage mit individuellen Zeiten bleiben unverändert.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirm(removeNonWorkDays)
            }) {
                Text("Anpassen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}
