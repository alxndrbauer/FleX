package com.flex.ui.year

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flex.domain.model.DayType
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.repository.observeYearClosingsOrEmpty
import com.flex.domain.usecase.BuildYearOverviewUseCase
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class DayHeatmapEntry(
    val date: LocalDate,
    val dayType: DayType?,
    val isPublicHoliday: Boolean,
    val holidayName: String?,
    val netMinutes: Long,
    val location: WorkLocation,
    val isPlanned: Boolean,
    val isScheduledWorkDay: Boolean = true,
    val dailyTargetMinutes: Int = 426
)

data class YearSummary(
    val year: Int,
    val totalWorkDays: Int = 0,
    val totalWorkMinutes: Long = 0L,
    val vacationDays: Int = 0,
    val specialVacationDays: Int = 0,
    val specialVacationPaidOut: Boolean = false,
    val sickDays: Int = 0,
    val flexDays: Int = 0,
    val saturdayBonusDays: Int = 0,
    val businessTripDays: Int = 0,
    val publicHolidayCount: Int = 0,
    val officeWorkDays: Int = 0,
    val homeOfficeWorkDays: Int = 0
)

data class YearMonthTileData(
    val yearMonth: java.time.YearMonth,
    val workDays: Int,
    val totalWorkMinutes: Long,
    val officeDays: Int,
    val homeOfficeDays: Int,
    val vacationDays: Int,
    val isFuture: Boolean
)

data class YearOverviewUiState(
    val year: Int = 2026,
    val today: LocalDate = LocalDate.of(2026, 1, 1),
    val heatmapEntries: Map<LocalDate, DayHeatmapEntry> = emptyMap(),
    val summary: YearSummary = YearSummary(year = 2026),
    val monthSummaries: List<YearMonthTileData> = emptyList(),
    val dailyWorkMinutes: Int = 426
)

@HiltViewModel
class YearOverviewViewModel @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val getSettings: GetSettingsUseCase,
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase,
    private val settingsRepository: SettingsRepository? = null,
    private val clock: Clock,
    private val buildYearOverview: BuildYearOverviewUseCase = BuildYearOverviewUseCase(calculateDayWorkTime)
) : ViewModel() {

    private val initialToday = LocalDate.now(clock)
    private val _uiState = MutableStateFlow(
        YearOverviewUiState(
            year = initialToday.year,
            today = initialToday,
            summary = YearSummary(year = initialToday.year)
        )
    )
    val uiState: StateFlow<YearOverviewUiState> = _uiState.asStateFlow()

    private val _year = MutableStateFlow(initialToday.year)

    init {
        loadData()
    }

    fun previousYear() { _year.update { it - 1 } }
    fun nextYear() { _year.update { it + 1 } }
    fun selectYear(year: Int) { _year.value = year }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun loadData() {
        viewModelScope.launch {
            _year.flatMapLatest { year ->
                val rulesFlow = settingsRepository?.getWorkTimeRules() ?: flowOf(emptyList())
                val closingsFlow = settingsRepository?.observeYearClosingsOrEmpty() ?: flowOf(emptyList())
                combine(
                    workDayRepository.getWorkDaysForYear(year),
                    getSettings(),
                    rulesFlow,
                    closingsFlow
                ) { workDays, settings, workTimeRules, closings ->
                    val data = buildYearOverview(
                        year = year,
                        workDays = workDays,
                        settings = settings,
                        workTimeRules = workTimeRules,
                        closings = closings,
                        currentMonth = YearMonth.now(clock)
                    )
                    YearOverviewUiState(
                        year = data.year,
                        today = LocalDate.now(clock),
                        heatmapEntries = data.heatmapEntries.mapValues { (_, day) ->
                            DayHeatmapEntry(
                                date = day.date,
                                dayType = day.dayType,
                                isPublicHoliday = day.isPublicHoliday,
                                holidayName = day.holidayName,
                                netMinutes = day.netMinutes,
                                location = day.location,
                                isPlanned = day.isPlanned,
                                isScheduledWorkDay = day.isScheduledWorkDay,
                                dailyTargetMinutes = day.dailyTargetMinutes
                            )
                        },
                        summary = YearSummary(
                            year = data.summary.year,
                            totalWorkDays = data.summary.totalWorkDays,
                            totalWorkMinutes = data.summary.totalWorkMinutes,
                            vacationDays = data.summary.vacationDays,
                            specialVacationDays = data.summary.specialVacationDays,
                            specialVacationPaidOut = data.summary.specialVacationPaidOut,
                            sickDays = data.summary.sickDays,
                            flexDays = data.summary.flexDays,
                            saturdayBonusDays = data.summary.saturdayBonusDays,
                            businessTripDays = data.summary.businessTripDays,
                            publicHolidayCount = data.summary.publicHolidayCount,
                            officeWorkDays = data.summary.officeWorkDays,
                            homeOfficeWorkDays = data.summary.homeOfficeWorkDays
                        ),
                        monthSummaries = data.monthTiles.map { tile ->
                            YearMonthTileData(
                                yearMonth = tile.yearMonth,
                                workDays = tile.workDays,
                                totalWorkMinutes = tile.totalWorkMinutes,
                                officeDays = tile.officeDays,
                                homeOfficeDays = tile.homeOfficeDays,
                                vacationDays = tile.vacationDays,
                                isFuture = tile.isFuture
                            )
                        },
                        dailyWorkMinutes = data.dailyWorkMinutes
                    )
                }
            }.collect { state ->
                _uiState.value = state
            }
        }
    }
}
