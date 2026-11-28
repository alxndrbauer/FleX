package com.flex.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flex.ui.dashboard.components.AbsenceOverviewCard
import com.flex.ui.dashboard.components.AnnualVacationCard
import com.flex.ui.dashboard.components.CurrentWeekCard
import com.flex.ui.dashboard.components.DashboardQuotaCard
import com.flex.ui.dashboard.components.DashboardYearSelectorHeader
import com.flex.ui.dashboard.components.FlextimeChartCard
import com.flex.ui.dashboard.components.OvertimeCard
import com.flex.ui.dashboard.components.SpecialVacationPayoutDialog
import com.flex.ui.dashboard.components.SpecialVacationRevertDialog
import com.flex.ui.dashboard.components.SpecialVacationStatusCard
import com.flex.ui.dashboard.components.UpcomingEventsCard
import com.flex.ui.dashboard.components.WorkHabitsCard

@Composable
fun DashboardScreen(viewModel: DashboardViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPayoutConfirmationDialog by remember { mutableStateOf(false) }
    var showRevertConfirmationDialog by remember { mutableStateOf(false) }
    val today = state.today

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DashboardYearSelectorHeader(
                selectedYear = state.selectedYear,
                currentYear = today.year,
                onPreviousYear = { viewModel.previousYear() },
                onNextYear = { viewModel.nextYear() },
                onSelectCurrentYear = { viewModel.selectYear(today.year) }
            )
        }

        val currentWeek = state.currentWeekStatus
        if (state.selectedYear == today.year && currentWeek != null) {
            item {
                CurrentWeekCard(currentWeek = currentWeek)
            }
        }

        item {
            DashboardQuotaCard(
                state = state,
                onPreviousMonth = { viewModel.previousMonth() },
                onNextMonth = { viewModel.nextMonth() }
            )
        }

        item {
            FlextimeChartCard(
                state = state,
                onSelectPeriod = { viewModel.selectFlextimePeriod(it) }
            )
        }

        item {
            UpcomingEventsCard(upcomingEvents = state.upcomingEvents)
        }

        if (state.workHabits.avgStartTime != null || state.workHabits.avgNetMinutes > 0L) {
            item {
                WorkHabitsCard(
                    selectedYearMonth = state.selectedYearMonth,
                    workHabits = state.workHabits
                )
            }
        }

        item {
            AnnualVacationCard(vacationInfo = state.vacationInfo)
        }

        item {
            AbsenceOverviewCard(
                selectedYear = state.selectedYear,
                absenceSummary = state.absenceSummary
            )
        }

        item {
            OvertimeCard(
                selectedYearMonth = state.selectedYearMonth,
                flextimeBalance = state.flextimeBalance
            )
        }

        item {
            SpecialVacationStatusCard(
                selectedYear = state.selectedYear,
                today = today,
                vacationInfo = state.vacationInfo,
                onShowPayoutDialog = { showPayoutConfirmationDialog = true },
                onShowRevertDialog = { showRevertConfirmationDialog = true }
            )
        }
    }

    if (showPayoutConfirmationDialog) {
        SpecialVacationPayoutDialog(
            selectedYear = state.selectedYear,
            specialDays = state.vacationInfo.specialDays,
            plannedSpecialDays = state.vacationInfo.plannedSpecialDays,
            onDismiss = { showPayoutConfirmationDialog = false },
            onConfirm = {
                showPayoutConfirmationDialog = false
                viewModel.payoutSpecialVacation()
            }
        )
    }

    if (showRevertConfirmationDialog) {
        SpecialVacationRevertDialog(
            selectedYear = state.selectedYear,
            specialDays = state.vacationInfo.specialDays,
            onDismiss = { showRevertConfirmationDialog = false },
            onConfirm = {
                showRevertConfirmationDialog = false
                viewModel.revertSpecialVacationPayout()
            }
        )
    }
}
