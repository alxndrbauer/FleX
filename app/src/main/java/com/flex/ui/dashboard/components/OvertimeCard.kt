package com.flex.ui.dashboard.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flex.domain.model.FlextimeBalance
import com.flex.ui.components.TOOLTIP_OVERTIME
import com.flex.ui.components.TOOLTIP_OVERTIME_TITLE
import com.flex.ui.components.TileCardHeader
import com.flex.ui.format.TimeFormatters
import java.time.YearMonth

@Composable
internal fun OvertimeCard(
    selectedYearMonth: YearMonth,
    flextimeBalance: FlextimeBalance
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
                icon = Icons.Default.Timer,
                title = "Überstunden",
                tooltipTitle = TOOLTIP_OVERTIME_TITLE,
                tooltipText = TOOLTIP_OVERTIME,
                trailing = {
                    Text(
                        text = flextimeBalance.formatOvertime(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (flextimeBalance.isOvertimePositive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Stand ${selectedYearMonth.format(TimeFormatters.MONTH_YEAR_DE)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
