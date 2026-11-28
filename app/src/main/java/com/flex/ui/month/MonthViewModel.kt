package com.flex.ui.month

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flex.data.export.ExportService
import com.flex.domain.events.DataChangeEvent
import com.flex.domain.events.DataChangeEventBus
import com.flex.domain.events.UndoEvent
import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.QuotaStatus
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.model.DEFAULT_WORK_DAYS
import com.flex.domain.model.getRuleForDate
import com.flex.domain.model.getRuleForMonth
import com.flex.domain.model.hasDailyWorkTarget
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.repository.observeYearClosingsOrEmpty
import com.flex.domain.usecase.BuildPrognosisDaysUseCase
import com.flex.domain.usecase.CalculateDailyOvertimeTimelineUseCase
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.flex.domain.usecase.CalculateMonthTotalsUseCase
import com.flex.domain.usecase.CalculateQuotaUseCase
import com.flex.domain.usecase.CheckBreakViolationUseCase
import com.flex.domain.usecase.CheckSpecialVacationEligibilityUseCase
import com.flex.domain.usecase.CheckTimeBlockOverlapUseCase
import com.flex.domain.usecase.GetMonthWorkDaysUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.domain.usecase.ObserveYearContextUseCase
import com.flex.domain.usecase.PrepareExportDataUseCase
import com.flex.domain.usecase.YearContext
import com.flex.domain.usecase.YearContextResolver
import com.flex.domain.model.YearClosing
import com.flex.di.IoDispatcher
import com.flex.notification.ExportNotificationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject

enum class ExportFormat { CSV, PDF }

data class MonthUiState(
    val yearMonth: YearMonth = YearMonth.of(2026, 1),
    val currentYearMonth: YearMonth = YearMonth.of(2026, 1),
    val today: LocalDate = LocalDate.of(2026, 1, 1),
    val now: LocalTime = LocalTime.of(12, 0),
    val workDays: List<WorkDay> = emptyList(),
    val settings: Settings = Settings(),
    val workTimeRules: List<com.flex.domain.model.WorkTimeRule> = emptyList(),
    val editingDay: WorkDay? = null,
    val editingTimeBlocks: List<TimeBlock> = emptyList(),
    val prognosisQuota: QuotaStatus = QuotaStatus(),
    val prognosisFlextime: FlextimeBalance = FlextimeBalance(),
    val baseFlextimeMinutes: Long = 0L,
    val effectiveQuotaPercent: Int = 40,
    val effectiveQuotaMinDays: Int = 8,
    val officeMinutes: Long = 0,
    val requiredOfficeMinutes: Long = 0,
    val totalWorkMinutes: Long = 0,
    val netMinutesByDate: Map<LocalDate, Long> = emptyMap(),
    val dailyFlextimeByDate: Map<LocalDate, Long> = emptyMap(),
    val flextimeByDate: Map<LocalDate, Long> = emptyMap(),
    val hasPlannedDays: Boolean = false,
    val actualWorkedMinutesMonth: Long = 0,
    val workedMinutesMonth: Long = 0,
    val targetMinutesMonth: Long = 0,
    val targetMinutesToDate: Long = 0,
    val differenceMinutesMonth: Long = 0,
    val showExportDialog: Boolean = false,
    val exportMessage: String? = null,
    val breakViolationDates: Set<LocalDate> = emptySet(),
    val overlappingDates: Set<LocalDate> = emptySet(),
    val overtimeMinutesAtMonthStart: Long = 0L,
    val overtimeMinutesAfterDate: Map<LocalDate, Long> = emptyMap(),
    val isSpecialVacationPaidOut: Boolean = false
) {
    /** Overtime balance available for an overtime day at [date]: balance after the previous day. */
    fun overtimeMinutesBefore(date: LocalDate): Long =
        CalculateDailyOvertimeTimelineUseCase.overtimeMinutesBefore(
            date = date,
            overtimeAtStart = overtimeMinutesAtMonthStart,
            overtimeAfterDate = overtimeMinutesAfterDate
        )

    /** An overtime day can only be booked on days that have a work target at all. */
    fun hasDailyTarget(date: LocalDate): Boolean =
        hasDailyWorkTarget(date, settings.dailyWorkMinutes, workTimeRules.getRuleForDate(date))
}

