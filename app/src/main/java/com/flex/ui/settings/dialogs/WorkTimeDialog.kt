package com.flex.ui.settings.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun WorkTimeDialog(
    title: String,
    initialHours: Int,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    var hours by remember { mutableStateOf(initialHours.toString()) }
    var minutes by remember { mutableStateOf(initialMinutes.toString()) }
    val haptic = LocalHapticFeedback.current

    val parsedHours = hours.toIntOrNull() ?: 0
    val parsedMinutes = minutes.toIntOrNull() ?: 0
    val totalMinutes = (parsedHours * 60 + parsedMinutes).coerceAtLeast(0)

    val isHoursValid = hours.isNotBlank() && (hours.toIntOrNull() != null) && (hours.toIntOrNull() ?: -1) in 0..744
    val isMinutesValid = minutes.isNotBlank() && (minutes.toIntOrNull() != null) && (minutes.toIntOrNull() ?: -1) in 0..59
    val isValid = isHoursValid && isMinutesValid

    fun adjustMinutes(delta: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val cur = ((hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)) + delta
        val safe = cur.coerceAtLeast(0)
        hours = (safe / 60).toString()
        minutes = (safe % 60).toString()
    }

    val quickOptions = if (initialHours >= 20) {
        listOf(-60 to "-1h", -15 to "-15m", 15 to "+15m", 60 to "+1h")
    } else {
        listOf(-30 to "-30m", -15 to "-15m", 15 to "+15m", 30 to "+30m")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Total duration banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gesamtdauer:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val displayH = totalMinutes / 60
                        val displayM = totalMinutes % 60
                        Text(
                            text = "${displayH}h ${displayM.toString().padStart(2, '0')}min",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Hours and Minutes input with stepper buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    OutlinedTextField(
                        value = hours,
                        onValueChange = { hours = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Std.") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = !isHoursValid,
                        supportingText = if (!isHoursValid) {
                            { Text("0–744 Std.") }
                        } else null,
                        trailingIcon = {
                            Row(
                                modifier = Modifier.padding(end = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DialogStepperButton(
                                    icon = Icons.Default.Remove,
                                    contentDescription = "Stunde abziehen",
                                    enabled = parsedHours > 0,
                                    onClick = {
                                        hours = (parsedHours - 1).coerceAtLeast(0).toString()
                                    }
                                )
                                DialogStepperButton(
                                    icon = Icons.Default.Add,
                                    contentDescription = "Stunde hinzufügen",
                                    enabled = parsedHours < 744,
                                    onClick = {
                                        hours = (parsedHours + 1).toString()
                                    }
                                )
                            }
                        }
                    )
                    OutlinedTextField(
                        value = minutes,
                        onValueChange = { minutes = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Min.") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = !isMinutesValid,
                        supportingText = if (!isMinutesValid) {
                            { Text("0–59 Min.") }
                        } else null,
                        trailingIcon = {
                            Row(
                                modifier = Modifier.padding(end = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DialogStepperButton(
                                    icon = Icons.Default.Remove,
                                    contentDescription = "15 Minuten abziehen",
                                    enabled = parsedMinutes >= 15 || parsedHours > 0,
                                    onClick = {
                                        adjustMinutes(-15)
                                    }
                                )
                                DialogStepperButton(
                                    icon = Icons.Default.Add,
                                    contentDescription = "15 Minuten hinzufügen",
                                    enabled = totalMinutes < 744 * 60,
                                    onClick = {
                                        adjustMinutes(15)
                                    }
                                )
                            }
                        }
                    )
                }

                // Quick delta chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Schnellanpassung",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickOptions.forEach { (delta, label) ->
                            val canApply = totalMinutes + delta >= 0
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (canApply) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = canApply) { adjustMinutes(delta) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (canApply) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSave(parsedHours, parsedMinutes)
                }
            ) {
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismiss()
                }
            ) {
                Text("Abbrechen")
            }
        }
    )
}
