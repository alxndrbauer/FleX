package com.flex.ui.dashboard.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flex.domain.model.FlextimeChartPeriod
import com.flex.ui.analytics.components.FlextimeLineChart
import com.flex.ui.components.TOOLTIP_FLEXTIME
import com.flex.ui.components.TOOLTIP_FLEXTIME_TITLE
import com.flex.ui.components.TileCardHeader
import com.flex.ui.dashboard.DashboardUiState
import com.flex.ui.format.TimeFormatters

@Composable
internal fun FlextimeChartCard(
    state: DashboardUiState,
    onSelectPeriod: (FlextimeChartPeriod) -> Unit
) {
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
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                title = "Gleitzeit & Verlauf",
                tooltipTitle = TOOLTIP_FLEXTIME_TITLE,
                tooltipText = TOOLTIP_FLEXTIME,
                trailing = {
                    Text(
                        text = "Stand ${state.selectedYearMonth.format(TimeFormatters.MONTH_SHORT_YEAR_DE)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = state.flextimeBalance.formatDisplay(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (state.flextimeBalance.isPositive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Aktueller Gleitzeitsaldo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val currentSeries = if (state.selectedFlextimePeriod == FlextimeChartPeriod.MONTH) {
                    state.monthFlextimeSeries
                } else {
                    state.yearFlextimeSeries
                }
                if (currentSeries.isNotEmpty()) {
                    val lastPoint = currentSeries.last()
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (lastPoint.value >= 0)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = TimeFormatters.formatFlextimeBalance(lastPoint.value),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (lastPoint.value >= 0)
                                MaterialTheme.colorScheme.onPrimaryContainer
                            else
                                MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            val dashboardFlexWarning = state.flextimeBalance.thresholdWarningMessage
            if (dashboardFlexWarning != null) {
                val dashboardFlexNegative = state.flextimeBalance.totalMinutes < 0L
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = (if (dashboardFlexNegative) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer).copy(alpha = 0.5f),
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
                            tint = if (dashboardFlexNegative) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = dashboardFlexWarning,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (dashboardFlexNegative) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.selectedFlextimePeriod == FlextimeChartPeriod.MONTH,
                    onClick = { onSelectPeriod(FlextimeChartPeriod.MONTH) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text("Monat (${state.selectedYearMonth.format(TimeFormatters.MONTH_SHORT_DE)})")
                }
                SegmentedButton(
                    selected = state.selectedFlextimePeriod == FlextimeChartPeriod.YEAR,
                    onClick = { onSelectPeriod(FlextimeChartPeriod.YEAR) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text("Jahr (${state.selectedYear})")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val series = if (state.selectedFlextimePeriod == FlextimeChartPeriod.MONTH) {
                state.monthFlextimeSeries
            } else {
                state.yearFlextimeSeries
            }

            if (series.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.selectedFlextimePeriod == FlextimeChartPeriod.MONTH)
                            "Keine Arbeitszeiten für ${state.selectedYearMonth.format(TimeFormatters.MONTH_YEAR_DE)} erfasst."
                        else
                            "Keine Arbeitszeiten für das Jahr ${state.selectedYear} erfasst.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                FlextimeLineChart(
                    data = series,
                    modifier = Modifier.fillMaxWidth(),
                    chartHeight = 220.dp
                )
            }
        }
    }
}
