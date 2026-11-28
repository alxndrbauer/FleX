package com.flex.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flex.domain.model.AnalyticsData
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeRange
import com.flex.domain.model.YearClosing
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.repository.observeYearClosingsOrEmpty
import com.flex.domain.usecase.CalculateAnalyticsUseCase
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.domain.usecase.ObserveYearContextUseCase
import com.flex.domain.usecase.YearContextResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class AnalyticsUiState(
    val timeRange: TimeRange = TimeRange.Month(YearMonth.of(2026, 1)),
    val today: LocalDate = LocalDate.of(2026, 1, 1),
    val analyticsData: AnalyticsData? = null,
    val settings: Settings = Settings(),
    val isLoading: Boolean = false
)

private data class AnalyticsConfig(
    val range: TimeRange,
    val settings: Settings,
    val workTimeRules: List<com.flex.domain.model.WorkTimeRule>,
    val closings: List<YearClosing>
)

private data class AnalyticsDataRequest(
    val workDays: List<com.flex.domain.model.WorkDay>,
    val settings: Settings,
    val range: TimeRange,
    val workTimeRules: List<com.flex.domain.model.WorkTimeRule>,
    val priorWorkDays: List<com.flex.domain.model.WorkDay> = emptyList()
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val getSettingsUseCase: GetSettingsUseCase,
    private val settingsRepository: SettingsRepository,
    private val calculateAnalyticsUseCase: CalculateAnalyticsUseCase,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val yearContextResolver: YearContextResolver = YearContextResolver(
        CalculateFlextimeUseCase(CalculateDayWorkTimeUseCase())
    ),
    private val observeYearContext: ObserveYearContextUseCase = ObserveYearContextUseCase(
        workDayRepository,
        yearContextResolver
    )
) : ViewModel() {

    private val initialToday = LocalDate.now(clock)

    private val _uiState = MutableStateFlow(
        AnalyticsUiState(
            timeRange = TimeRange.Month(YearMonth.from(initialToday)),
            today = initialToday
        )
    )
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    private val _timeRange = MutableStateFlow<TimeRange>(TimeRange.Month(YearMonth.from(initialToday)))

    init {
        loadAnalyticsData()
    }

    private fun loadAnalyticsData() {
        viewModelScope.launch {
            combine(
                _timeRange,
                getSettingsUseCase(),
                settingsRepository.getWorkTimeRules(),
                settingsRepository.observeYearClosingsOrEmpty()
            ) { range, settings, workTimeRules, closings ->
                _uiState.update {
                    it.copy(
                        timeRange = range,
                        settings = settings,
                        isLoading = true
                    )
                }
                AnalyticsConfig(range, settings, workTimeRules, closings)
            }.flatMapLatest { (range, settings, workTimeRules, closings) ->
                val closingsByYear = closings.associateBy { it.year }
                val targetYear = when (range) {
                    is TimeRange.Month -> range.yearMonth.year
                    is TimeRange.Year -> range.year
                    is TimeRange.Custom -> range.start.year
                }

                when (range) {
                    is TimeRange.Month -> {
                        combine(
                            workDayRepository.getWorkDaysForMonth(range.yearMonth),
                            observeYearContext.observeResolvedSettings(
                                targetYear = targetYear,
                                settings = settings,
                                closingsByYear = closingsByYear,
                                workTimeRules = workTimeRules,
                                includeForwardBalances = true
                            )
                        ) { monthDays, yearContext ->
                            val effectiveSettings = yearContext.effectiveSettings.copy(settingsYear = settings.settingsYear)
                            val priorDays = yearContext.targetYearDays.filter {
                                it.date.isBefore(range.yearMonth.atDay(1)) && !it.isPlanned
                            }
                            AnalyticsDataRequest(
                                workDays = monthDays,
                                settings = effectiveSettings,
                                range = range,
                                workTimeRules = workTimeRules,
                                priorWorkDays = priorDays
                            )
                        }
                    }
                    is TimeRange.Year -> {
                        observeYearContext.observeResolvedSettings(
                            targetYear = targetYear,
                            settings = settings,
                            closingsByYear = closingsByYear,
                            workTimeRules = workTimeRules,
                            includeForwardBalances = true
                        ).map { yearContext ->
                            AnalyticsDataRequest(
                                workDays = yearContext.targetYearDays,
                                settings = yearContext.effectiveSettings.copy(settingsYear = settings.settingsYear),
                                range = range,
                                workTimeRules = workTimeRules,
                                priorWorkDays = emptyList()
                            )
                        }
                    }
                    is TimeRange.Custom -> {
                        val yearStart = LocalDate.of(range.start.year, 1, 1)
                        val priorFlow = if (range.start.isAfter(yearStart)) {
                            workDayRepository.getWorkDaysInRange(yearStart, range.start.minusDays(1))
                        } else {
                            flowOf(emptyList())
                        }
                        combine(
                            workDayRepository.getWorkDaysInRange(range.start, range.end),
                            priorFlow,
                            observeYearContext.extraYearsWorkDaysFlow(targetYear, settings, closingsByYear)
                        ) { customDays, priorDays, extraDays ->
                            val extraByYear = extraDays.groupBy { it.date.year }
                            val effectiveSettings = yearContextResolver.resolveSettingsForYear(
                                targetYear = targetYear,
                                settings = settings,
                                closingsByYear = closingsByYear,
                                workDaysLookup = { y ->
                                    if (y == targetYear) (priorDays + customDays.filter { it.date.year == targetYear })
                                    else extraByYear[y].orEmpty()
                                },
                                workTimeRules = workTimeRules,
                                includeForwardBalances = true
                            ).copy(settingsYear = settings.settingsYear)
                            AnalyticsDataRequest(
                                workDays = customDays,
                                settings = effectiveSettings,
                                range = range,
                                workTimeRules = workTimeRules,
                                priorWorkDays = priorDays.filter { !it.isPlanned }
                            )
                        }
                    }
                }
            }.catch {
                _uiState.update {
                    it.copy(
                        analyticsData = null,
                        isLoading = false
                    )
                }
            }.collect { req ->
                val analyticsData = calculateAnalyticsUseCase(
                    workDays = req.workDays,
                    settings = req.settings,
                    timeRange = req.range,
                    workTimeRules = req.workTimeRules,
                    priorWorkDays = req.priorWorkDays
                )

                _uiState.update {
                    it.copy(
                        timeRange = req.range,
                        today = LocalDate.now(clock),
                        analyticsData = analyticsData,
                        settings = req.settings,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun setTimeRange(timeRange: TimeRange) {
        _timeRange.value = timeRange
    }

    fun toggleTimeRange(increment: Boolean) {
        val currentRange = _timeRange.value
        val newRange = when (currentRange) {
            is TimeRange.Month -> {
                if (increment) {
                    TimeRange.Month(currentRange.yearMonth.plusMonths(1))
                } else {
                    TimeRange.Month(currentRange.yearMonth.minusMonths(1))
                }
            }
            is TimeRange.Year -> {
                if (increment) {
                    TimeRange.Year(currentRange.year + 1)
                } else {
                    TimeRange.Year(currentRange.year - 1)
                }
            }
            is TimeRange.Custom -> {
                // No-op for custom ranges
                currentRange
            }
        }
        _timeRange.value = newRange
    }
}
