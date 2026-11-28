package com.flex.ui.dashboard.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flex.ui.components.TileCardHeader
import com.flex.ui.dashboard.VacationInfo
import com.flex.ui.theme.SpecialVacationColor
import java.time.LocalDate
import java.time.Month

@Composable
internal fun SpecialVacationStatusCard(
    selectedYear: Int,
    today: LocalDate,
    vacationInfo: VacationInfo,
    onShowPayoutDialog: () -> Unit,
    onShowRevertDialog: () -> Unit
) {
    if (vacationInfo.isSpecialPaidOut) {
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
                    iconTint = SpecialVacationColor,
                    iconContainerColor = SpecialVacationColor.copy(alpha = 0.15f),
                    title = "Sonderurlaub ausgezahlt"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = specialVacationPaidOutStatusText(vacationInfo.specialDays, selectedYear),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val canRevert = vacationInfo.canModifySpecialVacationPayout &&
                    !today.isAfter(LocalDate.of(selectedYear, 10, 31))
                if (canRevert) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onShowRevertDialog,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Auszahlung widerrufen", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    } else if (vacationInfo.remainingSpecialDays > 0) {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                val isUrgent = today.year == selectedYear && today.month >= Month.SEPTEMBER
                TileCardHeader(
                    icon = if (isUrgent) Icons.Default.Warning else Icons.Default.BeachAccess,
                    iconTint = if (isUrgent) MaterialTheme.colorScheme.error else SpecialVacationColor,
                    iconContainerColor = if (isUrgent) MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                    else SpecialVacationColor.copy(alpha = 0.15f),
                    title = if (isUrgent) "Sonderurlaub verfällt bald!" else "Sonderurlaub ($selectedYear)"
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (vacationInfo.plannedSpecialDays > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Davon ${vacationInfo.plannedSpecialDays} Tage geplant, ${vacationInfo.usedSpecialDays} genommen",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (vacationInfo.canPayoutSpecialDays) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onShowPayoutDialog,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = specialVacationPayoutButtonText(vacationInfo.specialDays),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else if (vacationInfo.usedSpecialDays > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Keine Auszahlung möglich, da bereits Sonderurlaub genommen wurde.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun SpecialVacationPayoutDialog(
    selectedYear: Int,
    specialDays: Int,
    plannedSpecialDays: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sonderurlaub auszahlen") },
        text = {
            Text(specialVacationPayoutDialogText(specialDays, selectedYear, plannedSpecialDays))
        },
        confirmButton = {
            Button(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirm()
            }) {
                Text("Auszahlen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

@Composable
internal fun SpecialVacationRevertDialog(
    selectedYear: Int,
    specialDays: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auszahlung widerrufen") },
        text = {
            Text(specialVacationRevertDialogText(specialDays, selectedYear))
        },
        confirmButton = {
            Button(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirm()
            }) {
                Text("Widerrufen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

internal fun specialVacationPaidOutStatusText(specialDays: Int, selectedYear: Int): String =
    "Die $specialDays Sonderurlaubstage für $selectedYear wurden vollständig zur Auszahlung markiert."

internal fun specialVacationPayoutButtonText(specialDays: Int): String =
    "Sonderurlaub auszahlen ($specialDays Tage)"

internal fun specialVacationPayoutDialogText(
    specialDays: Int,
    selectedYear: Int,
    plannedSpecialDays: Int
): String = if (plannedSpecialDays > 0) {
    "Du hast noch $plannedSpecialDays Sonderurlaubstage im Kalender geplant. " +
        "Beim Auszahlen werden diese gelöscht und alle $specialDays Tage als ausgezahlt markiert. " +
        "Möchtest du fortfahren?"
} else {
    "Möchtest du alle $specialDays Tage Sonderurlaub für $selectedYear auszahlen lassen? " +
        "Sie stehen danach nicht mehr im Kalender zur Verfügung."
}

internal fun specialVacationRevertDialogText(specialDays: Int, selectedYear: Int): String =
    "Möchtest du die Auszahlung des Sonderurlaubs für $selectedYear widerrufen? " +
        "Die $specialDays Tage stehen dir anschließend wieder im Kalender zur Verfügung."