@HiltViewModel
class MonthViewModel @Inject constructor(
    private val getMonthWorkDays: GetMonthWorkDaysUseCase,
    private val getSettings: GetSettingsUseCase,
    private val workDayRepository: WorkDayRepository,
    private val settingsRepository: SettingsRepository,
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase,
    private val calculateQuota: CalculateQuotaUseCase,
    private val calculateFlextime: CalculateFlextimeUseCase,
    private val dataChangeEventBus: DataChangeEventBus,
    private val prepareExportData: PrepareExportDataUseCase,
    private val exportService: ExportService,
    private val checkBreakViolation: CheckBreakViolationUseCase,
    private val buildPrognosisDays: BuildPrognosisDaysUseCase,
    private val checkTimeBlockOverlap: CheckTimeBlockOverlapUseCase = CheckTimeBlockOverlapUseCase(),
    private val exportNotificationHelper: ExportNotificationHelper? = null,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
    private val yearContextResolver: YearContextResolver = YearContextResolver(calculateFlextime),
    private val observeYearContext: ObserveYearContextUseCase = ObserveYearContextUseCase(workDayRepository, yearContextResolver),
    private val calculateDailyOvertimeTimeline: CalculateDailyOvertimeTimelineUseCase = CalculateDailyOvertimeTimelineUseCase(calculateFlextime),
    private val checkSpecialVacationEligibility: CheckSpecialVacationEligibilityUseCase = CheckSpecialVacationEligibilityUseCase(),
    private val calculateMonthTotals: CalculateMonthTotalsUseCase = CalculateMonthTotalsUseCase(calculateDayWorkTime)
) : ViewModel() {

    private val _uiState = MutableStateFlow(MonthUiState())
    val uiState: StateFlow<MonthUiState> = _uiState.asStateFlow()

    private val _undoEvent = MutableSharedFlow<UndoEvent>()
    val undoEvent: SharedFlow<UndoEvent> = _undoEvent.asSharedFlow()

    private val _selectedMonth = MutableStateFlow(YearMonth.now(clock))

    init {
        loadMonth()
    }

private data class MonthConfig(
    val month: YearMonth,
    val settings: Settings,
    val quotaRules: List<com.flex.domain.model.QuotaRule>,
    val workTimeRules: List<com.flex.domain.model.WorkTimeRule>,
    val closings: List<YearClosing>
)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun loadMonth() {
        viewModelScope.launch {
            combine(
                _selectedMonth,
                getSettings(),
                settingsRepository.getQuotaRules(),
                settingsRepository.getWorkTimeRules(),
                settingsRepository.observeYearClosingsOrEmpty()
            ) { month, settings, rules, workTimeRules, closings ->
                MonthConfig(month, settings, rules, workTimeRules, closings)
            }.flatMapLatest { (month, settings, rules, workTimeRules, closings) ->
                val closingsByYear = closings.associateBy { it.year }
                combine(
                    getMonthWorkDays(month),
                    observeYearContext.observeForFlextime(month.year, settings, closingsByYear, workTimeRules)
                ) { days, yearContext ->
                    arrayOf(month, settings, rules, workTimeRules, days, yearContext)
                }
            }.collect { arr ->
                @Suppress("UNCHECKED_CAST")
                val month = arr[0] as YearMonth
                val settings = arr[1] as Settings
                @Suppress("UNCHECKED_CAST")
                val rules = arr[2] as List<com.flex.domain.model.QuotaRule>
                @Suppress("UNCHECKED_CAST")
                val workTimeRules = arr[3] as List<com.flex.domain.model.WorkTimeRule>
                @Suppress("UNCHECKED_CAST")
                val days = arr[4] as List<WorkDay>
                val yearContext = arr[5] as YearContext
                val effectiveSettings = yearContext.effectiveSettings
                val yearDays = yearContext.flextimeWorkDays

                val rule = settingsRepository.getQuotaRuleForMonth(month, rules)
                val qPercent = rule?.officeQuotaPercent ?: settings.officeQuotaPercent
                val qDays = rule?.officeQuotaMinDays ?: settings.officeQuotaMinDays

                // Resolve running block on today so hours worked so far are accounted for
                val now = LocalTime.now(clock).withSecond(0).withNano(0)
                val today = LocalDate.now(clock)
                val resolvedDays = days.map { day ->
                    if (day.date == today && day.timeBlocks.any { it.endTime == null }) {
                        day.copy(timeBlocks = day.timeBlocks.map { block ->
                            if (block.endTime == null) block.copy(endTime = now) else block
                        })
                    } else day
                }

                // For current/past months, exclude planned days from calculations
                val isCurrentOrPast = !month.isAfter(YearMonth.now(clock))
                val daysForCalc = if (isCurrentOrPast) resolvedDays.filter { !it.isPlanned } else resolvedDays
                val hasPlanned = days.any { it.isPlanned }

                val prognosisDays = buildPrognosisDays(month, daysForCalc, settings, workTimeRules)
                val quota = calculateQuota(prognosisDays, settings, month, qPercent, qDays, workTimeRules)

                // Cumulative flextime: actual year days (before this month) + this month's prognosis
                val previousMonthsDays = yearDays.filter {
                    YearMonth.from(it.date).isBefore(month) && !it.isPlanned
                }
                val flextimeDays = previousMonthsDays + prognosisDays
                val flextime = calculateFlextime(flextimeDays, effectiveSettings, month, workTimeRules)
                val officeMin = quota.officeMinutes
                val requiredMin = quota.requiredOfficeMinutes
                val totalMin = quota.adjustedMonthlyTargetMinutes

                val timeline = calculateDailyOvertimeTimeline(
                    previousDays = previousMonthsDays,
                    monthDays = prognosisDays,
                    settings = effectiveSettings,
                    workTimeRules = workTimeRules
                )
                val baseFlextimeMinutes = timeline.baseFlextimeMinutes
                val monthStartOvertime = timeline.overtimeAtStart
                val overtimeAfterByDate = timeline.overtimeAfterDate
                val dailyFlexByDate = timeline.dailyFlextimeByDate
                val flexByDate = timeline.cumulativeFlextimeByDate

                val netByDate = resolvedDays.filter { !it.isPlanned || !isCurrentOrPast }.associate { day ->
                    val isBT = day.dayType == DayType.BUSINESS_TRIP
                    val net = if (isBT) calculateDayWorkTime(day.timeBlocks, isBusinessTrip = true).netMinutes else calculateDayWorkTime(day.timeBlocks).netMinutes
                    day.date to net
                }

                val violationDates = if (settings.breakWarningEnabled) {
                    days.filter { !it.isPlanned }.mapNotNull { workDay ->
                        val result = if (workDay.dayType == DayType.BUSINESS_TRIP)
                            checkBreakViolation(workDay.timeBlocks, now = LocalTime.now(clock), isBusinessTrip = true)
                        else
                            checkBreakViolation(workDay.timeBlocks, now = LocalTime.now(clock))
                        if (!result.skipped && result.violations.isNotEmpty()) workDay.date else null
                    }.toSet()
                } else emptySet()

                val overlappingDates = days.filter { !it.isPlanned }.mapNotNull { workDay ->
                    if (checkTimeBlockOverlap(workDay.timeBlocks, now = LocalTime.now(clock))) workDay.date else null
                }.toSet()

                val totals = calculateMonthTotals(
                    month = month,
                    daysForCalc = daysForCalc,
                    settings = settings,
                    workTimeRules = workTimeRules,
                    today = today,
                    isCurrentOrPast = isCurrentOrPast
                )

                // Monthly flextime earned in this month (initialFlextime = 0, overtime = balance at month start)
                val monthlyFlextime = calculateFlextime(daysForCalc, effectiveSettings.copy(initialFlextimeMinutes = 0, initialOvertimeMinutes = monthStartOvertime.toInt()), month, workTimeRules)
                val differenceMinutesMonth = monthlyFlextime.totalMinutes

                _uiState.update {
                    it.copy(
                        yearMonth = month,
                        currentYearMonth = YearMonth.now(clock),
                        today = today,
                        now = now,
                        workDays = days,
                        settings = settings.copy(officeQuotaPercent = qPercent, officeQuotaMinDays = qDays),
                        workTimeRules = workTimeRules,
                        prognosisQuota = quota,
                        prognosisFlextime = flextime,
                        baseFlextimeMinutes = baseFlextimeMinutes,
                        effectiveQuotaPercent = qPercent,
                        effectiveQuotaMinDays = qDays,
                        officeMinutes = officeMin,
                        requiredOfficeMinutes = requiredMin,
                        totalWorkMinutes = totalMin,
                        netMinutesByDate = netByDate,
                        dailyFlextimeByDate = dailyFlexByDate,
                        flextimeByDate = flexByDate,
                        hasPlannedDays = hasPlanned,
                        actualWorkedMinutesMonth = totals.actualWorkedMinutes,
                        workedMinutesMonth = totals.workedMinutes,
                        targetMinutesMonth = totals.targetMinutes,
                        targetMinutesToDate = totals.targetMinutesToDate,
                        differenceMinutesMonth = differenceMinutesMonth,
                        breakViolationDates = violationDates,
                        overlappingDates = overlappingDates,
                        overtimeMinutesAtMonthStart = monthStartOvertime,
                        overtimeMinutesAfterDate = overtimeAfterByDate,
                        isSpecialVacationPaidOut = effectiveSettings.specialVacationPaidOut
                    )
                }
            }
        }
    }

    fun confirmPlannedDays() {
        viewModelScope.launch {
            workDayRepository.confirmPlannedDays(_selectedMonth.value)
        }
    }

    fun previousMonth() {
        _selectedMonth.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        _selectedMonth.update { it.plusMonths(1) }
    }

    fun selectMonth(month: YearMonth) {
        _selectedMonth.value = month
    }

    fun selectDay(date: LocalDate) {
        if (PublicHolidays.isHoliday(date)) return
        viewModelScope.launch {
            val workDay = workDayRepository.getWorkDay(date).firstOrNull()
            _uiState.update {
                it.copy(
                    editingDay = workDay ?: WorkDay(date = date),
                    editingTimeBlocks = workDay?.timeBlocks ?: emptyList()
                )
            }
        }
    }

    fun clearEditing() {
        _uiState.update { it.copy(editingDay = null, editingTimeBlocks = emptyList()) }
    }

    fun deleteDay(workDay: WorkDay) {
        viewModelScope.launch {
            workDay.timeBlocks.forEach { workDayRepository.deleteTimeBlock(it) }
            workDayRepository.deleteWorkDay(workDay)
            clearEditing()
            _undoEvent.emit(UndoEvent("Eintrag gelöscht") {
                val newId = workDayRepository.saveWorkDay(workDay.copy(id = 0L))
                workDay.timeBlocks.forEach { workDayRepository.saveTimeBlock(it.copy(id = 0L, workDayId = newId)) }
            })
        }
    }

    fun onExportClick() {
        _uiState.update { it.copy(showExportDialog = true) }
    }

    fun onExportDismiss() {
        _uiState.update { it.copy(showExportDialog = false) }
    }

    fun exportToUri(uri: Uri, format: ExportFormat, contentResolver: ContentResolver) {
        viewModelScope.launch {
            try {
                val yearMonth = _uiState.value.yearMonth
                withContext(ioDispatcher) {
                    val exportData = prepareExportData(yearMonth)
                    when (format) {
                        ExportFormat.CSV -> exportService.exportToCsv(exportData, uri, contentResolver)
                        ExportFormat.PDF -> exportService.exportToPdf(exportData, uri, contentResolver)
                    }
                }
                exportNotificationHelper?.showExportNotification(uri, format)
                _uiState.update { it.copy(exportMessage = "Export erfolgreich gespeichert") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(exportMessage = "Export fehlgeschlagen: ${e.message}") }
            }
        }
    }

    fun clearExportMessage() {
        _uiState.update { it.copy(exportMessage = null) }
    }

    private fun canSaveDay(
        date: LocalDate,
        dayType: DayType,
        existingDay: WorkDay?,
        state: MonthUiState
    ): Boolean {
        if (dayType == DayType.SPECIAL_VACATION &&
            checkSpecialVacationEligibility.isBlocked(date, state.isSpecialVacationPaidOut)
        ) {
            return false
        }
        val isNewOvertimeDay = dayType == DayType.OVERTIME_DAY && existingDay?.dayType != DayType.OVERTIME_DAY
        return !isNewOvertimeDay || (state.overtimeMinutesBefore(date) > 0 && state.hasDailyTarget(date))
    }

    fun saveDay(
        date: LocalDate,
        dayType: DayType,
        note: String?,
        timeBlocks: List<TimeBlockInput>
    ) {
        if (PublicHolidays.isHoliday(date)) return
        viewModelScope.launch {
            val state = _uiState.value
            val existingDay = state.editingDay
            if (!canSaveDay(date, dayType, existingDay, state)) {
                return@launch
            }

            val isBusinessTrip = dayType == DayType.BUSINESS_TRIP
            val dayLocation = if (isBusinessTrip) {
                WorkLocation.OFFICE
            } else {
                timeBlocks.firstOrNull()?.location ?: existingDay?.location ?: WorkLocation.HOME_OFFICE
            }

            val workDayId = workDayRepository.saveWorkDay(
                WorkDay(
                    id = existingDay?.id ?: 0,
                    date = date,
                    location = dayLocation,
                    dayType = dayType,
                    isPlanned = false,
                    note = note
                )
            )

            existingDay?.timeBlocks?.forEach { workDayRepository.deleteTimeBlock(it) }

            timeBlocks.forEach { block ->
                workDayRepository.saveTimeBlock(
                    TimeBlock(
                        workDayId = workDayId,
                        startTime = block.startTime,
                        endTime = block.endTime,
                        isDuration = block.isDuration,
                        location = if (isBusinessTrip) WorkLocation.OFFICE else block.location
                    )
                )
            }

            clearEditing()

            dataChangeEventBus.emit(DataChangeEvent.WorkDayChanged)
        }
    }
}

data class TimeBlockInput(
    val startTime: LocalTime,
    val endTime: LocalTime,
    val location: WorkLocation,
    val isDuration: Boolean
)
