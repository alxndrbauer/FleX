package com.flex.ui.settings.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flex.calendar.CalendarInfo
import com.flex.domain.model.FederalState
import java.time.LocalDate

private val CALENDAR_DAY_TYPES = listOf(
    "WORK" to "Arbeit",
    "VACATION" to "Urlaub",
    "SICK_DAY" to "Krank",
    "FLEX_DAY" to "Flextag",
    "SPECIAL_VACATION" to "Sonderurlaub",
    "OVERTIME_DAY" to "Überstunden-Tag",
    "SATURDAY_BONUS" to "Samstag-Bonus",
    "BUSINESS_TRIP" to "Dienstgang / Dienstreise"
)

private fun buildCalendarRanges(today: LocalDate): List<Pair<String, Pair<LocalDate, LocalDate>>> = listOf(
    "Aktueller Monat" to (today.withDayOfMonth(1) to today.withDayOfMonth(today.lengthOfMonth())),
    "Aktuelles Jahr" to (today.withDayOfYear(1) to today.withDayOfYear(today.lengthOfYear())),
    "Gesamter Zeitraum" to (LocalDate.of(today.year - 5, 1, 1) to LocalDate.of(today.year + 1, 12, 31))
)

@Composable
fun CalendarPickerDialog(
    availableCalendars: List<CalendarInfo>,
    selectedCalendarId: Long,
    onSelect: (CalendarInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        shape = RoundedCornerShape(24.dp),
        onDismissRequest = onDismiss,
        title = { Text("Kalender auswählen") },
        text = {
            if (availableCalendars.isEmpty()) {
                Text(
                    "Keine Kalender gefunden. Bitte stelle sicher, dass auf diesem Gerät ein Kalenderkonto eingerichtet ist.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn {
                    items(availableCalendars) { cal ->
                        val isSelected = cal.id == selectedCalendarId
                        ListItem(
                            headlineContent = {
                                Text(
                                    cal.displayName,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            supportingContent = { Text(cal.accountName) },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(color = Color(cal.color), shape = CircleShape)
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            CircleShape
                                        )
                                )
                            },
                            trailingContent = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Ausgewählt",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent
                            ),
                            modifier = Modifier
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onSelect(cal)
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Schließen") }
        }
    )
}

@Composable
fun CalendarFederalStateDialog(
    selectedState: FederalState,
    onSelect: (FederalState) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        shape = RoundedCornerShape(24.dp),
        onDismissRequest = onDismiss,
        title = { Text("Bundesland wählen") },
        text = {
            LazyColumn {
                items(FederalState.entries) { state ->
                    val isSelected = selectedState == state
                    ListItem(
                        headlineContent = {
                            Text(
                                state.displayName,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        trailingContent = {
                            RadioButton(selected = isSelected, onClick = null)
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent
                        ),
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onSelect(state)
                            }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
fun SyncRangeDialog(
    today: LocalDate = LocalDate.of(2026, 1, 1),
    onConfirm: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val ranges = remember(today) { buildCalendarRanges(today) }
    var selectedRangeIndex by remember(today) { mutableStateOf(1) }

    AlertDialog(
        shape = RoundedCornerShape(24.dp),
        onDismissRequest = onDismiss,
        title = { Text("Kalender-Synchronisation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Synchronisations-Zeitraum",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                ranges.forEachIndexed { i, (label, _) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedRangeIndex = i
                            }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedRangeIndex == i, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                val (start, end) = ranges[selectedRangeIndex].second
                onConfirm(start, end)
            }) { Text("Jetzt synchronisieren") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
fun IcsExportDialog(
    initialTypes: String,
    initialOffice: Boolean,
    initialHomeOffice: Boolean,
    today: LocalDate = LocalDate.of(2026, 1, 1),
    onConfirm: (start: LocalDate, end: LocalDate, types: String, office: Boolean, homeOffice: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val ranges = remember(today) { buildCalendarRanges(today) }
    var selectedRangeIndex by remember(today) { mutableStateOf(1) }
    var icsExportTypes by remember(initialTypes) {
        mutableStateOf(parseCalendarSyncTypes(initialTypes))
    }
    var icsExportOffice by remember(initialOffice) { mutableStateOf(initialOffice) }
    var icsExportHomeOffice by remember(initialHomeOffice) { mutableStateOf(initialHomeOffice) }

    AlertDialog(
        shape = RoundedCornerShape(24.dp),
        onDismissRequest = onDismiss,
        title = { Text("ICS-Kalender exportieren") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    Text(
                        "Zeitraum",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                items(ranges.size) { i ->
                    val (label, _) = ranges[i]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedRangeIndex = i
                            }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedRangeIndex == i, onClick = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        "Eintragstypen",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                items(CALENDAR_DAY_TYPES.size) { i ->
                    val (key, label) = CALENDAR_DAY_TYPES[i]
                    val checked = key in icsExportTypes
                    CheckboxDialogRow(
                        label = label,
                        checked = checked,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            icsExportTypes = if (checked) icsExportTypes - key else icsExportTypes + key
                        }
                    )
                }
                if ("WORK" in icsExportTypes) {
                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            "Arbeitsort (bei Arbeitstagen)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    item {
                        CheckboxDialogRow(
                            label = "Büro",
                            checked = icsExportOffice,
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                icsExportOffice = !icsExportOffice
                            }
                        )
                    }
                    item {
                        CheckboxDialogRow(
                            label = "Homeoffice",
                            checked = icsExportHomeOffice,
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                icsExportHomeOffice = !icsExportHomeOffice
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                val (start, end) = ranges[selectedRangeIndex].second
                onConfirm(
                    start,
                    end,
                    icsExportTypes.joinToString(","),
                    icsExportOffice,
                    icsExportHomeOffice
                )
            }) { Text("Exportieren") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
fun CalendarTypesDialog(
    initialTypes: String,
    initialOffice: Boolean,
    initialHomeOffice: Boolean,
    onConfirm: (types: String, office: Boolean, homeOffice: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val enabledTypes = remember(initialTypes) {
        parseCalendarSyncTypes(initialTypes)
    }
    var syncOffice by remember(initialOffice) { mutableStateOf(initialOffice) }
    var syncHomeOffice by remember(initialHomeOffice) { mutableStateOf(initialHomeOffice) }
    var currentTypes by remember(initialTypes) { mutableStateOf(enabledTypes) }

    AlertDialog(
        shape = RoundedCornerShape(24.dp),
        onDismissRequest = onDismiss,
        title = { Text("Synchronisierte Typen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                CALENDAR_DAY_TYPES.forEach { (key, label) ->
                    val checked = key in currentTypes
                    CheckboxDialogRow(
                        label = label,
                        checked = checked,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentTypes = if (checked) currentTypes - key else currentTypes + key
                        }
                    )
                }
                if ("WORK" in currentTypes) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        "Arbeitsort (bei Arbeit)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    CheckboxDialogRow(
                        label = "Büro",
                        checked = syncOffice,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            syncOffice = !syncOffice
                        }
                    )
                    CheckboxDialogRow(
                        label = "Homeoffice",
                        checked = syncHomeOffice,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            syncHomeOffice = !syncHomeOffice
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onConfirm(currentTypes.joinToString(","), syncOffice, syncHomeOffice)
            }) { Text("Speichern") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
private fun CheckboxDialogRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

internal fun formatSyncTypesSummary(syncTypesString: String): String {
    val labels = mapOf(
        "WORK" to "Arbeit",
        "VACATION" to "Urlaub",
        "SICK_DAY" to "Krank",
        "FLEX_DAY" to "Flextag",
        "SPECIAL_VACATION" to "Sonderurlaub",
        "OVERTIME_DAY" to "Überstunden",
        "SATURDAY_BONUS" to "Samstag",
        "BUSINESS_TRIP" to "Dienstreise"
    )
    val list = syncTypesString.split(",").mapNotNull { labels[it.trim()] }
    return if (list.isEmpty()) "Keine Typen ausgewählt" else list.joinToString(", ")
}

internal fun parseCalendarSyncTypes(raw: String): Set<String> =
    raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
