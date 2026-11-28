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
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flex.ui.components.TOOLTIP_VACATION
import com.flex.ui.components.TOOLTIP_VACATION_TITLE
import com.flex.ui.components.TileCardHeader
import com.flex.ui.dashboard.VacationInfo
import com.flex.ui.theme.VacationColor

@Composable
internal fun AnnualVacationCard(vacationInfo: VacationInfo) {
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
                icon = Icons.Default.BeachAccess,
                iconTint = VacationColor,
                iconContainerColor = VacationColor.copy(alpha = 0.15f),
                title = "Jahresurlaub",
                tooltipTitle = TOOLTIP_VACATION_TITLE,
                tooltipText = TOOLTIP_VACATION,
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = VacationColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "${vacationInfo.remainingVacationDays} Tage übrig",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = VacationColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuotaStatItem(
                    label = "Anspruch",
                    value = "${vacationInfo.annualDays} T",
                    accentColor = VacationColor,
                    modifier = Modifier.weight(1f)
                )
                if (vacationInfo.carryOverDays > 0) {
                    QuotaStatItem(
                        label = "Übertrag",
                        value = "${vacationInfo.carryOverDays} T",
                        modifier = Modifier.weight(1f)
                    )
                }
                QuotaStatItem(
                    label = "Genommen",
                    value = "${vacationInfo.usedVacationDays} T",
                    modifier = Modifier.weight(1f)
                )
                if (vacationInfo.plannedVacationDays > 0) {
                    QuotaStatItem(
                        label = "Geplant",
                        value = "${vacationInfo.plannedVacationDays} T",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { calculateAnnualVacationProgress(vacationInfo) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = VacationColor,
                trackColor = VacationColor.copy(alpha = 0.15f),
                strokeCap = ProgressIndicatorDefaults.LinearStrokeCap
            )
        }
    }
}

internal fun calculateAnnualVacationProgress(vacationInfo: VacationInfo): Float {
    val totalAvailable = vacationInfo.annualDays + vacationInfo.carryOverDays
    val totalUsedAndPlanned = vacationInfo.usedVacationDays + vacationInfo.plannedVacationDays
    return if (totalAvailable > 0) {
        (totalUsedAndPlanned.toFloat() / totalAvailable.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
}
