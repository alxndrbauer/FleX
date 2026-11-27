package com.flex.ui.month.dialogs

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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.flex.ui.format.TimeFormatters
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun MonthExportDialog(
    yearMonth: YearMonth,
    overlappingDates: Set<LocalDate>,
    onDismiss: () -> Unit,
    onExportCsv: (String) -> Unit,
    onExportPdf: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val yearMonthStr = yearMonth.format(TimeFormatters.YEAR_MONTH_ISO)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monat exportieren") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (overlappingDates.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            val datesText = overlappingDates.sorted().joinToString(", ") {
                                it.format(TimeFormatters.DATE_D_MMMM)
                            }
                            Text(
                                text = "Achtung: Überlappende Zeitblöcke am $datesText. Im Export können Arbeitszeiten fehlerhaft summiert sein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                Text("Format wählen:")
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                        onExportCsv("flex_$yearMonthStr.csv")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("CSV")
                }
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                        onExportPdf("flex_$yearMonthStr.pdf")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("PDF")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}
