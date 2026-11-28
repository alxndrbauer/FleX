package com.flex.ui.settings.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun VacationDialog(
    annual: Int,
    carryOver: Int,
    special: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int) -> Unit
) {
    var annualText by remember(annual) { mutableStateOf(annual.toString()) }
    var carryOverText by remember(carryOver) { mutableStateOf(carryOver.toString()) }
    var specialText by remember(special) { mutableStateOf(special.toString()) }
    val haptic = LocalHapticFeedback.current

    val parsedAnnual = annualText.toIntOrNull() ?: 0
    val parsedCarryOver = carryOverText.toIntOrNull() ?: 0
    val parsedSpecial = specialText.toIntOrNull() ?: 0
    val totalDays = (parsedAnnual + parsedCarryOver + parsedSpecial).coerceAtLeast(0)

    val isAnnualValid = annualText.isNotBlank() && (annualText.toIntOrNull() != null) && (annualText.toIntOrNull() ?: -1) in 0..365
    val isCarryOverValid = carryOverText.isNotBlank() && (carryOverText.toIntOrNull() != null) && (carryOverText.toIntOrNull() ?: -1) in 0..365
    val isSpecialValid = specialText.isNotBlank() && (specialText.toIntOrNull() != null) && (specialText.toIntOrNull() ?: -1) in 0..365
    val isValid = isAnnualValid && isCarryOverValid && isSpecialValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.BeachAccess,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Urlaubsanspruch",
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
                // Summen-Vorschau
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Gesamter Anspruch",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$parsedAnnual reg. + $parsedCarryOver Vorjahr + $parsedSpecial Sonder",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$totalDays Tage",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Jahresurlaub
                OutlinedTextField(
                    value = annualText,
                    onValueChange = { annualText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Jahresurlaub") },
                    supportingText = { Text("Regulärer Urlaubsanspruch lt. Arbeitsvertrag") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = !isAnnualValid,
                    trailingIcon = {
                        Row(
                            modifier = Modifier.padding(end = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DialogStepperButton(
                                icon = Icons.Default.Remove,
                                contentDescription = "Urlaubstag abziehen",
                                enabled = parsedAnnual > 0,
                                onClick = {
                                    annualText = (parsedAnnual - 1).coerceAtLeast(0).toString()
                                }
                            )
                            DialogStepperButton(
                                icon = Icons.Default.Add,
                                contentDescription = "Urlaubstag hinzufügen",
                                enabled = parsedAnnual < 365,
                                onClick = {
                                    annualText = (parsedAnnual + 1).toString()
                                }
                            )
                        }
                    }
                )

                // Resturlaub Vorjahr
                OutlinedTextField(
                    value = carryOverText,
                    onValueChange = { carryOverText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Resturlaub Vorjahr") },
                    supportingText = { Text("Übertrag aus dem vergangenen Jahr") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = !isCarryOverValid,
                    trailingIcon = {
                        Row(
                            modifier = Modifier.padding(end = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DialogStepperButton(
                                icon = Icons.Default.Remove,
                                contentDescription = "Übertragstag abziehen",
                                enabled = parsedCarryOver > 0,
                                onClick = {
                                    carryOverText = (parsedCarryOver - 1).coerceAtLeast(0).toString()
                                }
                            )
                            DialogStepperButton(
                                icon = Icons.Default.Add,
                                contentDescription = "Übertragstag hinzufügen",
                                enabled = parsedCarryOver < 365,
                                onClick = {
                                    carryOverText = (parsedCarryOver + 1).toString()
                                }
                            )
                        }
                    }
                )

                // Sonderurlaub
                OutlinedTextField(
                    value = specialText,
                    onValueChange = { specialText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Sonderurlaub") },
                    supportingText = { Text("Z. B. Umzug/Jubiläum (verfällt am 31. Okt.)") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = !isSpecialValid,
                    trailingIcon = {
                        Row(
                            modifier = Modifier.padding(end = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DialogStepperButton(
                                icon = Icons.Default.Remove,
                                contentDescription = "Sondertag abziehen",
                                enabled = parsedSpecial > 0,
                                onClick = {
                                    specialText = (parsedSpecial - 1).coerceAtLeast(0).toString()
                                }
                            )
                            DialogStepperButton(
                                icon = Icons.Default.Add,
                                contentDescription = "Sondertag hinzufügen",
                                enabled = parsedSpecial < 365,
                                onClick = {
                                    specialText = (parsedSpecial + 1).toString()
                                }
                            )
                        }
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSave(parsedAnnual, parsedCarryOver, parsedSpecial)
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
