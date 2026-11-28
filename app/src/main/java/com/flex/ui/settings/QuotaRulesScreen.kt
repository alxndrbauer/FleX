package com.flex.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flex.domain.model.QuotaRule
import com.flex.ui.components.ConfirmDeleteDialog
import com.flex.ui.components.EmptyStateView
import com.flex.ui.format.TimeFormatters
import com.flex.ui.settings.components.QuotaRuleCard
import com.flex.ui.settings.dialogs.QuotaRuleDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotaRulesScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val quotaRules by viewModel.quotaRules.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<QuotaRule?>(null) }
    var ruleToDelete by remember { mutableStateOf<QuotaRule?>(null) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quoten-Zeiträume") },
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
        if (quotaRules.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Default.PieChart,
                    title = "Keine Quoten-Zeiträume",
                    description = "Die Standard-Büroquote aus den Einstellungen gilt dauerhaft.",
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
                items(quotaRules, key = { it.id }) { rule ->
                    QuotaRuleCard(
                        rule = rule,
                        onEdit = {
                            editingRule = rule
                        },
                        onDelete = {
                            ruleToDelete = rule
                            showDeleteConfirmDialog = true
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
        QuotaRuleDialog(
            initialRule = null,
            currentYearMonth = viewModel.currentYearMonth(),
            onDismiss = { showAddDialog = false },
            onConfirm = { rule ->
                viewModel.addQuotaRule(rule)
                showAddDialog = false
            }
        )
    }

    if (editingRule != null) {
        QuotaRuleDialog(
            initialRule = editingRule,
            currentYearMonth = viewModel.currentYearMonth(),
            onDismiss = { editingRule = null },
            onConfirm = { rule ->
                viewModel.addQuotaRule(rule)
                editingRule = null
            }
        )
    }

    if (showDeleteConfirmDialog && ruleToDelete != null) {
        val rule = ruleToDelete!!
        val monthName = rule.validFrom.format(TimeFormatters.MONTH_YEAR_DE)
        ConfirmDeleteDialog(
            title = "Quoten-Regel löschen?",
            onDismiss = {
                showDeleteConfirmDialog = false
                ruleToDelete = null
            },
            onConfirm = {
                viewModel.deleteQuotaRule(rule)
                showDeleteConfirmDialog = false
                ruleToDelete = null
            }
        ) {
            Text(
                "Möchtest du die Quoten-Regel ab $monthName wirklich löschen?",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
