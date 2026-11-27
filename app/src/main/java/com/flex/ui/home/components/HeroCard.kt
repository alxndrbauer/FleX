package com.flex.ui.home.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flex.domain.model.BreakViolationType
import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.WorkLocation
import com.flex.ui.components.FlextimeDetailsSheet
import com.flex.ui.components.FlextimeDetailsSheetContent
import com.flex.ui.home.HomeUiState
import com.flex.ui.model.DayTypeUi
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.OfficeColor
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.round

@Composable
internal fun HeroCard(
    state: HomeUiState,
    remaining: Int?,
    isToday: Boolean,
    onLocationChange: (WorkLocation) -> Unit = {},
    onSelectDayType: (DayType) -> Unit = {},
    onSaveDayType: (DayType) -> Unit = {},
    onDeleteDay: () -> Unit = {},
    onManualEntryClick: () -> Unit = {},
    onClockToggle: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val rawDailyProgress = if (state.dailyTargetMinutes > 0)
        (state.dayWorkTime.netMinutes.toFloat() / state.dailyTargetMinutes).coerceAtLeast(0f)
    else 0f
    val overtimeMinutes = if (state.dailyTargetMinutes > 0 && state.dayWorkTime.netMinutes > state.dailyTargetMinutes) {
        (state.dayWorkTime.netMinutes - state.dailyTargetMinutes).toInt()
    } else 0

    val hours = state.dayWorkTime.netMinutes / 60
    val mins = state.dayWorkTime.netMinutes % 60
    val netTimeText = if (hours > 0) "${hours}h ${mins}m" else "${mins}min"

    val dailyGoalReached = state.dailyTargetMinutes > 0 && state.dayWorkTime.netMinutes >= state.dailyTargetMinutes

    val nonWorkSaveTypes = setOf(
        DayType.VACATION, DayType.SPECIAL_VACATION,
        DayType.FLEX_DAY, DayType.SICK_DAY, DayType.OVERTIME_DAY
    )
    val savedDayType = state.workDay?.dayType
    val currentEffectiveType = savedDayType ?: DayType.WORK
    val dayTypeChanged = state.selectedDayType != currentEffectiveType
    val isNonWorkSelected = state.selectedDayType in nonWorkSaveTypes
    val needsSave = dayTypeChanged || (state.workDay?.isPlanned == true && isNonWorkSelected)
    val isSavedNonWork = savedDayType in nonWorkSaveTypes && state.selectedDayType == savedDayType && state.workDay.isPlanned != true

    val dayTypes = DayTypeUi.entries.map { ui ->
        val color = if (ui.type == DayType.WORK) MaterialTheme.colorScheme.primary else ui.accentColor
        ui.type to Triple(ui.pickerLabel, ui.icon, color)
    }
    val currentDayTypeEntry = dayTypes.find { it.first == state.selectedDayType }
    val (currentDayTypeLabel, currentDayTypeIcon, currentDayTypeColor) = currentDayTypeEntry?.second
        ?: Triple("Arbeitstag", Icons.Default.Work, MaterialTheme.colorScheme.primary)

    val statusLabel = when {
        state.isClockRunning -> "Läuft"
        dailyGoalReached -> "Fertig"
        state.timeBlocks.isNotEmpty() -> "Pausiert"
        isSavedNonWork -> currentDayTypeLabel
        isNonWorkSelected -> currentDayTypeLabel
        else -> null
    }
    val statusColor = when {
        state.isClockRunning -> MaterialTheme.colorScheme.primary
        remaining == 0 -> MaterialTheme.colorScheme.secondary
        isSavedNonWork || isNonWorkSelected -> currentDayTypeColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    var showDayTypeSheet by remember { mutableStateOf(false) }
    var sheetSelectedType by remember(state.selectedDayType) { mutableStateOf(state.selectedDayType) }
    var showFlextimeDetailsSheet by remember { mutableStateOf(false) }

    val isPaidOut = state.isSpecialVacationPaidOut
    val isAfterOct31 = state.selectedDate.isAfter(LocalDate.of(state.selectedDate.year, 10, 31))
    val isSpecialVacationBlocked = isPaidOut || isAfterOct31

    if (showDayTypeSheet) {
        AlertDialog(
            onDismissRequest = { showDayTypeSheet = false },
            title = {
                Text(
                    "Tagestyp auswählen",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    dayTypes.forEach { (type, info) ->
                        val (label, icon, color) = info
                        val isSelected = sheetSelectedType == type
                        val blockedReason = when {
                            type == DayType.SPECIAL_VACATION && isSpecialVacationBlocked ->
                                if (isPaidOut) "bereits ausgezahlt" else "nach dem 31.10. nicht mehr wählbar"
                            type == DayType.OVERTIME_DAY && state.overtimeDayTargetMinutes <= 0 -> "an diesem Tag kein Tagessoll"
                            type == DayType.OVERTIME_DAY && state.isOvertimeDayBlocked -> "kein Überstundenguthaben vorhanden"
                            else -> null
                        }
                        val isBlocked = blockedReason != null

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                            border = if (isSelected) BorderStroke(1.5.dp, color) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isBlocked) {
                                    sheetSelectedType = type
                                    onSelectDayType(type)
                                    showDayTypeSheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isBlocked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else color,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isBlocked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (blockedReason != null) {
                                        Text(
                                            text = blockedReason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = color,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDayTypeSheet = false }) {
                    Text("Schließen")
                }
            },
            dismissButton = {
                if (state.workDay != null && state.workDay.dayType != DayType.WORK) {
                    TextButton(
                        onClick = {
                            onDeleteDay()
                            showDayTypeSheet = false
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Eintrag löschen")
                    }
                }
            }
        )
    }

    if (showFlextimeDetailsSheet) {
        val isLive = state.isClockRunning && isToday
        val netMin = state.dayWorkTime.netMinutes
        val targetMin = state.dailyTargetMinutes.toLong()
        val hasCompletedBlocks = state.timeBlocks.any { it.endTime != null }
        val baseMin = state.baseFlextimeBalance.totalMinutes
        val totalMin = if (isLive) {
            state.liveFlextimeBalance?.totalMinutes ?: (baseMin + (netMin - targetMin))
        } else if (isToday) {
            state.flextimeBalance.totalMinutes
        } else {
            state.selectedDateFlextimeBalance.totalMinutes
        }
        val currentTotalMinutes = if (isLive) {
            state.liveFlextimeBalance?.totalMinutes ?: state.flextimeBalance.totalMinutes
        } else {
            state.flextimeBalance.totalMinutes
        }

        FlextimeDetailsSheet(
            content = FlextimeDetailsSheetContent.Daily(
                selectedDate = state.selectedDate,
                isToday = isToday,
                isLive = isLive,
                netMinutes = netMin,
                targetMinutes = targetMin,
                hasCompletedBlocks = hasCompletedBlocks,
                selectedDayType = state.selectedDayType,
                baseMinutes = baseMin,
                totalMinutes = totalMin,
                currentTotalMinutes = currentTotalMinutes
            ),
            onDismiss = { showFlextimeDetailsSheet = false }
        )
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val tH = state.dailyTargetMinutes / 60
            val tM = state.dailyTargetMinutes % 60
            val targetText = if (state.dailyTargetMinutes > 0) "${tH}h ${tM}min" else ""
            val prognosisText = if (state.isClockRunning && isToday && (remaining == null || remaining > 0)) {
                state.projectedEndTime?.formatCompact()
            } else null

            var rightColumnHeightDp by remember { mutableStateOf(135.dp) }
            val density = LocalDensity.current

            // Google Health style 2-column layout: Circle on left, 3 cards on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left: Circular progress gauge (Nettozeit + Soll + Feierabend inside)
                CircularWorkGauge(
                    netTimeText = netTimeText,
                    targetText = targetText,
                    progress = rawDailyProgress,
                    isClockRunning = state.isClockRunning,
                    dailyGoalReached = dailyGoalReached,
                    statusLabel = statusLabel,
                    statusColor = statusColor,
                    projectedEndTime = prognosisText,
                    overtimeMinutes = overtimeMinutes,
                    sizeDp = round(rightColumnHeightDp.value).toInt()
                )

                // Right: 3 compact metric cards
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .onSizeChanged { intSize ->
                            if (intSize.height > 0) {
                                val hDp = with(density) { intSize.height.toDp() }
                                if (abs(rightColumnHeightDp.value - hDp.value) > 0.5f) {
                                    rightColumnHeightDp = hDp
                                }
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Card 1: Gleitzeit (Saldo)
                    val isLiveFlextime = state.isClockRunning && isToday
                    val displayBalance = if (isLiveFlextime) {
                        state.liveFlextimeBalance ?: state.flextimeBalance
                    } else {
                        state.flextimeBalance
                    }
                    val balanceMin = displayBalance.totalMinutes
                    val bH = abs(balanceMin) / 60
                    val bM = abs(balanceMin) % 60
                    val bSign = if (balanceMin >= 0L) "+" else "-"
                    val balanceText = "$bSign${bH}h ${bM}m"
                    val isPos = balanceMin >= 0L

                    HeroMetricCard(
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        iconTint = if (isPos) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        iconBgColor = if (isPos) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                        borderGlowColor = if (isPos) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                        title = "Gleitzeit",
                        value = balanceText,
                        subtitle = FlextimeBalance.shortWarningBadge(balanceMin),
                        valueColor = if (isPos) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                        isLive = isLiveFlextime,
                        liveColor = if (isPos) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showFlextimeDetailsSheet = true
                        }
                    )

                    // Card 2: Pause
                    val breakMin = state.dayWorkTime.breakMinutes
                    val breakText = if (breakMin > 0) "${breakMin} min" else "–"
                    val breakSubtitle = when {
                        state.breakCheckResult.violations.isNotEmpty() -> "Pflicht!"
                        state.dayWorkTime.netMinutes >= 360 && breakMin < 30 -> "30m nötig"
                        breakMin >= 30 -> "OK ✓"
                        else -> null
                    }

                    HeroMetricCard(
                        icon = Icons.Default.Coffee,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                        title = "Pause",
                        value = breakText,
                        subtitle = breakSubtitle,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    )

                    // Card 3: Verbleibend
                    val remainingText = when {
                        remaining == 0 -> "Erreicht ✓"
                        remaining != null -> {
                            val rH = remaining / 60
                            val rM = remaining % 60
                            if (rH > 0) "${rH}h ${rM}m" else "${rM}min"
                        }
                        else -> "–"
                    }

                    HeroMetricCard(
                        icon = if (remaining == 0) Icons.Default.CheckCircle else Icons.Default.HourglassTop,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        iconBgColor = MaterialTheme.colorScheme.secondaryContainer,
                        title = "Verbleibend",
                        value = remainingText,
                        valueColor = if (remaining == 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                    )
                }
            }

            // Bottom quick action pill buttons (Google Health style)
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val holidayName = PublicHolidays.getHolidayName(state.selectedDate)

                // Eintragen / Löschen
                if (needsSave) {
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onSaveDayType(state.selectedDayType)
                        },
                        enabled = holidayName == null,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Eintragen", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                } else if (isSavedNonWork) {
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onDeleteDay()
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Löschen", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onManualEntryClick,
                        enabled = holidayName == null,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Eintragen", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }

                // Starten / Stoppen
                if (isToday) {
                    val clockEnabled = holidayName == null && state.selectedDayType !in setOf(
                        DayType.VACATION, DayType.SPECIAL_VACATION,
                        DayType.FLEX_DAY, DayType.SICK_DAY, DayType.OVERTIME_DAY
                    )
                    FilledTonalButton(
                        onClick = onClockToggle,
                        enabled = clockEnabled,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (state.isClockRunning) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (state.isClockRunning) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (state.isClockRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.isClockRunning) "Stoppen" else "Starten",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }

                // Location toggle button (Office / Home-Office)
                run {
                    val locationNotApplicable = state.selectedDayType in setOf(
                        DayType.VACATION, DayType.SPECIAL_VACATION,
                        DayType.FLEX_DAY, DayType.SICK_DAY, DayType.OVERTIME_DAY
                    )
                    val locationFixed = state.selectedDayType == DayType.BUSINESS_TRIP
                    val locationButtonEnabled = !locationNotApplicable && !locationFixed
                    val effectiveLocation = if (locationFixed) WorkLocation.OFFICE else state.selectedLocation
                    val isOffice = effectiveLocation == WorkLocation.OFFICE
                    FilledTonalIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLocationChange(if (isOffice) WorkLocation.HOME_OFFICE else WorkLocation.OFFICE)
                        },
                        enabled = locationButtonEnabled,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = (if (isOffice) OfficeColor else HomeOfficeColor).copy(alpha = 0.16f),
                            contentColor = if (isOffice) OfficeColor else HomeOfficeColor
                        ),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Crossfade(
                            targetState = isOffice,
                            animationSpec = tween(200),
                            label = "loc_switcher_crossfade"
                        ) { officeSelected ->
                            Icon(
                                imageVector = if (officeSelected) Icons.Default.Business else Icons.Default.Home,
                                contentDescription = if (officeSelected) "Arbeitsort: Büro (tippen für Home-Office)" else "Arbeitsort: Home-Office (tippen für Büro)",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Second small button: Tagestyp button
                FilledTonalIconButton(
                    onClick = { showDayTypeSheet = true },
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = currentDayTypeIcon,
                        contentDescription = "Tagestyp wählen",
                        tint = currentDayTypeColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            if (state.dayWorkTime.exceedsMaxHours) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Achtung: Max. 10h Arbeitszeit überschritten!",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

            val breakViolations = state.breakCheckResult.violations
            if (breakViolations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                breakViolations.forEach { violation ->
                    val text = when (violation.type) {
                        BreakViolationType.CONTINUOUS_WORK_EXCEEDS_6H ->
                            "⚠ Über 6h ohne Pause (${violation.continuousWorkMinutes / 60}h ${violation.continuousWorkMinutes % 60}min)"
                        BreakViolationType.INSUFFICIENT_TOTAL_BREAK ->
                            "⚠ Pause zu kurz: ${violation.actualBreakMinutes}min / 30min (§4 ArbZG)"
                        BreakViolationType.INSUFFICIENT_TOTAL_BREAK_9H ->
                            "⚠ Pause zu kurz: ${violation.actualBreakMinutes}min / 45min (§4 ArbZG)"
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (state.hasTimeBlockOverlap) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "⚠ Achtung: Zeitblöcke überlappen sich!",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
            val currentFlexMin = (if (state.isClockRunning && isToday) state.liveFlextimeBalance ?: state.flextimeBalance else state.flextimeBalance).totalMinutes
            val flexWarning = FlextimeBalance.warningMessage(currentFlexMin)
            if (flexWarning != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "⚠ $flexWarning",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (currentFlexMin < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
