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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flex.domain.model.AbsenceSummary
import com.flex.ui.components.TileCardHeader
import com.flex.ui.theme.BusinessTripColor
import com.flex.ui.theme.FlexDayColor
import com.flex.ui.theme.SickDayColor
import com.flex.ui.theme.SpecialVacationColor
import com.flex.ui.theme.VacationColor

@Composable
internal fun AbsenceOverviewCard(
    selectedYear: Int,
    absenceSummary: AbsenceSummary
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
                icon = Icons.Default.CalendarToday,
                title = "Abwesenheiten im Überblick ($selectedYear)"
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuotaStatItem(
                    label = "Urlaub",
                    value = "${absenceSummary.vacationDays} T",
                    accentColor = VacationColor,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Sonderurlaub",
                    value = "${absenceSummary.specialVacationDays} T",
                    accentColor = SpecialVacationColor,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Gleittag",
                    value = "${absenceSummary.flexDays} T",
                    accentColor = FlexDayColor,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Krank",
                    value = "${absenceSummary.sickDays} T",
                    accentColor = SickDayColor,
                    modifier = Modifier.weight(1f)
                )
                QuotaStatItem(
                    label = "Reise",
                    value = "${absenceSummary.businessTripDays} T",
                    accentColor = BusinessTripColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
