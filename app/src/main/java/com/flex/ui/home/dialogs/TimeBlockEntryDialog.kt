package com.flex.ui.home.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkLocation
import com.flex.domain.usecase.CheckTimeBlockOverlapUseCase
import com.flex.ui.components.formatTimeInput
import com.flex.ui.format.TimeFormatters
import java.time.Duration
import java.time.LocalTime

private fun parseTimeOrNull(text: String): LocalTime? = try {
    LocalTime.parse(text, TimeFormatters.TIME_HH_MM)
} catch (_: Exception) {
    null
}

@Composable
private fun rememberOverlappingBlock(
    startText: String,
    endText: String,
    existingBlocks: List<TimeBlock>,
    excludeBlockId: Long? = null,
    allowBlankEnd: Boolean = false
): TimeBlock? = remember(startText, endText, existingBlocks, excludeBlockId, allowBlankEnd) {
    val start = parseTimeOrNull(startText) ?: return@remember null
    val end = if (allowBlankEnd && endText.isBlank()) null else parseTimeOrNull(endText) ?: return@remember null
    CheckTimeBlockOverlapUseCase().findOverlap(start, end, existingBlocks, excludeBlockId = excludeBlockId)
}

@Composable
private fun TimeTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(formatTimeInput(it)) },
        label = { Text(label) },
        modifier = modifier,
        singleLine = true,
        placeholder = placeholder?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
private fun WorkLocationSelector(
    selectedLocation: WorkLocation,
    onLocationSelected: (WorkLocation) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Text("Arbeitsort", style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selectedLocation == WorkLocation.OFFICE,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onLocationSelected(WorkLocation.OFFICE)
            },
            label = { Text("Büro") }
        )
        FilterChip(
            selected = selectedLocation == WorkLocation.HOME_OFFICE,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onLocationSelected(WorkLocation.HOME_OFFICE)
            },
            label = { Text("Home-Office") }
        )
    }
}

