package com.flex.ui.dashboard.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flex.domain.model.CurrentWeekStatus
import com.flex.ui.components.TileCardHeader
import com.flex.ui.format.TimeFormatters
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.OfficeColor

@Composable
internal fun CurrentWeekCard(currentWeek: CurrentWeekStatus) {
    val progress = if (currentWeek.targetMinutes > 0) {
        (currentWeek.workedMinutes.toFloat() / currentWeek.targetMinutes.toFloat()).coerceIn(0f, 1f)
    } else 0f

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
                icon = Icons.Default.DateRange,
                title = "Aktuelle Woche (KW ${currentWeek.weekNumber})",
                trailing = {
                    Text(
                        text = "${TimeFormatters.formatWorkTime(currentWeek.workedMinutes)} / ${TimeFormatters.formatWorkTime(currentWeek.targetMinutes)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                strokeCap = ProgressIndicatorDefaults.LinearStrokeCap
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuotaStatItem(
                    label = "Büro",
                    value = "${currentWeek.officeDays} T",
                    accentColor = OfficeColor,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Home-Office",
                    value = "${currentWeek.homeOfficeDays} T",
                    accentColor = HomeOfficeColor,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Gearbeitet",
                    value = TimeFormatters.formatWorkTime(currentWeek.workedMinutes),
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Soll-Woche",
                    value = TimeFormatters.formatWorkTime(currentWeek.targetMinutes),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
