package com.flex.ui.settings.dialogs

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
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flex.domain.model.QuotaRule
import com.flex.ui.format.TimeFormatters
import java.time.YearMonth

@Composable
fun QuotaRuleDialog(
    initialRule: QuotaRule? = null,
    currentYearMonth: YearMonth = YearMonth.of(2026, 1),
    onDismiss: () -> Unit,
    onConfirm: (QuotaRule) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val initialYm = initialRule?.validFrom ?: currentYearMonth
    var yearText by remember(initialRule, currentYearMonth) { mutableStateOf(initialYm.year.toString()) }
    var monthText by remember(initialRule, currentYearMonth) { mutableStateOf(initialYm.monthValue.toString()) }
    var percentText by remember(initialRule, currentYearMonth) {
        mutableStateOf(initialRule?.officeQuotaPercent?.toString() ?: "50")
    }
    var daysText by remember(initialRule, currentYearMonth) {
        mutableStateOf(initialRule?.officeQuotaMinDays?.toString() ?: "8")
    }

    val parsedMonth = monthText.toIntOrNull()
    val parsedYear = yearText.toIntOrNull()
    val parsedPercent = percentText.toIntOrNull()
    val parsedDays = daysText.toIntOrNull()

    val isDateValid = parsedMonth != null && parsedMonth in 1..12 && parsedYear != null && parsedYear in 2000..2100
    val isFormValid = isDateValid && parsedPercent != null && parsedPercent in 0..100 && parsedDays != null && parsedDays in 0..31

    val previewDateText = remember(parsedMonth, parsedYear) {
        if (isDateValid) {
            try {
                YearMonth.of(parsedYear, parsedMonth).format(TimeFormatters.MONTH_YEAR_DE)
            } catch (_: Exception) { null }
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PieChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (initialRule != null) "Quoten-Regel bearbeiten" else "Quoten-Regel hinzufügen",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section: Gültig ab
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Gültig ab (Monat & Jahr)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Month & Year quick presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SuggestionChip(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                monthText = currentYearMonth.monthValue.toString()
                                yearText = currentYearMonth.year.toString()
                            },
                            label = { Text("Aktueller Monat") },
                            modifier = Modifier.weight(1f)
                        )
                        val nextMonth = currentYearMonth.plusMonths(1)
                        SuggestionChip(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                monthText = nextMonth.monthValue.toString()
                                yearText = nextMonth.year.toString()
                            },
                            label = { Text("Nächster Monat") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = monthText,
                            onValueChange = { monthText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Monat (1–12)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = monthText.isNotEmpty() && (parsedMonth == null || parsedMonth < 1 || parsedMonth > 12)
                        )
                        OutlinedTextField(
                            value = yearText,
                            onValueChange = { yearText = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Jahr") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = yearText.length == 4 && (parsedYear == null || parsedYear < 2000 || parsedYear > 2100)
                        )
                    }

                    if (previewDateText != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Gültig ab $previewDateText",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Section: Büro-Quote (%)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Büro-Quote",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Percentage preset chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(30, 40, 50, 60, 70).forEach { preset ->
                            val isSelected = parsedPercent == preset
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    percentText = preset.toString()
                                },
                                label = {
                                    Text(
                                        text = "$preset%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Percentage Stepper
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val current = percentText.toIntOrNull() ?: 50
                                percentText = (current - 5).coerceAtLeast(0).toString()
                            },
                            enabled = (percentText.toIntOrNull() ?: 50) > 0,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Quote um 5% verringern")
                        }

                        OutlinedTextField(
                            value = percentText,
                            onValueChange = { percentText = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Prozent (%)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                            isError = percentText.isNotEmpty() && (parsedPercent == null || parsedPercent < 0 || parsedPercent > 100)
                        )

                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val current = percentText.toIntOrNull() ?: 50
                                percentText = (current + 5).coerceAtMost(100).toString()
                            },
                            enabled = (percentText.toIntOrNull() ?: 50) < 100,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Quote um 5% erhöhen")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Section: Mindest-Tage
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Mindest-Bürotage",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Min days Stepper
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val current = daysText.toIntOrNull() ?: 8
                                daysText = (current - 1).coerceAtLeast(0).toString()
                            },
                            enabled = (daysText.toIntOrNull() ?: 8) > 0,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Mindesttage um 1 verringern")
                        }

                        OutlinedTextField(
                            value = daysText,
                            onValueChange = { daysText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Min. Tage") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                            isError = daysText.isNotEmpty() && (parsedDays == null || parsedDays < 0 || parsedDays > 31)
                        )

                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val current = daysText.toIntOrNull() ?: 8
                                daysText = (current + 1).coerceAtMost(31).toString()
                            },
                            enabled = (daysText.toIntOrNull() ?: 8) < 31,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Mindesttage um 1 erhöhen")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val y = parsedYear ?: return@Button
                    val m = parsedMonth ?: return@Button
                    val p = parsedPercent ?: return@Button
                    val d = parsedDays ?: return@Button

                    val validYm = try {
                        YearMonth.of(y, m)
                    } catch (_: Exception) {
                        return@Button
                    }

                    onConfirm(
                        QuotaRule(
                            id = initialRule?.id ?: 0L,
                            validFrom = validYm,
                            officeQuotaPercent = p,
                            officeQuotaMinDays = d
                        )
                    )
                },
                enabled = isFormValid
            ) {
                Text(if (initialRule != null) "Speichern" else "Hinzufügen")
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