@Composable
private fun OverlapWarningBanner(overlappingBlock: TimeBlock) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = "⚠ Überlappt mit bestehendem Zeitblock (${overlappingBlock.startTime.format(TimeFormatters.TIME_HH_MM)} – ${overlappingBlock.endTime?.format(TimeFormatters.TIME_HH_MM) ?: "laufend"})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun DurationPreviewLabel(startText: String, endText: String) {
    val start = parseTimeOrNull(startText) ?: return
    val end = parseTimeOrNull(endText) ?: return
    val minutes = Duration.between(start, end).toMinutes()
    if (minutes <= 0) return
    val hours = minutes / 60
    val mins = minutes % 60
    val formatted = if (hours > 0) "${hours}h ${mins}m" else "${mins}min"
    Text(
        text = "Dauer: $formatted",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun ManualTimeEntryDialog(
    dailyWorkMinutes: Int = 426,
    selectedLocation: WorkLocation = WorkLocation.OFFICE,
    defaultStartTime: LocalTime = LocalTime.of(8, 0),
    existingBlocks: List<TimeBlock> = emptyList(),
    isBusinessTrip: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmStartEnd: (LocalTime, LocalTime, WorkLocation) -> Unit,
    onConfirmDuration: (Int, WorkLocation) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val defaultEnd = defaultStartTime.plusMinutes(dailyWorkMinutes.toLong())
    var startText by remember { mutableStateOf(TextFieldValue(defaultStartTime.format(TimeFormatters.TIME_HH_MM))) }
    var endText by remember { mutableStateOf(TextFieldValue(defaultEnd.format(TimeFormatters.TIME_HH_MM))) }
    var durationHours by remember { mutableStateOf((dailyWorkMinutes / 60).toString()) }
    var durationMinutes by remember { mutableStateOf((dailyWorkMinutes % 60).toString()) }
    var dialogLocation by remember { mutableStateOf(if (isBusinessTrip) WorkLocation.OFFICE else selectedLocation) }

    val overlappingBlock = rememberOverlappingBlock(
        startText = startText.text,
        endText = endText.text,
        existingBlocks = existingBlocks
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Zeit erfassen") },
        text = {
            Column {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Start / Ende") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Gesamtzeit") }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                if (!isBusinessTrip) {
                    WorkLocationSelector(
                        selectedLocation = dialogLocation,
                        onLocationSelected = { dialogLocation = it }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (selectedTab == 0) {
                    TimeTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = "Startzeit (HH:mm)",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TimeTextField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = "Endzeit (HH:mm)",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    DurationPreviewLabel(startText = startText.text, endText = endText.text)
                    if (overlappingBlock != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OverlapWarningBanner(overlappingBlock = overlappingBlock)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationHours,
                            onValueChange = { durationHours = it },
                            label = { Text("Stunden") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = durationMinutes,
                            onValueChange = { durationMinutes = it },
                            label = { Text("Minuten") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (selectedTab == 0) {
                    val start = parseTimeOrNull(startText.text) ?: return@TextButton
                    val end = parseTimeOrNull(endText.text) ?: return@TextButton
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onConfirmStartEnd(start, end, dialogLocation)
                } else {
                    val h = durationHours.toIntOrNull() ?: 0
                    val m = durationMinutes.toIntOrNull() ?: 0
                    val total = h * 60 + m
                    if (total > 0) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onConfirmDuration(total, dialogLocation)
                    }
                }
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

@Composable
fun EditTimeBlockDialog(
    block: TimeBlock,
    existingBlocks: List<TimeBlock> = emptyList(),
    isBusinessTrip: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (startTime: LocalTime, endTime: LocalTime?, location: WorkLocation, isDuration: Boolean) -> Unit,
    onDelete: () -> Unit,
    onBook: ((startTime: LocalTime, endTime: LocalTime?, location: WorkLocation, isDuration: Boolean) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val fmt = TimeFormatters.TIME_HH_MM
    var startText by remember { mutableStateOf(TextFieldValue(block.startTime.format(fmt))) }
    var endText by remember { mutableStateOf(TextFieldValue(block.endTime?.format(fmt) ?: "")) }
    var dialogLocation by remember { mutableStateOf(if (isBusinessTrip) WorkLocation.OFFICE else block.location) }
    var isDuration by remember { mutableStateOf(block.isDuration) }
    var hasSwitchedFromDuration by remember { mutableStateOf(false) }

    val overlappingBlock = rememberOverlappingBlock(
        startText = startText.text,
        endText = endText.text,
        existingBlocks = existingBlocks,
        excludeBlockId = block.id,
        allowBlankEnd = true
    )

    val parseEditTimes = {
        val start = parseTimeOrNull(startText.text)
        val end = if (endText.text.isBlank()) null else parseTimeOrNull(endText.text)
        if (start != null && (endText.text.isBlank() || end != null)) start to end else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Zeitblock bearbeiten")
                if (isDuration) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.wrapContentSize()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Gesamtzeit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isBusinessTrip) {
                    WorkLocationSelector(
                        selectedLocation = dialogLocation,
                        onLocationSelected = { dialogLocation = it }
                    )
                }

                Text("Erfassungstyp", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isDuration,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isDuration) hasSwitchedFromDuration = true
                            isDuration = false
                        },
                        label = { Text("Start / Ende") }
                    )
                    FilterChip(
                        selected = isDuration,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isDuration = true
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Gesamtzeit") }
                    )
                }

                if (!isDuration && (block.isDuration || hasSwitchedFromDuration)) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Hinweis: Beim Wechsel zu Start/Ende wird die gesetzliche Pause abgezogen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = "Start (HH:mm)",
                        modifier = Modifier.weight(1f)
                    )
                    TimeTextField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = "Ende (HH:mm)",
                        modifier = Modifier.weight(1f),
                        placeholder = "laufend"
                    )
                }

                DurationPreviewLabel(startText = startText.text, endText = endText.text)

                if (overlappingBlock != null) {
                    OverlapWarningBanner(overlappingBlock = overlappingBlock)
                }
            }
        },
        confirmButton = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (onBook != null) {
                    HorizontalDivider()
                    TextButton(
                        onClick = {
                            val (start, end) = parseEditTimes() ?: return@TextButton
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onBook(start, end, dialogLocation, isDuration)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Buchen")
                    }
                    HorizontalDivider()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDelete()
                    }) {
                        Text("Löschen", color = MaterialTheme.colorScheme.error)
                    }
                    Row {
                        TextButton(onClick = onDismiss) {
                            Text("Abbrechen")
                        }
                        TextButton(onClick = {
                            val (start, end) = parseEditTimes() ?: return@TextButton
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onSave(start, end, dialogLocation, isDuration)
                        }) {
                            Text("Speichern")
                        }
                    }
                }
            }
        },
        dismissButton = {}
    )
}
