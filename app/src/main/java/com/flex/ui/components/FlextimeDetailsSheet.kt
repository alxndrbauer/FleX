package com.flex.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.ui.format.TimeFormatters
import com.flex.ui.model.toUi
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToLong

private const val SATURDAY_BONUS_FACTOR = 0.5

/**
 * Mode-specific data for [FlextimeDetailsSheet], supporting both daily and monthly breakdowns.
 */
sealed interface FlextimeDetailsSheetContent {
    val baseMinutes: Long
    val totalMinutes: Long

    data class Daily(
        val selectedDate: LocalDate,
        val isToday: Boolean,
        val isLive: Boolean,
        val netMinutes: Long,
        val targetMinutes: Long,
        val hasCompletedBlocks: Boolean,
        val selectedDayType: DayType,
        override val baseMinutes: Long,
        override val totalMinutes: Long,
        val currentTotalMinutes: Long
    ) : FlextimeDetailsSheetContent

    data class Monthly(
        val yearMonth: YearMonth,
        val currentYearMonth: YearMonth,
        val actualWorkedMinutesMonth: Long,
        val workedMinutesMonth: Long,
        val targetMinutesToDate: Long,
        val targetMinutesMonth: Long,
        val differenceMinutesMonth: Long,
        override val baseMinutes: Long,
        override val totalMinutes: Long
    ) : FlextimeDetailsSheetContent
}

