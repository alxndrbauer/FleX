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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val SHEET_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMAN)
private val SHEET_SHORT_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.", Locale.GERMAN)
private val SHEET_MONTH_YEAR_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN)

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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            else -> "Aufschlüsselung für ${data.selectedDate.format(SHEET_DATE_FORMATTER)}"
        },
        isPositive = true,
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
                    "Arbeitstag (${data.selectedDate.format(SHEET_SHORT_DATE_FORMATTER)})"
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
                    formatWorkTime(data.netMinutes)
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

                MetricColumn(
                    label = "Tagessoll",
                    value = if (data.targetMinutes > 0) formatWorkTime(data.targetMinutes) else "–"
                )

                Text(
                    text = "=",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val diffText = if (isNotStartedToday) "–" else formatDayDiff(dayDiff)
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

            val calcExplanation = when {
                isNotStartedToday ->
                    "Noch keine Arbeitszeit erfasst. Das Tagessoll (${formatWorkTime(data.targetMinutes)}) wird bei Arbeitsbeginn verrechnet."
                data.selectedDayType == DayType.FLEX_DAY ->
                    "Gleitzeittag: Volles Tagessoll (${formatWorkTime(data.targetMinutes)}) wird vom Gleitzeitsaldo abgezogen."
                data.selectedDayType == DayType.OVERTIME_DAY ->
                    "Überstundentag: Voller Tag wird vom Überstundenkonto abgezogen (Gleitzeit bleibt unberührt)."
                data.selectedDayType in setOf(DayType.VACATION, DayType.SPECIAL_VACATION, DayType.SICK_DAY) ->
                    "${getDayTypeLabel(data.selectedDayType)}: Neutral für den Gleitzeitsaldo (keine Differenz)."
                data.selectedDayType == DayType.SATURDAY_BONUS ->
                    if (data.netMinutes > 0) {
                        "Samstagsarbeit: ${formatWorkTime(data.netMinutes)} Netto + 50% Bonus (${formatWorkTime((data.netMinutes * 0.5).toLong())}) = ${formatWorkTime((data.netMinutes * 1.5).toLong())} auf Überstundenkonto."
                    } else {
                        "Samstagsarbeit: Arbeitszeit wird + 50% auf das Überstundenkonto angerechnet."
                    }
                data.targetMinutes == 0L && data.netMinutes > 0L ->
                    "Arbeitsfreier Tag: Gesamte Arbeitszeit (+${formatWorkTime(data.netMinutes)}) wird als Gleitzeit verbucht."
                data.targetMinutes == 0L ->
                    "Arbeitsfreier Tag"
                else ->
                    "${formatWorkTime(data.netMinutes)} Netto − ${formatWorkTime(data.targetMinutes)} Soll = ${formatDayDiff(dayDiff)}"
            }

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
    val dateLabel = if (data.isToday) "Heute" else data.selectedDate.format(SHEET_SHORT_DATE_FORMATTER)
    val formulaText = if (isNotStartedToday) {
        "${formatFlextimeBalance(data.baseMinutes)} (Basis) = ${formatFlextimeBalance(data.totalMinutes)}"
    } else {
        "${formatFlextimeBalance(data.baseMinutes)} (Basis) + (${formatDayDiff(dayDiff)}) ($dateLabel) = ${formatFlextimeBalance(data.totalMinutes)}"
    }

    TotalBalanceCard(
        title = totalTitle,
        totalMinutes = data.totalMinutes,
        formulaText = formulaText
    ) {
        if (!data.isToday && data.totalMinutes != data.currentTotalMinutes) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Aktueller Gesamtsaldo heute: ${formatFlextimeBalance(data.currentTotalMinutes)}",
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
    val monthName = data.yearMonth.format(SHEET_MONTH_YEAR_FORMATTER)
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
                            text = formatWorkTime(data.actualWorkedMinutesMonth),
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
                            text = formatWorkTime(data.workedMinutesMonth),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            val workedText = formatWorkTime(data.workedMinutesMonth)
            val targetText = if (isCurrentMonth) {
                formatWorkTime(data.targetMinutesToDate)
            } else {
                formatWorkTime(data.targetMinutesMonth)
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
                    value = formatFlextimeBalance(data.differenceMinutesMonth),
                    valueColor = diffColor,
                    horizontalAlignment = Alignment.End
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                thickness = 0.8.dp
            )

            val diffExplanation = when {
                isCurrentMonth ->
                    "$workedText (Angerechnet) − $targetText (Soll bisher) = ${formatFlextimeBalance(data.differenceMinutesMonth)}"
                isPastMonth ->
                    "$workedText (Angerechnet) − $targetText (Monatssoll) = ${formatFlextimeBalance(data.differenceMinutesMonth)}"
                else ->
                    "Monatssoll: ${formatWorkTime(data.targetMinutesMonth)} · Geplante Abweichung: ${formatFlextimeBalance(data.differenceMinutesMonth)}"
            }

            Text(
                text = diffExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )

            if (isCurrentMonth) {
                Text(
                    text = "Monatssoll gesamt: ${formatWorkTime(data.targetMinutesMonth)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }

    val remainingDelta = data.totalMinutes - (data.baseMinutes + data.differenceMinutesMonth)
    val formulaText = when {
        isPastMonth ->
            "${formatFlextimeBalance(data.baseMinutes)} (Übertrag) + (${formatFlextimeBalance(data.differenceMinutesMonth)}) ($monthName) = ${formatFlextimeBalance(data.totalMinutes)}"
        isCurrentMonth && remainingDelta != 0L ->
            "${formatFlextimeBalance(data.baseMinutes)} (Übertrag) + (${formatFlextimeBalance(data.differenceMinutesMonth)}) (bisher) + (${formatFlextimeBalance(remainingDelta)}) (Planung) = ${formatFlextimeBalance(data.totalMinutes)}"
        isCurrentMonth ->
            "${formatFlextimeBalance(data.baseMinutes)} (Übertrag) + (${formatFlextimeBalance(data.differenceMinutesMonth)}) (bisher) = ${formatFlextimeBalance(data.totalMinutes)}"
        else ->
            "${formatFlextimeBalance(data.baseMinutes)} (Übertrag) + (${formatFlextimeBalance(data.differenceMinutesMonth)}) (Planung $monthName) = ${formatFlextimeBalance(data.totalMinutes)}"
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
                text = formatFlextimeBalance(baseMinutes),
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
                    text = formatFlextimeBalance(totalMinutes),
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

private fun formatWorkTime(minutes: Long): String {
    val absM = abs(minutes)
    val h = absM / 60
    val m = absM % 60
    val mStr = if (h > 0 && m < 10) "0$m" else "$m"
    return if (h > 0) "${h}h ${mStr}m" else "${m}m"
}

private fun formatDayDiff(minutes: Long): String {
    val absM = abs(minutes)
    val h = absM / 60
    val m = absM % 60
    val sign = when {
        minutes > 0L -> "+"
        minutes < 0L -> "-"
        else -> ""
    }
    return when {
        h > 0 -> {
            val mStr = if (m < 10) "0$m" else "$m"
            "$sign${h}h ${mStr}m"
        }
        minutes == 0L -> "0m"
        else -> "$sign${m}m"
    }
}

private fun formatFlextimeBalance(minutes: Long): String {
    val absM = abs(minutes)
    val h = absM / 60
    val m = absM % 60
    val sign = if (minutes >= 0L) "+" else "-"
    val mStr = if (m < 10) "0$m" else "$m"
    return "$sign${h}h ${mStr}m"
}

private fun getDayTypeLabel(type: DayType): String = when (type) {
    DayType.WORK -> "Arbeitstag"
    DayType.BUSINESS_TRIP -> "Dienstreise"
    DayType.VACATION -> "Urlaub"
    DayType.SPECIAL_VACATION -> "Sonderurlaub"
    DayType.FLEX_DAY -> "Gleitzeittag"
    DayType.OVERTIME_DAY -> "Überstundentag"
    DayType.SICK_DAY -> "Krank"
    DayType.SATURDAY_BONUS -> "Samstagsbonus"
}
