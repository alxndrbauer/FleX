package com.flex.ui.planning

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.flex.domain.model.getRuleForDate
import com.flex.ui.components.FlexSnackbarHost
import com.flex.ui.components.OfficeQuotaCard
import com.flex.ui.components.TOOLTIP_QUOTA_PREVIEW
import com.flex.ui.components.TOOLTIP_QUOTA_PREVIEW_TITLE
import com.flex.ui.format.TimeFormatters
import com.flex.ui.planning.components.ClearAllPlannedDialog
import com.flex.ui.planning.components.FlextimePrognosisCard
import com.flex.ui.planning.components.MonthSummaryCard as ExtractedMonthSummaryCard
import com.flex.ui.planning.components.PlanTypeSelector
import com.flex.ui.planning.components.PlanningCalendarGrid
import com.flex.ui.planning.components.PlanningQuickActions
import com.flex.ui.planning.components.SyncRuleDialog
import com.flex.ui.planning.dialogs.PlanHoursDialog as ExtractedPlanHoursDialog
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class
)
@Composable
fun PlanningScreen(
    viewModel: PlanningViewModel = hiltViewModel(),
    initialMonth: YearMonth? = null,
    onInitialMonthConsumed: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val pagerState = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showSyncRuleDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(initialMonth) {
        if (initialMonth != null) {
            viewModel.navigateToMonth(initialMonth)
            onInitialMonthConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            scope.launch {
                snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.undoEvent.collect { event ->
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = event.message,
                    actionLabel = "Rückgängig",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) event.undoAction()
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Month navigation — above the tabs, always visible
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.previousMonth() }) {
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = "Zurück",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = state.yearMonth.format(TimeFormatters.MONTH_YEAR_DE),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    IconButton(onClick = { viewModel.nextMonth() }) {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = "Weiter",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                PrimaryTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = pagerState.currentPage == 0,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                        text = { Text("Planung", fontWeight = if (pagerState.currentPage == 0) FontWeight.Bold else FontWeight.Normal) },
                        icon = {
                            Icon(
                                Icons.Default.EditCalendar,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                    Tab(
                        selected = pagerState.currentPage == 1,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch { pagerState.animateScrollToPage(1) }
                        },
                        text = { Text("Monate", fontWeight = if (pagerState.currentPage == 1) FontWeight.Bold else FontWeight.Normal) },
                        icon = {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }

                HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
                    if (page == 0) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                PlanTypeSelector(
                                    selectedPlanType = state.selectedPlanType,
                                    isSpecialVacationBlocked = state.isSpecialVacationPaidOut,
                                    hasOvertimeAvailable = state.hasOvertimeAvailable,
                                    onSelectPlanType = { viewModel.setSelectedPlanType(it) }
                                )
                            }

                            item {
                                PlanningCalendarGrid(
                                    state = state,
                                    onRemovePlan = { viewModel.removePlan(it) },
                                    onPlanDay = { viewModel.planDay(it) },
                                    onOpenDayEditor = { viewModel.openDayEditor(it) }
                                )
                            }

                            item {
                                PlanningQuickActions(
                                    canSyncPlannedDays = state.canSyncPlannedDays,
                                    onPlanRemainingHo = { viewModel.planRemainingAs(PlanType.HOME_OFFICE) },
                                    onPlanRemainingOffice = { viewModel.planRemainingAs(PlanType.OFFICE) },
                                    onSyncRuleClick = { showSyncRuleDialog = true },
                                    onClearAllClick = { showClearAllDialog = true }
                                )
                            }

                            item {
                                val quota = state.quotaStatus
                                val oh = state.officeHours
                                OfficeQuotaCard(
                                    officePercent = quota.officePercent,
                                    targetPercent = state.settings.officeQuotaPercent,
                                    isMet = quota.quotaMet,
                                    officeDays = quota.officeDays,
                                    requiredDays = state.settings.officeQuotaMinDays,
                                    officeMinutes = oh.plannedOfficeMinutes,
                                    requiredOfficeMinutes = oh.requiredOfficeMinutes,
                                    title = "Quoten-Vorschau",
                                    subtitle = "Planungs-Prognose",
                                    tooltipTitle = TOOLTIP_QUOTA_PREVIEW_TITLE,
                                    tooltipText = TOOLTIP_QUOTA_PREVIEW,
                                    statusTextOverride = if (quota.quotaMet) "Quote erfüllt ✓" else "Ausstehend"
                                )
                            }

                            item {
                                FlextimePrognosisCard(state = state)
                            }

                            item { Spacer(modifier = Modifier.height(8.dp)) }
                        }
                    }
                    if (page == 1) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.monthSummaries) { summary ->
                                ExtractedMonthSummaryCard(
                                    summary = summary,
                                    isSelected = summary.yearMonth == state.yearMonth,
                                    onClick = {
                                        viewModel.navigateToMonth(summary.yearMonth)
                                        scope.launch { pagerState.animateScrollToPage(0) }
                                    }
                                )
                            }
                            item { Spacer(modifier = Modifier.height(8.dp)) }
                        }
                    }
                }
            }

            if (showClearAllDialog) {
                ClearAllPlannedDialog(
                    plannedCount = state.workDays.count { it.isPlanned },
                    onDismiss = { showClearAllDialog = false },
                    onConfirm = {
                        viewModel.clearAllPlanned()
                        showClearAllDialog = false
                    }
                )
            }

            if (showSyncRuleDialog) {
                SyncRuleDialog(
                    plannedCount = state.workDays.count { it.isPlanned },
                    monthName = state.yearMonth.format(TimeFormatters.MONTH_YEAR_DE),
                    onDismiss = { showSyncRuleDialog = false },
                    onConfirm = { removeNonWorkDays ->
                        viewModel.syncPlannedDays(removeNonWorkDays = removeNonWorkDays)
                        showSyncRuleDialog = false
                    }
                )
            }

            state.editingDate?.let { date ->
                val existingDay = state.workDays.find { it.date == date }
                val isRealEntry = existingDay != null && !existingDay.isPlanned
                val activeRule = state.workTimeRules.getRuleForDate(date)
                val dailyTarget = activeRule?.dailyWorkMinutes ?: state.settings.dailyWorkMinutes
                val existingMinutes = existingDay?.timeBlocks?.firstOrNull()?.let { block ->
                    block.endTime?.let { end ->
                        Duration.between(block.startTime, end).toMinutes().toInt()
                    }
                } ?: dailyTarget

                ExtractedPlanHoursDialog(
                    date = date,
                    initialHours = existingMinutes / 60,
                    initialMinutes = existingMinutes % 60,
                    isRealEntry = isRealEntry,
                    onDismiss = { viewModel.closeDayEditor() },
                    onDelete = if (isRealEntry) ({ viewModel.deleteWorkDay(date) }) else null,
                    onConfirm = { totalMinutes -> viewModel.savePlannedHours(date, totalMinutes) }
                )
            }

            FlexSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
fun MonthSummaryCard(
    summary: MonthSummary,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    ExtractedMonthSummaryCard(
        summary = summary,
        isSelected = isSelected,
        onClick = onClick
    )
}

@Composable
fun PlanHoursDialog(
    date: LocalDate,
    initialHours: Int,
    initialMinutes: Int,
    isRealEntry: Boolean = false,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (Int) -> Unit
) {
    ExtractedPlanHoursDialog(
        date = date,
        initialHours = initialHours,
        initialMinutes = initialMinutes,
        isRealEntry = isRealEntry,
        onDismiss = onDismiss,
        onDelete = onDelete,
        onConfirm = onConfirm
    )
}
