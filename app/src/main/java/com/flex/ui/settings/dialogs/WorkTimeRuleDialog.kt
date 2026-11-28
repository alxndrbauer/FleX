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
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.flex.domain.model.DEFAULT_WORK_DAYS
import com.flex.domain.model.WorkTimeRule
import com.flex.ui.format.TimeFormatters
import java.time.DayOfWeek
import java.time.YearMonth

private const val RULE_MINUTES_PER_HOUR = 60
private const val RULE_MAX_DAILY_HOURS = 24
private const val RULE_MAX_MONTHLY_HOURS = 744
private const val RULE_MAX_MINUTE_FIELD = 59

private val WEEKDAY_OPTIONS = listOf(
    DayOfWeek.MONDAY to "Montag",
    DayOfWeek.TUESDAY to "Dienstag",
    DayOfWeek.WEDNESDAY to "Mittwoch",
    DayOfWeek.THURSDAY to "Donnerstag",
    DayOfWeek.FRIDAY to "Freitag"
)

@Composable
fun WorkTimeRuleDialog(
    initialRule: WorkTimeRule? = null,
    currentYearMonth: YearMonth = YearMonth.of(2026, 1),
    onDismiss: () -> Unit,
    onConfirm: (WorkTimeRule) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val initialYm = initialRule?.validFrom ?: currentYearMonth
    var monthText by remember(initialRule, currentYearMonth) { mutableStateOf(initialYm.monthValue.toString()) }
    var yearText by remember(initialRule, currentYearMonth) { mutableStateOf(initialYm.year.toString()) }

    val initDailyH = initialRule?.let { it.dailyWorkMinutes / RULE_MINUTES_PER_HOUR } ?: 7
    val initDailyM = initialRule?.let { it.dailyWorkMinutes % RULE_MINUTES_PER_HOUR } ?: 48
    var dailyHoursText by remember(initialRule, currentYearMonth) { mutableStateOf(initDailyH.toString()) }
    var dailyMinutesText by remember(initialRule, currentYearMonth) { mutableStateOf(initDailyM.toString()) }

    val initMonthlyH = initialRule?.let { it.monthlyWorkMinutes / RULE_MINUTES_PER_HOUR } ?: 160
    val initMonthlyM = initialRule?.let { it.monthlyWorkMinutes % RULE_MINUTES_PER_HOUR } ?: 0
    var monthlyHoursText by remember(initialRule, currentYearMonth) { mutableStateOf(initMonthlyH.toString()) }
    var monthlyMinutesText by remember(initialRule, currentYearMonth) { mutableStateOf(initMonthlyM.toString()) }

    var selectedDays by remember(initialRule, currentYearMonth) {
        mutableStateOf(initialRule?.workDays ?: DEFAULT_WORK_DAYS)
    }

    val parsedMonth = monthText.toIntOrNull()
    val parsedYear = yearText.toIntOrNull()
    val isDateValid = parsedMonth != null && parsedMonth in 1..12 && parsedYear != null && parsedYear in 2000..2100

    val parsedDailyH = dailyHoursText.toIntOrNull()
    val parsedDailyM = dailyMinutesText.toIntOrNull()
    val isDailyValid = isValidWorkTimeRuleDaily(parsedDailyH, parsedDailyM)

    val parsedMonthlyH = monthlyHoursText.toIntOrNull()
    val parsedMonthlyM = monthlyMinutesText.toIntOrNull()
    val isMonthlyValid = isValidWorkTimeRuleMonthly(parsedMonthlyH, parsedMonthlyM)

    val isWorkDaysValid = selectedDays.isNotEmpty()
    val isFormValid = isDateValid && isDailyValid && isMonthlyValid && isWorkDaysValid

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
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (initialRule != null) "Arbeitszeit-Regel bearbeiten" else "Arbeitszeit-Regel hinzufügen",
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

                // Section: Tägliche Soll-Arbeitszeit
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tägliche Soll-Arbeitszeit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Daily presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple("7h 48m", 7, 48),
                            Triple("8h 00m", 8, 0),
                            Triple("7h 00m", 7, 0)
                        ).forEach { (label, h, m) ->
                            val isSelected = parsedDailyH == h && parsedDailyM == m
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dailyHoursText = h.toString()
                                    dailyMinutesText = m.toString()
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dailyHoursText,
                            onValueChange = { dailyHoursText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Stunden") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = dailyHoursText.isNotEmpty() && (parsedDailyH == null || parsedDailyH < 0 || parsedDailyH > 24)
                        )
                        OutlinedTextField(
                            value = dailyMinutesText,
                            onValueChange = { dailyMinutesText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Minuten (0–59)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = dailyMinutesText.isNotEmpty() && (parsedDailyM == null || parsedDailyM < 0 || parsedDailyM > 59)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Section: Monatliche Soll-Arbeitszeit
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Monatliche Soll-Arbeitszeit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Monthly presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple("160h", 160, 0),
                            Triple("154h 26m", 154, 26),
                            Triple("140h", 140, 0)
                        ).forEach { (label, h, m) ->
                            val isSelected = parsedMonthlyH == h && parsedMonthlyM == m
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    monthlyHoursText = h.toString()
                                    monthlyMinutesText = m.toString()
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = monthlyHoursText,
                            onValueChange = { monthlyHoursText = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Stunden") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = monthlyHoursText.isNotEmpty() && (parsedMonthlyH == null || parsedMonthlyH < 0 || parsedMonthlyH > 744)
                        )
                        OutlinedTextField(
                            value = monthlyMinutesText,
                            onValueChange = { monthlyMinutesText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Minuten (0–59)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = monthlyMinutesText.isNotEmpty() && (parsedMonthlyM == null || parsedMonthlyM < 0 || parsedMonthlyM > 59)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Section: Arbeitstage
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Arbeitstage",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Weekday quick presets using FilterChip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isMoFr = selectedDays.size == 5 && DEFAULT_WORK_DAYS.all { it in selectedDays }
                        val isMoDo = selectedDays.size == 4 && listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY).all { it in selectedDays }

                        FilterChip(
                            selected = isMoFr,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedDays = DEFAULT_WORK_DAYS
                            },
                            label = { Text("Mo–Fr (5 Tage)", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = isMoDo,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY)
                            },
                            label = { Text("Mo–Do (4 Tage)", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Interactive FilterChips for weekdays (clean compact layout without clipping)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WEEKDAY_OPTIONS.forEach { (day, label) ->
                            val isSelected = day in selectedDays
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedDays = if (isSelected) {
                                        if (selectedDays.size > 1) selectedDays - day else selectedDays
                                    } else {
                                        selectedDays + day
                                    }
                                },
                                label = {
                                    Text(
                                        text = label.take(2),
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val m = parsedMonth ?: return@Button
                    val y = parsedYear ?: return@Button
                    val dH = parsedDailyH ?: return@Button
                    val dM = parsedDailyM ?: return@Button
                    val mH = parsedMonthlyH ?: return@Button
                    val mM = parsedMonthlyM ?: return@Button

                    if (!isValidWorkTimeRuleDaily(dH, dM) || !isValidWorkTimeRuleMonthly(mH, mM)) return@Button
                    val dailyTotal = dH * RULE_MINUTES_PER_HOUR + dM
                    val monthlyTotal = mH * RULE_MINUTES_PER_HOUR + mM

                    val validYm = try {
                        YearMonth.of(y, m)
                    } catch (_: Exception) {
                        return@Button
                    }

                    onConfirm(
                        WorkTimeRule(
                            id = initialRule?.id ?: 0L,
                            validFrom = validYm,
                            dailyWorkMinutes = dailyTotal,
                            monthlyWorkMinutes = monthlyTotal,
                            workDays = selectedDays.ifEmpty { DEFAULT_WORK_DAYS }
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

internal fun isValidWorkTimeRuleDaily(hours: Int?, minutes: Int?): Boolean {
    val h = hours?.takeIf { it in 0..RULE_MAX_DAILY_HOURS }
    val m = minutes?.takeIf { it in 0..RULE_MAX_MINUTE_FIELD }
    val total = if (h != null && m != null) h * RULE_MINUTES_PER_HOUR + m else 0
    return total in 1..(RULE_MAX_DAILY_HOURS * RULE_MINUTES_PER_HOUR)
}

internal fun isValidWorkTimeRuleMonthly(hours: Int?, minutes: Int?): Boolean {
    val h = hours?.takeIf { it in 0..RULE_MAX_MONTHLY_HOURS }
    val m = minutes?.takeIf { it in 0..RULE_MAX_MINUTE_FIELD }
    val total = if (h != null && m != null) h * RULE_MINUTES_PER_HOUR + m else 0
    return total in 1..(RULE_MAX_MONTHLY_HOURS * RULE_MINUTES_PER_HOUR)
}