/**
 * Unified modal bottom sheet displaying the flextime balance breakdown for a day or month.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlextimeDetailsSheet(
    content: FlextimeDetailsSheetContent,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (content) {
                is FlextimeDetailsSheetContent.Daily -> DailyFlextimeBreakdown(content)
                is FlextimeDetailsSheetContent.Monthly -> MonthlyFlextimeBreakdown(content)
            }
        }
    }
}

@Composable
private fun DailyFlextimeBreakdown(data: FlextimeDetailsSheetContent.Daily) {
    val isNotStartedToday = data.isToday &&
        !data.isLive &&
        !data.hasCompletedBlocks &&
        data.netMinutes == 0L &&
        data.targetMinutes > 0
    val dayDiff = if (isNotStartedToday) 0L else (data.totalMinutes - data.baseMinutes)

    SheetHeader(
        title = "Gleitzeit-Aufschlüsselung",
        subtitle = when {
            data.isLive -> "Echtzeit-Berechnung während der Arbeitszeit"
            data.isToday -> "Aufschlüsselung für den heutigen Tag"
            else -> "Aufschlüsselung für ${data.selectedDate.format(TimeFormatters.DATE_DD_MM_YYYY)}"
        },
        isPositive = calculateDailyHeaderIsPositive(dayDiff),
        showLiveBadge = data.isLive
    )

    BaseBalanceCard(
        title = if (data.isToday) "Stand bis gestern" else "Stand vor diesem Tag",
        subtitle = if (data.isToday) "Basis-Gleitzeitsaldo vor Arbeitsbeginn" else "Übertrag aus vorangegangenen Tagen",
        baseMinutes = data.baseMinutes
    )

    // Card 2: Heutiger Arbeitstag / Ausgewählter Tag
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (data.isToday) {
                    "Heutiger Arbeitstag"
                } else {
                    "Arbeitstag (${data.selectedDate.format(TimeFormatters.DATE_DD_MM)})"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isNonWorkDayType = data.selectedDayType in setOf(
                    DayType.VACATION,
                    DayType.SPECIAL_VACATION,
                    DayType.FLEX_DAY,
                    DayType.OVERTIME_DAY,
                    DayType.SICK_DAY
                )
                val netText = if (data.netMinutes > 0) {
                    TimeFormatters.formatWorkTime(data.netMinutes, omitZeroHours = true)
                } else if (isNonWorkDayType) {
                    "–"
                } else {
                    "0m"
                }

                MetricColumn(
                    label = if (data.isToday) "Netto heute" else "Netto",
                    value = netText
                )

                Text(
                    text = "vs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val targetValue = if (data.targetMinutes > 0) {
                    TimeFormatters.formatWorkTime(data.targetMinutes, omitZeroHours = true)
                } else {
                    "–"
                }
                MetricColumn(
                    label = "Tagessoll",
                    value = targetValue
                )

                Text(
                    text = "=",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val diffText = if (isNotStartedToday) "–" else TimeFormatters.formatSignedMinutes(dayDiff)
                val diffColor = when {
                    isNotStartedToday || dayDiff == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                    dayDiff > 0L -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.error
                }
                MetricColumn(
                    label = "Tages-Differenz",
                    value = diffText,
                    valueColor = diffColor,
                    horizontalAlignment = Alignment.End
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                thickness = 0.8.dp
            )

            val calcExplanation = formatDailyCalcExplanation(data, isNotStartedToday, dayDiff)

            Text(
                text = calcExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }
    }

    val totalTitle = when {
        data.isLive -> "Aktueller Live-Saldo (Gesamt)"
        data.isToday -> "Aktueller Gesamtsaldo"
        else -> "Saldo nach diesem Tag"
    }
    val dateLabel = if (data.isToday) "Heute" else data.selectedDate.format(TimeFormatters.DATE_DD_MM)
    val baseFormatted = TimeFormatters.formatFlextimeBalance(data.baseMinutes)
    val totalFormatted = TimeFormatters.formatFlextimeBalance(data.totalMinutes)
    val formulaText = if (isNotStartedToday) {
        "$baseFormatted (Basis) = $totalFormatted"
    } else {
        "$baseFormatted (Basis) + (${TimeFormatters.formatSignedMinutes(dayDiff)}) ($dateLabel) = $totalFormatted"
    }

    TotalBalanceCard(
        title = totalTitle,
        totalMinutes = data.totalMinutes,
        formulaText = formulaText
    ) {
        if (!data.isToday && data.totalMinutes != data.currentTotalMinutes) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Aktueller Gesamtsaldo heute: ${TimeFormatters.formatFlextimeBalance(data.currentTotalMinutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (data.isLive && dayDiff < 0L) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "💡 Hinweis: Der Live-Saldo sinkt morgens um das Tagessoll und wächst mit jeder gearbeiteten Minute an.",
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (isNotStartedToday) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "💡 Hinweis: Sobald die Arbeitszeiterfassung startet, wird das Tagessoll berücksichtigt und der Saldo wächst minütlich.",
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonthlyFlextimeBreakdown(data: FlextimeDetailsSheetContent.Monthly) {
    val monthName = data.yearMonth.format(TimeFormatters.MONTH_YEAR_DE)
    val isDiffPos = data.differenceMinutesMonth >= 0L
    val diffColor = if (isDiffPos) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    val isPastMonth = data.yearMonth.isBefore(data.currentYearMonth)
    val isCurrentMonth = data.yearMonth == data.currentYearMonth

    SheetHeader(
        title = "Monats-Gleitzeit",
        subtitle = "Aufschlüsselung für $monthName",
        isPositive = isDiffPos,
        showLiveBadge = false
    )

    BaseBalanceCard(
        title = "Übertrag aus Vormonaten",
        subtitle = "Basis-Saldo vor Monatsbeginn",
        baseMinutes = data.baseMinutes
    )

    // Card 2: Monatsergebnis
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val cardHeader = when {
                isPastMonth -> "Monatsergebnis ($monthName)"
                isCurrentMonth -> "Monatsergebnis bisher ($monthName)"
                else -> "Monatsplanung ($monthName)"
            }
            Text(
                text = cardHeader,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isCurrentMonth) "Geleistet (Netto bisher)" else "Geleistet (Netto)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = TimeFormatters.formatWorkTime(data.actualWorkedMinutesMonth, omitZeroHours = true),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isCurrentMonth) "Angerechnet (bisher)" else "Angerechnet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = TimeFormatters.formatWorkTime(data.workedMinutesMonth, omitZeroHours = true),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            val workedText = TimeFormatters.formatWorkTime(data.workedMinutesMonth, omitZeroHours = true)
            val targetText = if (isCurrentMonth) {
                TimeFormatters.formatWorkTime(data.targetMinutesToDate, omitZeroHours = true)
            } else {
                TimeFormatters.formatWorkTime(data.targetMinutesMonth, omitZeroHours = true)
            }
            val targetLabel = if (isCurrentMonth) "Soll (bisher)" else "Monatssoll"
            val diffLabel = if (isCurrentMonth) "Diff. (bisher)" else "Monats-Diff."

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricColumn(
                    label = "Angerechnet",
                    value = workedText,
                    smallValueStyle = true
                )
                Text(
                    text = "vs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MetricColumn(
                    label = targetLabel,
                    value = targetText,
                    smallValueStyle = true
                )
                Text(
                    text = "=",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MetricColumn(
                    label = diffLabel,
                    value = TimeFormatters.formatFlextimeBalance(data.differenceMinutesMonth),
                    valueColor = diffColor,
                    horizontalAlignment = Alignment.End
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                thickness = 0.8.dp
            )

            val monthDiffFormatted = TimeFormatters.formatFlextimeBalance(data.differenceMinutesMonth)
            val diffExplanation = when {
                isCurrentMonth ->
                    "$workedText (Angerechnet) − $targetText (Soll bisher) = $monthDiffFormatted"
                isPastMonth ->
                    "$workedText (Angerechnet) − $targetText (Monatssoll) = $monthDiffFormatted"
                else -> {
                    val monthTargetFormatted =
                        TimeFormatters.formatWorkTime(data.targetMinutesMonth, omitZeroHours = true)
                    "Monatssoll: $monthTargetFormatted · Geplante Abweichung: $monthDiffFormatted"
                }
            }

            Text(
                text = diffExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )

            if (isCurrentMonth) {
                val monthTargetFormatted =
                    TimeFormatters.formatWorkTime(data.targetMinutesMonth, omitZeroHours = true)
                Text(
                    text = "Monatssoll gesamt: $monthTargetFormatted",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }

    val remainingDelta = data.totalMinutes - (data.baseMinutes + data.differenceMinutesMonth)
    val baseFormatted = TimeFormatters.formatFlextimeBalance(data.baseMinutes)
    val monthDiffFormatted = TimeFormatters.formatFlextimeBalance(data.differenceMinutesMonth)
    val totalFormatted = TimeFormatters.formatFlextimeBalance(data.totalMinutes)
    val formulaText = when {
        isPastMonth ->
            "$baseFormatted (Übertrag) + ($monthDiffFormatted) ($monthName) = $totalFormatted"
        isCurrentMonth && remainingDelta != 0L -> {
            val planFormatted = TimeFormatters.formatFlextimeBalance(remainingDelta)
            "$baseFormatted (Übertrag) + ($monthDiffFormatted) (bisher) + ($planFormatted) (Planung) = $totalFormatted"
        }
        isCurrentMonth ->
            "$baseFormatted (Übertrag) + ($monthDiffFormatted) (bisher) = $totalFormatted"
        else ->
            "$baseFormatted (Übertrag) + ($monthDiffFormatted) (Planung $monthName) = $totalFormatted"
    }

    TotalBalanceCard(
        title = if (isPastMonth) "Gesamtsaldo nach diesem Monat" else "Prognostizierter Gesamtsaldo",
        totalMinutes = data.totalMinutes,
        formulaText = formulaText
    )
}

@Composable
private fun SheetHeader(
    title: String,
    subtitle: String,
    isPositive: Boolean,
    showLiveBadge: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    if (isPositive) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.errorContainer
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPositive) {
                    Icons.AutoMirrored.Filled.TrendingUp
                } else {
                    Icons.AutoMirrored.Filled.TrendingDown
                },
                contentDescription = null,
                tint = if (isPositive) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
                modifier = Modifier.size(24.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (showLiveBadge) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BaseBalanceCard(
    title: String,
    subtitle: String,
    baseMinutes: Long
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = TimeFormatters.formatFlextimeBalance(baseMinutes),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (baseMinutes >= 0L) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }
    }
}

@Composable
private fun TotalBalanceCard(
    title: String,
    totalMinutes: Long,
    formulaText: String,
    extraContent: @Composable () -> Unit = {}
) {
    val saldoColor = if (totalMinutes >= 0L) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.error
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, saldoColor.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = TimeFormatters.formatFlextimeBalance(totalMinutes),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = saldoColor
                )
            }

            Text(
                text = formulaText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )

            val totalWarning = FlextimeBalance.warningMessage(totalMinutes)
            if (totalWarning != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (totalMinutes < 0L) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }).copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (totalMinutes < 0L) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                        Text(
                            text = totalWarning,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (totalMinutes < 0L) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                    }
                }
            }

            extraContent()
        }
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    smallValueStyle: Boolean = false,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start
) {
    Column(horizontalAlignment = horizontalAlignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (smallValueStyle) {
                MaterialTheme.typography.bodyMedium
            } else {
                MaterialTheme.typography.titleMedium
            },
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

internal fun calculateDailyHeaderIsPositive(dayDiff: Long): Boolean = dayDiff >= 0L

internal fun formatDailyCalcExplanation(
    data: FlextimeDetailsSheetContent.Daily,
    isNotStartedToday: Boolean,
    dayDiff: Long
): String = when {
    isNotStartedToday -> {
        val target = TimeFormatters.formatWorkTime(data.targetMinutes, omitZeroHours = true)
        "Noch keine Arbeitszeit erfasst. Das Tagessoll ($target) wird bei Arbeitsbeginn verrechnet."
    }
    data.selectedDayType == DayType.FLEX_DAY -> {
        val target = TimeFormatters.formatWorkTime(data.targetMinutes, omitZeroHours = true)
        "Gleitzeittag: Volles Tagessoll ($target) wird vom Gleitzeitsaldo abgezogen."
    }
    data.selectedDayType == DayType.OVERTIME_DAY ->
        "Überstundentag: Voller Tag wird vom Überstundenkonto abgezogen (Gleitzeit bleibt unberührt)."
    data.selectedDayType in setOf(DayType.VACATION, DayType.SPECIAL_VACATION, DayType.SICK_DAY) ->
        "${data.selectedDayType.toUi().label}: Neutral für den Gleitzeitsaldo (keine Differenz)."
    data.selectedDayType == DayType.SATURDAY_BONUS ->
        if (data.netMinutes > 0) {
            val bonus = (data.netMinutes * SATURDAY_BONUS_FACTOR).roundToLong()
            val total = data.netMinutes + bonus
            val netText = TimeFormatters.formatWorkTime(data.netMinutes, omitZeroHours = true)
            val bonusText = TimeFormatters.formatWorkTime(bonus, omitZeroHours = true)
            val totalText = TimeFormatters.formatWorkTime(total, omitZeroHours = true)
            "Samstagsarbeit: $netText Netto + 50% Bonus ($bonusText) = $totalText auf Überstundenkonto."
        } else {
            "Samstagsarbeit: Arbeitszeit wird + 50% auf das Überstundenkonto angerechnet."
        }
    data.targetMinutes == 0L && data.netMinutes > 0L -> {
        val netText = TimeFormatters.formatWorkTime(data.netMinutes, omitZeroHours = true)
        "Arbeitsfreier Tag: Gesamte Arbeitszeit (+$netText) wird als Gleitzeit verbucht."
    }
    data.targetMinutes == 0L ->
        "Arbeitsfreier Tag"
    else -> {
        val netText = TimeFormatters.formatWorkTime(data.netMinutes, omitZeroHours = true)
        val targetText = TimeFormatters.formatWorkTime(data.targetMinutes, omitZeroHours = true)
        "$netText Netto − $targetText Soll = ${TimeFormatters.formatSignedMinutes(dayDiff)}"
    }
}
