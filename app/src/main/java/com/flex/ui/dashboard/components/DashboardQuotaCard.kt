package com.flex.ui.dashboard.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flex.ui.components.TOOLTIP_OFFICE_QUOTA
import com.flex.ui.components.TOOLTIP_OFFICE_QUOTA_TITLE
import com.flex.ui.components.TileCardHeader
import com.flex.ui.dashboard.DashboardUiState
import com.flex.ui.format.TimeFormatters
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.OfficeColor

@Composable
internal fun DashboardQuotaCard(
    state: DashboardUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            TileCardHeader(
                icon = Icons.Default.Business,
                title = "Büro-Quote",
                tooltipTitle = TOOLTIP_OFFICE_QUOTA_TITLE,
                tooltipText = TOOLTIP_OFFICE_QUOTA,
                trailing = {
                    StatusBadge(
                        isActualMet = state.quotaStatus.quotaMet,
                        isProjectedMet = state.forecast?.isProjectedQuotaMet ?: state.quotaStatus.quotaMet,
                        hasPlannedDays = (state.forecast?.plannedOfficeDays ?: 0) > 0
                    )
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPreviousMonth()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Vorheriger Monat", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = state.selectedYearMonth.format(TimeFormatters.MONTH_YEAR_DE),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNextMonth()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Nächster Monat", modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                "Ziel: Mindestens ${state.effectiveQuotaPercent}% Büro ODER ${state.effectiveQuotaMinDays} Büro-Tage",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            val quota = state.quotaStatus

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuotaStatItem(
                    label = "Büro",
                    value = TimeFormatters.formatWorkTime(quota.officeMinutes),
                    accentColor = OfficeColor,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Home-Office",
                    value = TimeFormatters.formatWorkTime(quota.homeOfficeMinutes),
                    accentColor = HomeOfficeColor,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Büro-Tage",
                    value = "${quota.officeDays} / ${state.effectiveQuotaMinDays}",
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Gesamt",
                    value = TimeFormatters.formatWorkTime(state.totalWorkMinutes),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                "Büro-Stundenanteil: ${TimeFormatters.formatPercent(quota.officePercent)} (Ziel: ${state.effectiveQuotaPercent}%)",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = {
                    calculateOfficePercentProgress(quota.officePercent, state.effectiveQuotaPercent)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = OfficeColor,
                trackColor = OfficeColor.copy(alpha = 0.15f),
                strokeCap = ProgressIndicatorDefaults.LinearStrokeCap
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                "Büro-Tage: ${quota.officeDays} von ${state.effectiveQuotaMinDays} Tagen",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = {
                    calculateOfficeDaysProgress(quota.officeDays, state.effectiveQuotaMinDays)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = OfficeColor,
                trackColor = OfficeColor.copy(alpha = 0.15f),
                strokeCap = ProgressIndicatorDefaults.LinearStrokeCap
            )

            val forecast = state.forecast
            if (forecast != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (forecast.isQuotaMet || forecast.isProjectedQuotaMet) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = "Prognose (inkl. Planung)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (forecast.plannedOfficeDays > 0 || forecast.plannedHomeOfficeDays > 0) {
                                Text(
                                    text = "+${forecast.plannedOfficeDays} Büro / +${forecast.plannedHomeOfficeDays} HO geplant",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (forecast.projectedQuotaText.isNotEmpty()) {
                            Text(
                                text = forecast.projectedQuotaText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!forecast.isQuotaMet && forecast.quotaPacingText.isNotEmpty() && forecast.quotaPacingText != forecast.projectedQuotaText) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = forecast.quotaPacingText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            )
                        }

                        if (forecast.projectedFlextimeText != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = forecast.projectedFlextimeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun calculateOfficePercentProgress(
    officePercent: Double,
    effectiveQuotaPercent: Int
): Float = when {
    effectiveQuotaPercent <= 0 -> 1f
    officePercent.isNaN() -> 0f
    else -> (officePercent / effectiveQuotaPercent.toDouble()).toFloat().coerceIn(0f, 1f)
}

internal fun calculateOfficeDaysProgress(
    officeDays: Int,
    effectiveQuotaMinDays: Int
): Float = if (effectiveQuotaMinDays > 0) {
    (officeDays.toFloat() / effectiveQuotaMinDays.toFloat()).coerceIn(0f, 1f)
} else {
    1f
}
