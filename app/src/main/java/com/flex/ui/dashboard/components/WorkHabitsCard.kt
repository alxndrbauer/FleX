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
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flex.domain.model.WorkHabits
import com.flex.ui.components.TileCardHeader
import com.flex.ui.format.TimeFormatters
import java.time.YearMonth

@Composable
internal fun WorkHabitsCard(
    selectedYearMonth: YearMonth,
    workHabits: WorkHabits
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
                icon = Icons.Default.Schedule,
                title = "Arbeitszeit-Gewohnheiten"
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Durchschnittswerte in ${selectedYearMonth.format(TimeFormatters.MONTH_YEAR_DE)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            val startStr = workHabits.avgStartTime?.format(TimeFormatters.TIME_HH_MM)?.plus(" Uhr") ?: "-"
            val endStr = workHabits.avgEndTime?.format(TimeFormatters.TIME_HH_MM)?.plus(" Uhr") ?: "-"

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuotaStatItem(
                    label = "Ø Beginn",
                    value = startStr,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Ø Feierabend",
                    value = endStr,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Ø Netto",
                    value = TimeFormatters.formatWorkTime(workHabits.avgNetMinutes),
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Ø Pause",
                    value = "${workHabits.avgBreakMinutes}m",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
