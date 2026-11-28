package com.flex.ui.yearchange

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.domain.usecase.PrepareYearClosingUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class YearChangeState(
    val targetYear: Int = 2026,
    val sourceYear: Int = 2025,
    val usedVacationDays: Int = 0,
    val remainingVacationDays: Int = 0,
    val currentAnnualVacationDays: Int = 30,
    val flextimeMinutes: Long = 0L,
    val overtimeMinutes: Long = 0L,
    val showDialog: Boolean = false,
    val isApplying: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class YearChangeViewModel @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val settingsRepository: SettingsRepository,
    private val getSettings: GetSettingsUseCase,
    private val calculateFlextime: CalculateFlextimeUseCase,
    private val clock: Clock,
    private val prepareYearClosing: PrepareYearClosingUseCase = PrepareYearClosingUseCase(calculateFlextime, clock)
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        YearChangeState(
            targetYear = LocalDate.now(clock).year,
            sourceYear = LocalDate.now(clock).year - 1
        )
    )
    val uiState: StateFlow<YearChangeState> = _uiState.asStateFlow()

    private val _manuallyOpened = MutableStateFlow(false)
    private val _dismissed = MutableStateFlow(false)
    private val _dateCheckTrigger = MutableStateFlow(0)
    private val _isApplying = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            getSettings()
                .flatMapLatest { settings ->
                    combine(
                        workDayRepository.getWorkDaysForYear(settings.settingsYear),
                        settingsRepository.getWorkTimeRules().onStart { emit(emptyList()) },
                        _manuallyOpened,
                        _dismissed,
                        _dateCheckTrigger
                    ) { workDays, workTimeRules, manuallyOpened, dismissed, _ ->
                        val preview = prepareYearClosing.preview(workDays, settings, workTimeRules)
                        val shouldShowAuto = LocalDate.now(clock).year > settings.settingsYear
                        val showDialog = (shouldShowAuto || manuallyOpened) && !dismissed

                        YearChangeState(
                            targetYear = preview.targetYear,
                            sourceYear = preview.sourceYear,
                            usedVacationDays = preview.usedVacationDays,
                            remainingVacationDays = preview.remainingVacationDays,
                            currentAnnualVacationDays = preview.currentAnnualVacationDays,
                            flextimeMinutes = preview.flextimeMinutes,
                            overtimeMinutes = preview.overtimeMinutes,
                            showDialog = showDialog
                        )
                    }
                }
                .collect { state -> _uiState.update { state.copy(isApplying = _isApplying.value) } }
        }
    }

    fun refreshDateCheck() {
        _dateCheckTrigger.update { it + 1 }
    }

    fun openDialog() {
        _dismissed.value = false
        _manuallyOpened.value = true
    }

    fun dismiss() {
        _dismissed.value = true
        _manuallyOpened.value = false
    }

    @Suppress("TooGenericExceptionCaught")
    fun applyYearChange(carryOverDays: Int, annualDays: Int) {
        if (_isApplying.value) return
        _isApplying.value = true
        _uiState.update { it.copy(isApplying = true) }
        viewModelScope.launch {
            try {
                val settings = getSettings().first()
                val today = LocalDate.now(clock)
                val yearEnd = LocalDate.of(settings.settingsYear, 12, 31)
                val confirmUpTo = minOf(today, yearEnd)
                if (!confirmUpTo.isBefore(LocalDate.of(settings.settingsYear, 1, 1))) {
                    workDayRepository.confirmPlannedDaysUpTo(confirmUpTo)
                }

                val workDays = workDayRepository.getWorkDaysForYear(settings.settingsYear).first()
                val workTimeRules = settingsRepository.getWorkTimeRules().firstOrNull() ?: emptyList()
                val prepared = prepareYearClosing.prepare(
                    workDays = workDays,
                    settings = settings,
                    workTimeRules = workTimeRules,
                    carryOverDays = carryOverDays,
                    annualDays = annualDays
                )
                settingsRepository.applyYearClosing(prepared.closing, prepared.newSettings)
                _manuallyOpened.value = false
                _dismissed.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("YearChangeViewModel", "Failed to apply year closing", e)
            } finally {
                _isApplying.value = false
                _uiState.update { it.copy(isApplying = false) }
            }
        }
    }
}
