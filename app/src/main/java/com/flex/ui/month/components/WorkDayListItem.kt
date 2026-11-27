package com.flex.ui.month.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flex.domain.model.DayType
import com.flex.domain.model.WorkDay
import com.flex.ui.format.TimeFormatters
import com.flex.ui.model.toUi
import com.flex.ui.month.MonthEntriesHelper
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkDayListItem(
    workDay: WorkDay,
    netMinutes: Long,
    dailyFlextime: Long? = null,
    flextime: Long? = null,
    hasOverlap: Boolean = false,
    now: LocalTime = LocalTime.of(12, 0),
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.surface.let {
        (it.red * 0.299f + it.green * 0.587f + it.blue * 0.114f) < 0.5f
    }

    val badgeInfo = MonthEntriesHelper.getDayTypeBadgeInfo(workDay, now)

    val isWorkType = workDay.dayType in listOf(DayType.WORK, DayType.SATURDAY_BONUS, DayType.BUSINESS_TRIP)
    val workBlocks = remember(workDay.timeBlocks) { workDay.timeBlocks.sortedBy { it.startTime } }

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Prägnantes Icon-Badge für den Tagestyp (42dp x 42dp)
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeInfo.accentColor.copy(alpha = if (isDark) 0.20f else 0.12f))
                    .border(
                        1.dp,
                        badgeInfo.accentColor.copy(alpha = if (isDark) 0.40f else 0.25f),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeInfo.icon,
                    fontSize = if (MonthEntriesHelper.isCompoundBadgeIcon(badgeInfo.icon)) 13.sp else 20.sp,
                    textAlign = TextAlign.Center
                )
            }

            // Linke Seite: Wochentag fett + formatiertes Datum, gestempelte Zeitblöcke
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val (dayPrefix, dateSuffix) = MonthEntriesHelper.formatWorkDayHeaderDate(workDay.date)
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            append(dayPrefix)
                        }
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            append(dateSuffix)
                        }
                    },
                    style = MaterialTheme.typography.titleSmall
                )

                // Optional note
                if (!workDay.note.isNullOrBlank()) {
                    Text(
                        text = workDay.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Gestempelte Zeitblöcke als kompakte abgerundete M3-Pills
                if (isWorkType && workBlocks.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        workBlocks.forEach { block ->
                            val locUi = block.location.toUi()
                            val startStr = block.startTime.format(TimeFormatters.TIME_HH_MM)
                            val endStr = block.endTime?.format(TimeFormatters.TIME_HH_MM) ?: "jetzt"
                            val locationLabel = locUi.shortLabel
                            val locationDotColor = locUi.accentColor
                            val locationTextColor = MonthEntriesHelper.getAccessibleLocationTextColor(
                                location = block.location,
                                isDark = isDark
                            )

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(locationDotColor)
                                    )
                                    Text(
                                        text = "$startStr – $endStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = locationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = locationTextColor
                                    )
                                    if (block.isDuration) {
                                        Icon(
                                            imageVector = Icons.Default.Timer,
                                            contentDescription = "Gesamtzeit (Ungerundet)",
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Rechte Seite: Große Nettoarbeitszeit, Tages-Differenz Chip, Kumulierter Saldo, Warnung
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val netFormatted = MonthEntriesHelper.formatNetWorkTime(netMinutes)
                if (netFormatted.isNotEmpty()) {
                    Text(
                        text = netFormatted,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                if (dailyFlextime != null && (isWorkType || workDay.dayType == DayType.FLEX_DAY || dailyFlextime != 0L)) {
                    val isPositive = dailyFlextime >= 0
                    val diffText = MonthEntriesHelper.formatDailyFlextime(dailyFlextime)

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isPositive) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = diffText,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isPositive) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1
                        )
                    }
                }

                if (flextime != null) {
                    val saldoText = MonthEntriesHelper.formatCumulativeFlextime(flextime)
                    Text(
                        text = saldoText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (hasOverlap) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                "Überlappung",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
