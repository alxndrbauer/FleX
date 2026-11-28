package com.flex.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.getRuleForMonth
import com.flex.ui.components.ConfirmDeleteDialog
import com.flex.ui.components.EmptyStateView
import com.flex.ui.format.TimeFormatters
import com.flex.ui.settings.components.WorkTimeRuleCard
import com.flex.ui.settings.dialogs.WorkTimeRuleDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkTimeRulesScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val workTimeRules by viewModel.workTimeRules.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<WorkTimeRule?>(null) }

    var pendingRuleToSave by remember { mutableStateOf<WorkTimeRule?>(null) }
    var isEditMode by remember { mutableStateOf(false) }
    var previousDailyMinutesForSync by remember { mutableStateOf<Int?>(null) }
    var affectedDaysCount by remember { mutableIntStateOf(0) }
    var showSyncConfirmDialog by remember { mutableStateOf(false) }

    var ruleToDelete by remember { mutableStateOf<WorkTimeRule?>(null) }
    var deleteAffectedDaysCount by remember { mutableIntStateOf(0) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.syncResultEvent.collect { result ->
            snackbarHostState.showSnackbar(result.formatFeedbackMessage())
        }
    }

    fun onRuleConfirmed(rule: WorkTimeRule, isEdit: Boolean, initialRule: WorkTimeRule?) {
        val oldDailyMinutes = if (isEdit) {
            initialRule?.dailyWorkMinutes?.takeIf { it != rule.dailyWorkMinutes }
        } else {
            workTimeRules.getRuleForMonth(rule.validFrom)?.dailyWorkMinutes?.takeIf { it != rule.dailyWorkMinutes }
        }
        scope.launch {
            val count = viewModel.getAffectedPlannedDaysCount(rule.validFrom)
            if (count > 0) {
                pendingRuleToSave = rule
                isEditMode = isEdit
                previousDailyMinutesForSync = oldDailyMinutes
                affectedDaysCount = count
                showSyncConfirmDialog = true
            } else {
                if (isEdit) {
                    viewModel.updateWorkTimeRule(rule)
                } else {
                    viewModel.addWorkTimeRule(rule)
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Arbeitszeit-Zeiträume") },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigateBack()
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showAddDialog = true
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Regel hinzufügen")
                    }
                },
            )
        }
    ) { innerPadding ->
        if (workTimeRules.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Default.DateRange,
                    title = "Keine Zeiträume definiert",
                    description = "Die Basis-Arbeitszeit aus den Einstellungen gilt für alle Tage.",
                    actionLabel = "Regel hinzufügen",
                    onAction = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showAddDialog = true
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(workTimeRules, key = { it.id }) { rule ->
                    WorkTimeRuleCard(
                        rule = rule,
                        onEdit = { editingRule = rule },
                        onDelete = {
                            scope.launch {
                                deleteAffectedDaysCount = viewModel.getAffectedPlannedDaysCount(rule.validFrom)
                                ruleToDelete = rule
                                showDeleteConfirmDialog = true
                            }
                        }
                    )
                }

                item {
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showAddDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Regel hinzufügen", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        WorkTimeRuleDialog(
            initialRule = null,
            currentYearMonth = viewModel.currentYearMonth(),
            onDismiss = { showAddDialog = false },
            onConfirm = { rule ->
                showAddDialog = false
                onRuleConfirmed(rule, isEdit = false, initialRule = null)
            }
        )
    }

    if (editingRule != null) {
        WorkTimeRuleDialog(
            initialRule = editingRule,
            currentYearMonth = viewModel.currentYearMonth(),
            onDismiss = { editingRule = null },
            onConfirm = { rule ->
                val prev = editingRule
                editingRule = null
                onRuleConfirmed(rule, isEdit = true, initialRule = prev)
            }
        )
    }

    if (showSyncConfirmDialog && pendingRuleToSave != null) {
        val rule = pendingRuleToSave!!
        var removeNonWorkDays by remember { mutableStateOf(false) }
        val monthName = rule.validFrom.format(TimeFormatters.MONTH_YEAR_DE)
        AlertDialog(
            onDismissRequest = {
                showSyncConfirmDialog = false
                pendingRuleToSave = null
            },
            title = { Text("Geplante Tage anpassen?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Es wurden $affectedDaysCount geplante Tage ab $monthName gefunden.\n\nMöchtest du deren Soll-Arbeitszeiten an die neue Regel anpassen?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = removeNonWorkDays,
                            onCheckedChange = { removeNonWorkDays = it }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Tage auf Nicht-Arbeitstagen entfernen",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        "Hinweis: Manuell angepasste Tage mit individuellen Stunden bleiben unverändert.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (isEditMode) {
                        viewModel.updateWorkTimeRule(
                            rule = rule,
                            syncPlannedDays = true,
                            removeNonWorkDays = removeNonWorkDays,
                            previousDailyMinutes = previousDailyMinutesForSync
                        )
                    } else {
                        viewModel.addWorkTimeRule(
                            rule = rule,
                            syncPlannedDays = true,
                            removeNonWorkDays = removeNonWorkDays,
                            previousDailyMinutes = previousDailyMinutesForSync
                        )
                    }
                    showSyncConfirmDialog = false
                    pendingRuleToSave = null
                }) {
                    Text("Anpassen")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isEditMode) {
                            viewModel.updateWorkTimeRule(rule = rule, syncPlannedDays = false)
                        } else {
                            viewModel.addWorkTimeRule(rule = rule, syncPlannedDays = false)
                        }
                        showSyncConfirmDialog = false
                        pendingRuleToSave = null
                    }) {
                        Text("Nicht anpassen")
                    }
                    TextButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showSyncConfirmDialog = false
                        pendingRuleToSave = null
                    }) {
                        Text("Abbrechen")
                    }
                }
            }
        )
    }

    if (showDeleteConfirmDialog && ruleToDelete != null) {
        val rule = ruleToDelete!!
        var removeNonWorkDays by remember { mutableStateOf(false) }
        val monthName = rule.validFrom.format(TimeFormatters.MONTH_YEAR_DE)
        ConfirmDeleteDialog(
            title = "Regel löschen?",
            onDismiss = {
                showDeleteConfirmDialog = false
                ruleToDelete = null
            },
            onConfirm = {
                viewModel.deleteWorkTimeRule(
                    rule = rule,
                    syncPlannedDays = deleteAffectedDaysCount > 0,
                    removeNonWorkDays = removeNonWorkDays
                )
                showDeleteConfirmDialog = false
                ruleToDelete = null
            },
            confirmText = if (deleteAffectedDaysCount > 0) "Löschen & Anpassen" else "Löschen",
            confirmColor = if (deleteAffectedDaysCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            neutralAction = if (deleteAffectedDaysCount > 0) {
                {
                    TextButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.deleteWorkTimeRule(rule = rule, syncPlannedDays = false)
                        showDeleteConfirmDialog = false
                        ruleToDelete = null
                    }) {
                        Text("Nur löschen")
                    }
                }
            } else null
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Möchtest du die Arbeitszeit-Regel ab $monthName wirklich löschen?" +
                        if (deleteAffectedDaysCount > 0) {
                            "\n\nEs wurden $deleteAffectedDaysCount geplante Tage in diesem Zeitraum gefunden. Sollen diese an die vorherige Regel bzw. Basis-Arbeitszeit angepasst werden?"
                        } else "",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (deleteAffectedDaysCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = removeNonWorkDays,
                            onCheckedChange = { removeNonWorkDays = it }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Tage auf Nicht-Arbeitstagen entfernen",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        "Hinweis: Manuell angepasste Tage mit individuellen Stunden bleiben unverändert.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
