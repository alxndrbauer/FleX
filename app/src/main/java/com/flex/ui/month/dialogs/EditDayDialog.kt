package com.flex.ui.month.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.flex.domain.model.DayType
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.usecase.CheckTimeBlockOverlapUseCase
import com.flex.ui.components.formatTimeInput
import com.flex.ui.format.TimeFormatters
import com.flex.ui.month.TimeBlockInput
import com.flex.ui.month.calculateEditDayDialogState
import java.time.LocalTime

/**
 * Mutable holder for one block's editor state. Properties are snapshot-state so Compose
 * can observe fine-grained changes within each block.
 */
class MutableBlockState(
    startText: TextFieldValue,
    endText: TextFieldValue,
    durationHours: String,
    durationMinutes: String,
    location: WorkLocation
) {
    var startText by mutableStateOf(startText)
    var endText by mutableStateOf(endText)
    var durationHours by mutableStateOf(durationHours)
    var durationMinutes by mutableStateOf(durationMinutes)
    var location by mutableStateOf(location)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditDayDialog(
    workDay: WorkDay,
    dailyWorkMinutes: Int = 426,
    defaultStartTime: LocalTime = LocalTime.of(8, 0),
    isSpecialVacationBlocked: Boolean = false,
    availableOvertimeMinutes: Long = 0,
    hasDailyTarget: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (DayType, String?, List<TimeBlockInput>) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    var dayType by remember(workDay.id, workDay.date) { mutableStateOf(workDay.dayType) }
    var note by remember(workDay.id, workDay.date) { mutableStateOf(workDay.note ?: "") }

    val dialogState = calculateEditDayDialogState(
        workDay = workDay,
        dailyWorkMinutes = dailyWorkMinutes,
        defaultStartTime = defaultStartTime.format(TimeFormatters.TIME_HH_MM)
    )

    var selectedTab by remember(workDay.id, workDay.date) { mutableIntStateOf(dialogState.selectedTab) }

    val blocks = remember(workDay.id, workDay.date) {
        mutableStateListOf(*dialogState.blocks.map { b ->
            MutableBlockState(
                startText = TextFieldValue(b.startText),
                endText = TextFieldValue(b.endText),
                durationHours = b.durationHours,
                durationMinutes = b.durationMinutes,
                location = b.location
            )
        }.toTypedArray())
    }

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(workDay.date.format(TimeFormatters.DATE_D_MMMM_YYYY))
                if (onDelete != null) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onDelete()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Tag löschen",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(scrollState)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Day type
                Text("Tagestyp", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = dayType == DayType.WORK,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dayType = DayType.WORK
                        },
                        label = { Text("Arbeitstag") })
                    FilterChip(
                        selected = dayType == DayType.BUSINESS_TRIP,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dayType = DayType.BUSINESS_TRIP
                        },
                        label = { Text("Dienstgang / Dienstreise") })
                    FilterChip(
                        selected = dayType == DayType.VACATION,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dayType = DayType.VACATION
                        },
                        label = { Text("Urlaub") })
                    FilterChip(
                        selected = dayType == DayType.SPECIAL_VACATION,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dayType = DayType.SPECIAL_VACATION
                        },
                        enabled = !isSpecialVacationBlocked,
                        label = { Text("Sonderurlaub") })
                    FilterChip(
                        selected = dayType == DayType.FLEX_DAY,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dayType = DayType.FLEX_DAY
                        },
                        label = { Text("Gleittag") })
                    FilterChip(
                        selected = dayType == DayType.OVERTIME_DAY,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dayType = DayType.OVERTIME_DAY
                        },
                        enabled = (hasDailyTarget && availableOvertimeMinutes > 0) || dayType == DayType.OVERTIME_DAY,
                        label = { Text("Überstundentag") })
                    FilterChip(
                        selected = dayType == DayType.SATURDAY_BONUS,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dayType = DayType.SATURDAY_BONUS
                        },
                        label = { Text("Samstag+") })
                    FilterChip(
                        selected = dayType == DayType.SICK_DAY,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dayType = DayType.SICK_DAY
                        },
                        label = { Text("Krank") })
                }
                if (dayType != DayType.OVERTIME_DAY) {
                    when {
                        !hasDailyTarget -> Text(
                            text = "Überstundentag: an diesem Tag kein Tagessoll",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        availableOvertimeMinutes <= 0 -> Text(
                            text = "Überstundentag: kein Überstundenguthaben vorhanden",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                // Time entry — only for work day types
                if (dayType in listOf(DayType.WORK, DayType.SATURDAY_BONUS, DayType.BUSINESS_TRIP)) {
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0, onClick = { selectedTab = 0 },
                            text = { Text("Start / Ende") })
                        Tab(
                            selected = selectedTab == 1, onClick = { selectedTab = 1 },
                            text = { Text("Gesamtzeit") })
                    }

                    if (selectedTab == 0) {
                        val overlaps = remember(blocks.map { it.startText.text to it.endText.text }) {
                            val parsedBlocks = blocks.mapIndexedNotNull { index, b ->
                                try {
                                    val start = LocalTime.parse(b.startText.text, TimeFormatters.TIME_HH_MM)
                                    val end = LocalTime.parse(b.endText.text, TimeFormatters.TIME_HH_MM)
                                    TimeBlock(id = index.toLong(), startTime = start, endTime = end, location = b.location, isDuration = false)
                                } catch (_: Exception) { null }
                            }
                            CheckTimeBlockOverlapUseCase().findOverlaps(parsedBlocks)
                        }

                        if (overlaps.isNotEmpty()) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    val fmt = TimeFormatters.TIME_HH_MM
                                    val firstOverlap = overlaps.first()
                                    Text(
                                        text = "Achtung: Zeitblöcke überlappen sich (${firstOverlap.first.startTime.format(fmt)}–${firstOverlap.first.endTime?.format(fmt)} und ${firstOverlap.second.startTime.format(fmt)}–${firstOverlap.second.endTime?.format(fmt)})!",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    // Per-block editors
                    blocks.forEachIndexed { index, block ->
                        if (index > 0) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Block ${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (blocks.size > 1) {
                                IconButton(
                                    onClick = { blocks.removeAt(index) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Block löschen",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Location per block
                        if (dayType != DayType.BUSINESS_TRIP) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = block.location == WorkLocation.OFFICE,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        block.location = WorkLocation.OFFICE
                                    },
                                    label = { Text("Büro") }
                                )
                                FilterChip(
                                    selected = block.location == WorkLocation.HOME_OFFICE,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        block.location = WorkLocation.HOME_OFFICE
                                    },
                                    label = { Text("HO") }
                                )
                            }
                        }

                        // Time fields
                        if (selectedTab == 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = block.startText,
                                    onValueChange = { block.startText = formatTimeInput(it) },
                                    label = { Text("Start") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                OutlinedTextField(
                                    value = block.endText,
                                    onValueChange = { block.endText = formatTimeInput(it) },
                                    label = { Text("Ende") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = block.durationHours,
                                    onValueChange = { block.durationHours = it },
                                    label = { Text("Stunden") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                OutlinedTextField(
                                    value = block.durationMinutes,
                                    onValueChange = { block.durationMinutes = it },
                                    label = { Text("Minuten") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                        }
                    }

                    // Add block button
                    TextButton(
                        onClick = {
                            val lastLocation = if (dayType == DayType.BUSINESS_TRIP) WorkLocation.OFFICE else (blocks.lastOrNull()?.location ?: WorkLocation.HOME_OFFICE)
                            blocks.add(
                                MutableBlockState(
                                    startText = TextFieldValue(""),
                                    endText = TextFieldValue(""),
                                    durationHours = (dailyWorkMinutes / 60).toString(),
                                    durationMinutes = (dailyWorkMinutes % 60).toString(),
                                    location = lastLocation
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("Block hinzufügen")
                    }
                }

                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Notiz") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                val timeBlockInputs = if (dayType in listOf(DayType.WORK, DayType.SATURDAY_BONUS, DayType.BUSINESS_TRIP)) {
                    blocks.mapNotNull { block ->
                        val effectiveLocation = if (dayType == DayType.BUSINESS_TRIP) WorkLocation.OFFICE else block.location
                        if (selectedTab == 0) {
                            try {
                                val start = LocalTime.parse(
                                    block.startText.text,
                                    TimeFormatters.TIME_HH_MM
                                )
                                val end = LocalTime.parse(
                                    block.endText.text,
                                    TimeFormatters.TIME_HH_MM
                                )
                                TimeBlockInput(start, end, effectiveLocation, isDuration = false)
                            } catch (_: Exception) {
                                null
                            }
                        } else {
                            val h = block.durationHours.toIntOrNull() ?: 0
                            val m = block.durationMinutes.toIntOrNull() ?: 0
                            val total = h * 60 + m
                            if (total > 0) {
                                val start = defaultStartTime
                                TimeBlockInput(
                                    start,
                                    start.plusMinutes(total.toLong()),
                                    effectiveLocation,
                                    isDuration = true
                                )
                            } else null
                        }
                    }
                } else emptyList()
                onSave(dayType, note.ifBlank { null }, timeBlockInputs)
            }) {
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}
