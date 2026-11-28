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

private const val DEFAULT_MAX_HOURS = 744
private const val HOURS_PER_DAY = 24
private const val MINUTES_PER_HOUR = 60
private const val MAX_MINUTE_FIELD = 59
private const val STEP_MINUTES = 15

@Composable
fun WorkTimeDialog(
    title: String,
    initialHours: Int,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit,
    maxHours: Int = DEFAULT_MAX_HOURS
) {
    var hours by remember(initialHours) { mutableStateOf(initialHours.toString()) }
    var minutes by remember(initialMinutes) { mutableStateOf(initialMinutes.toString()) }
    val haptic = LocalHapticFeedback.current

    val maxMinutes = maxHours * MINUTES_PER_HOUR
    val parsedHours = hours.toIntOrNull() ?: 0
    val parsedMinutes = minutes.toIntOrNull() ?: 0
    val totalMinutes = (parsedHours * MINUTES_PER_HOUR + parsedMinutes).coerceAtLeast(0)

    val rawHours = hours.toIntOrNull()
    val rawMinutes = minutes.toIntOrNull()
    val isHoursValid = hours.isNotBlank() && rawHours != null && rawHours in 0..maxHours
    val isMinutesValid = minutes.isNotBlank() && rawMinutes != null && rawMinutes in 0..MAX_MINUTE_FIELD &&
        (rawHours == null || rawHours * MINUTES_PER_HOUR + rawMinutes <= maxMinutes)
    val isValid = isValidWorkTime(hours, minutes, maxHours)

    fun adjustMinutes(delta: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val cur = (hours.toIntOrNull() ?: 0) * MINUTES_PER_HOUR + (minutes.toIntOrNull() ?: 0)
        val safe = clampWorkTimeMinutes(cur + delta, maxHours)
        hours = (safe / MINUTES_PER_HOUR).toString()
        minutes = (safe % MINUTES_PER_HOUR).toString()
    }

    val quickOptions = if (maxHours > HOURS_PER_DAY) {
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
                            { Text("0–$maxHours Std.") }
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
                                    enabled = parsedHours > 0 &&
                                        ((parsedHours - 1) * MINUTES_PER_HOUR + parsedMinutes) >= 1,
                                    onClick = {
                                        hours = (parsedHours - 1).coerceAtLeast(0).toString()
                                    }
                                )
                                DialogStepperButton(
                                    icon = Icons.Default.Add,
                                    contentDescription = "Stunde hinzufügen",
                                    enabled = parsedHours < maxHours,
                                    onClick = {
                                        val nextHours = parsedHours + 1
                                        if (nextHours * MINUTES_PER_HOUR + parsedMinutes > maxMinutes) {
                                            hours = maxHours.toString()
                                            minutes = "0"
                                        } else {
                                            hours = nextHours.toString()
                                        }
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
                                    enabled = totalMinutes > 1,
                                    onClick = {
                                        adjustMinutes(-STEP_MINUTES)
                                    }
                                )
                                DialogStepperButton(
                                    icon = Icons.Default.Add,
                                    contentDescription = "15 Minuten hinzufügen",
                                    enabled = totalMinutes < maxMinutes,
                                    onClick = {
                                        adjustMinutes(STEP_MINUTES)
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
                            val canApply = (totalMinutes + delta) in 1..maxMinutes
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

internal fun isValidWorkTime(
    hoursText: String,
    minutesText: String,
    maxHours: Int = DEFAULT_MAX_HOURS
): Boolean {
    val h = hoursText.toIntOrNull()?.takeIf { it in 0..maxHours }
    val m = minutesText.toIntOrNull()?.takeIf { it in 0..MAX_MINUTE_FIELD }
    val total = if (h != null && m != null) h * MINUTES_PER_HOUR + m else 0
    return total in 1..(maxHours * MINUTES_PER_HOUR)
}

internal fun clampWorkTimeMinutes(
    totalMinutes: Int,
    maxHours: Int = DEFAULT_MAX_HOURS
): Int = totalMinutes.coerceIn(1, maxHours * MINUTES_PER_HOUR)
