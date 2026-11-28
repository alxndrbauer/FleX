package com.flex.ui.analytics.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flex.domain.model.LocationDistribution
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.OfficeColor
import java.util.Locale

private const val MINUTES_PER_HOUR = 60L
private const val FULL_PERCENT = 100.0

@Composable
fun LocationDistributionChart(
    distribution: LocationDistribution,
    modifier: Modifier = Modifier
) {
    val totalMinutes = distribution.officeMinutes + distribution.homeOfficeMinutes

    if (totalMinutes <= 0L) {
        ChartEmptyState(modifier = modifier, textAlign = TextAlign.Start)
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Office percentage
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Büro",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = formatLocationDurationWithPercent(
                    distribution.officeMinutes,
                    distribution.officePercent
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = OfficeColor
            )
        }
        LinearProgressIndicator(
            progress = { locationPercentProgress(distribution.officePercent) },
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
            color = OfficeColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        // Home-Office percentage
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Home-Office",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = formatLocationDurationWithPercent(
                    distribution.homeOfficeMinutes,
                    distribution.homeOfficePercent
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = HomeOfficeColor
            )
        }
        LinearProgressIndicator(
            progress = { locationPercentProgress(distribution.homeOfficePercent) },
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
            color = HomeOfficeColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

internal fun formatLocationDurationWithPercent(minutes: Long, percent: Double): String {
    val hours = minutes / MINUTES_PER_HOUR
    val mins = minutes % MINUTES_PER_HOUR
    return "${hours}h ${mins}m (${String.format(Locale.GERMAN, "%.1f", percent)}%)"
}

internal fun locationPercentProgress(percent: Double): Float {
    if (percent.isNaN()) return 0f
    return (percent / FULL_PERCENT).toFloat().coerceIn(0f, 1f)
}
