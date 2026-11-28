package com.flex.ui.settings.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun BalanceDialog(
    title: String,
    initialSign: String,
    initialHours: Int,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int) -> Unit,
    icon: ImageVector = Icons.Default.SwapHoriz
) {
    var sign by remember(initialSign) { mutableStateOf(initialSign) }
    var hours by remember(initialHours) { mutableStateOf(initialHours.toString()) }
    var minutes by remember(initialMinutes) { mutableStateOf(initialMinutes.toString()) }
    val haptic = LocalHapticFeedback.current

    val parsedHours = hours.toIntOrNull() ?: 0
    val parsedMinutes = minutes.toIntOrNull() ?: 0

    val isHoursValid = hours.isNotBlank() && (hours.toIntOrNull() != null) && (hours.toIntOrNull() ?: -1) in 0..999
    val isMinutesValid = minutes.isNotBlank() && (minutes.toIntOrNull() != null) && (minutes.toIntOrNull() ?: -1) in 0..59
    val isValid = isHoursValid && isMinutesValid

    val isPlus = sign == "+"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isPlus) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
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
                // Live preview badge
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
                            text = "Saldo-Vorschau:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$sign${parsedHours}h ${parsedMinutes.toString().padStart(2, '0')}min",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isPlus) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                        )
                    }
                }

                // Vorzeichen Toggle: + / -
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Plus Button
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPlus) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (isPlus) BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                sign = "+"
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = if (isPlus) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Plus (+)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isPlus) FontWeight.Bold else FontWeight.Medium,
                                color = if (isPlus) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Minus Button
                    val isMinus = sign == "-"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isMinus) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (isMinus) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                sign = "-"
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = null,
                                tint = if (isMinus) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Minus (−)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isMinus) FontWeight.Bold else FontWeight.Medium,
                                color = if (isMinus) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Hours and Minutes fields with Steppers
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    OutlinedTextField(
                        value = hours,
                        onValueChange = { hours = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Stunden") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = !isHoursValid,
                        supportingText = if (!isHoursValid) {
                            { Text("0–999 Std.") }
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
                                    enabled = parsedHours < 999,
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
                        label = { Text("Minuten") },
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
                                        val total = (parsedHours * 60 + parsedMinutes) - 15
                                        val safe = total.coerceAtLeast(0)
                                        hours = (safe / 60).toString()
                                        minutes = (safe % 60).toString()
                                    }
                                )
                                DialogStepperButton(
                                    icon = Icons.Default.Add,
                                    contentDescription = "15 Minuten hinzufügen",
                                    enabled = (parsedHours * 60 + parsedMinutes) < 999 * 60,
                                    onClick = {
                                        val total = (parsedHours * 60 + parsedMinutes) + 15
                                        hours = (total / 60).toString()
                                        minutes = (total % 60).toString()
                                    }
                                )
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSave(sign, parsedHours, parsedMinutes)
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
