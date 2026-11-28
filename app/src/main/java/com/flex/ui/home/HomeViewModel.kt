package com.flex.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.flex.domain.model.getDailyWorkTargetMinutes
import com.flex.domain.model.hasDailyWorkTarget
import com.flex.domain.model.ProjectedEndTime
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.repository.observeYearClosingsOrEmpty
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.flex.domain.usecase.CalculateProjectedEndTimeUseCase
import com.flex.domain.usecase.CalculateQuotaUseCase
import com.flex.domain.usecase.DayWorkTimeResult
import com.flex.domain.usecase.GetMonthWorkDaysUseCase
import com.flex.domain.model.BreakCheckResult
import com.flex.domain.usecase.CheckBreakViolationUseCase
import com.flex.domain.usecase.CheckSpecialVacationEligibilityUseCase
import com.flex.domain.usecase.CheckTimeBlockOverlapUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.domain.usecase.AutoBookPlannedDaysUseCase
import com.flex.domain.usecase.ObserveYearContextUseCase
import com.flex.domain.usecase.YearContext
import com.flex.domain.usecase.YearContextResolver
import com.flex.BuildConfig
import com.flex.automation.WorkSessionCoordinator
import com.flex.data.local.WhatsNewPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject

data class HomeUiState(
    val today: LocalDate = LocalDate.of(2026, 1, 1),
    val selectedDate: LocalDate = LocalDate.of(2026, 1, 1),
    val now: LocalTime = LocalTime.of(12, 0),
    val workDay: WorkDay? = null,
    val timeBlocks: List<TimeBlock> = emptyList(),
    val isClockRunning: Boolean = false,
    val selectedLocation: WorkLocation = WorkLocation.OFFICE,
    val selectedDayType: DayType = DayType.WORK,
    val dayWorkTime: DayWorkTimeResult = DayWorkTimeResult(0, 0, 0, false),
    val baseDayNetMinutes: Long = 0,
    val liveFlextimeDelta: Long = 0,
    val flextimeBalance: FlextimeBalance = FlextimeBalance(),
    val baseFlextimeBalance: FlextimeBalance = FlextimeBalance(),
    val selectedDateFlextimeBalance: FlextimeBalance = FlextimeBalance(),
    val monthlyFlextimeBalance: FlextimeBalance = FlextimeBalance(),
    val liveFlextimeBalance: FlextimeBalance? = null,
    val liveMonthlyFlextimeBalance: FlextimeBalance? = null,
    val quotaStatus: QuotaStatus = QuotaStatus(),
    val settings: Settings = Settings(),
    val effectiveQuotaPercent: Int = 40,
    val effectiveQuotaMinDays: Int = 8,
    val officeMinutes: Long = 0,
    val requiredOfficeMinutes: Long = 0,
    val breakCheckResult: BreakCheckResult = BreakCheckResult(emptyList(), skipped = false),
    val permissionIssues: List<String> = emptyList(),
    val hasTimeBlockOverlap: Boolean = false,
    val dailyTargetMinutes: Int = 426,
    val overtimeDayTargetMinutes: Int = 0,
    val projectedEndTime: ProjectedEndTime? = null,
    val availableOvertimeMinutes: Long = 0,
    val isSpecialVacationPaidOut: Boolean = false
) {
    /** An overtime day needs a positive overtime balance and a daily target before the selected date. An existing overtime day stays selectable so it can be changed. */
    val isOvertimeDayBlocked: Boolean
        get() = (availableOvertimeMinutes <= 0 || overtimeDayTargetMinutes <= 0) &&
            selectedDayType != DayType.OVERTIME_DAY

    /** Overtime minutes this overtime day takes from the account. */
    val overtimeDayUsedMinutes: Long
        get() = CalculateFlextimeUseCase.overtimeCoverage(overtimeDayTargetMinutes, availableOvertimeMinutes)

    /** Overtime balance left after this overtime day. */
    val overtimeDayRemainingMinutes: Long
        get() = availableOvertimeMinutes - overtimeDayUsedMinutes
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val settingsRepository: SettingsRepository,
    private val getMonthWorkDays: GetMonthWorkDaysUseCase,
    private val getSettings: GetSettingsUseCase,
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase,
    private val calculateFlextime: CalculateFlextimeUseCase,
    private val calculateQuota: CalculateQuotaUseCase,
    private val dataChangeEventBus: DataChangeEventBus,
    private val checkBreakViolation: CheckBreakViolationUseCase,
    private val workSessionCoordinator: WorkSessionCoordinator,
    private val whatsNewPreferences: WhatsNewPreferences,
    private val permissionStatusChecker: PermissionStatusChecker,
    private val autoBookPlannedDaysUseCase: AutoBookPlannedDaysUseCase,
    private val checkTimeBlockOverlap: CheckTimeBlockOverlapUseCase = CheckTimeBlockOverlapUseCase(),
    private val calculateProjectedEndTime: CalculateProjectedEndTimeUseCase = CalculateProjectedEndTimeUseCase(),
    private val clock: Clock,
    private val yearContextResolver: YearContextResolver = YearContextResolver(calculateFlextime),
    private val observeYearContext: ObserveYearContextUseCase = ObserveYearContextUseCase(workDayRepository, yearContextResolver),
    private val checkSpecialVacationEligibility: CheckSpecialVacationEligibilityUseCase = CheckSpecialVacationEligibilityUseCase()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HomeUiState(
            today = LocalDate.now(clock),
            selectedDate = LocalDate.now(clock),
            now = LocalTime.now(clock)
        )
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _undoEvent = MutableSharedFlow<UndoEvent>()
    val undoEvent: SharedFlow<UndoEvent> = _undoEvent.asSharedFlow()

    private val _whatsNewEvent = MutableStateFlow<String?>(null)
    val whatsNewEvent: StateFlow<String?> = _whatsNewEvent.asStateFlow()

    private val _isLiveTickerActive = MutableStateFlow(false)
    internal val isLiveTickerActive: StateFlow<Boolean> = _isLiveTickerActive.asStateFlow()

    private val _remainingMinutes = MutableStateFlow<Int?>(null)
    val remainingMinutes: StateFlow<Int?> = _remainingMinutes.asStateFlow()

    @Volatile
    private var lastAutoBookedDate: LocalDate? = null

    @Volatile
    private var lastKnownToday: LocalDate = LocalDate.now(clock)

    private data class LiveCalculationSnapshot(
        val workTimeRules: List<WorkTimeRule> = emptyList(),
        val monthDays: List<WorkDay> = emptyList(),
        val yearDays: List<WorkDay> = emptyList(),
        val monthStartOvertime: Long = 0L,
        val todayYearSettings: Settings = Settings()
    )

    @Volatile
    private var liveSnapshot: LiveCalculationSnapshot? = null

    private fun computeRemainingMinutes(
        state: HomeUiState,
        workTimeRules: List<WorkTimeRule> = liveSnapshot?.workTimeRules.orEmpty()
    ): Int? {
        val today = LocalDate.now(clock)
        if (state.selectedDate != today) return null
        if (state.timeBlocks.isEmpty()) return null

        val now = LocalTime.now(clock)
        val blocksForCalc = state.timeBlocks.map { block ->
            if (block.endTime == null) block.copy(endTime = now) else block
        }
        val isBusinessTrip = state.selectedDayType == DayType.BUSINESS_TRIP
        val result = if (isBusinessTrip) calculateDayWorkTime(blocksForCalc, isBusinessTrip = true) else calculateDayWorkTime(blocksForCalc)
        val rule = settingsRepository.getWorkTimeRuleForDate(today, workTimeRules)
        val dailyTarget = getDailyWorkTargetMinutes(
            today,
            state.selectedDayType,
            state.settings.dailyWorkMinutes,
            rule
        )
        return (dailyTarget - result.netMinutes).toInt().coerceAtLeast(0)
    }

    private fun computeProjectedEndTime(
        state: HomeUiState,
        workTimeRules: List<WorkTimeRule> = liveSnapshot?.workTimeRules.orEmpty()
    ): ProjectedEndTime? {
        val today = LocalDate.now(clock)
        if (!state.isClockRunning || state.selectedDate != today || state.timeBlocks.isEmpty()) return null
        val rule = settingsRepository.getWorkTimeRuleForDate(today, workTimeRules)
        val dailyTarget = getDailyWorkTargetMinutes(
            today,
            state.selectedDayType,
            state.settings.dailyWorkMinutes,
            rule
        )
        if (dailyTarget <= 0) return null
        return calculateProjectedEndTime(
            timeBlocks = state.timeBlocks,
            dailyTargetMinutes = dailyTarget,
            now = LocalTime.now(clock),
            isBusinessTrip = state.selectedDayType == DayType.BUSINESS_TRIP
        )
    }

    private val _selectedDate = MutableStateFlow(LocalDate.now(clock))
    private val _refreshTrigger = MutableStateFlow(0)
    private val _localDayTypeOverride = MutableStateFlow<DayType?>(null)

    init {
        autoBookPlannedDays()
        loadDayData()
        launchRemainingMinutesTicker()
        launchMidnightRefresh()
        checkWhatsNew()
    }

    private fun checkWhatsNew() {
        val lastSeen = whatsNewPreferences.getLastSeenVersionCode()
        if (lastSeen > 0 && BuildConfig.VERSION_CODE > lastSeen) {
            _whatsNewEvent.value = BuildConfig.VERSION_NAME
        } else if (lastSeen == 0) {
            whatsNewPreferences.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
        }
    }

    fun markWhatsNewSeen() {
        _whatsNewEvent.value = null
        whatsNewPreferences.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
    }

    private fun launchMidnightRefresh() {
        viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                val currentDate = LocalDate.now(clock)
                val millisUntilMidnight = java.time.Duration.between(
                    LocalDateTime.now(clock),
                    currentDate.plusDays(1).atStartOfDay()
                ).toMillis()
                delay(millisUntilMidnight + 500)
                val newToday = LocalDate.now(clock)
                lastKnownToday = newToday
                autoBookPlannedDays()
                if (_selectedDate.value == currentDate) {
                    _selectedDate.value = newToday
                } else {
                    refreshFlextimeData()
                }
            }
        }
    }

    fun updateLiveWorkTime() {
        val state = _uiState.value
        val today = LocalDate.now(clock)
        if (state.isClockRunning && state.selectedDate == today) {
            applyLiveWorkTimeUpdate(state, today)
        } else if (state.projectedEndTime != null) {
            _uiState.update { current ->
                if (current.isClockRunning && current.selectedDate == today) current
                else current.copy(projectedEndTime = null)
            }
        }
        _remainingMinutes.value = computeRemainingMinutes(_uiState.value)
    }

    private fun applyLiveWorkTimeUpdate(state: HomeUiState, today: LocalDate) {
        val now = LocalTime.now(clock)
        val blocksForCalc = state.timeBlocks.map { block ->
            if (block.endTime == null) block.copy(endTime = now) else block
        }
        val isBusinessTrip = state.selectedDayType == DayType.BUSINESS_TRIP
        val liveWorkTime = if (isBusinessTrip) {
            calculateDayWorkTime(blocksForCalc, isBusinessTrip = true)
        } else {
            calculateDayWorkTime(blocksForCalc)
        }
        val liveFlexDelta = liveWorkTime.netMinutes - state.baseDayNetMinutes
        val liveBreakCheck = if (state.settings.breakWarningEnabled) {
            if (isBusinessTrip) checkBreakViolation(blocksForCalc, now = now, isBusinessTrip = true)
            else checkBreakViolation(blocksForCalc, now = now)
        } else {
            BreakCheckResult(emptyList(), skipped = false)
        }

        val baseDay = state.workDay ?: WorkDay(
            date = today,
            location = state.selectedLocation,
            dayType = state.selectedDayType
        )
        val todayWithNow = baseDay.copy(dayType = state.selectedDayType, timeBlocks = blocksForCalc)
        val todayYearMonth = YearMonth.from(today)
        val selectedYearMonth = YearMonth.from(state.selectedDate)
        val snapshot = liveSnapshot
        val snapshotRules = snapshot?.workTimeRules.orEmpty()
        val liveMonthDays = snapshot?.monthDays.orEmpty().filter { !it.isPlanned && it.date != today } + todayWithNow
        val liveYearDays = snapshot?.yearDays.orEmpty().filter { !it.isPlanned && it.date != today } + todayWithNow
        val liveFlextime = calculateFlextime(
            liveYearDays,
            snapshot?.todayYearSettings ?: state.settings,
            todayYearMonth,
            snapshotRules
        )
        val liveMonthlyFlextime = calculateFlextime(
            liveMonthDays,
            state.settings.copy(initialOvertimeMinutes = (snapshot?.monthStartOvertime ?: 0L).toInt()),
            selectedYearMonth,
            snapshotRules
        )
        val liveOverlap = checkTimeBlockOverlap(state.timeBlocks, now)

        _uiState.update { current ->
            if (!current.isClockRunning || current.selectedDate != today) {
                current
            } else {
                current.copy(
                    dayWorkTime = liveWorkTime,
                    liveFlextimeDelta = liveFlexDelta,
                    breakCheckResult = liveBreakCheck,
                    liveFlextimeBalance = liveFlextime,
                    liveMonthlyFlextimeBalance = liveMonthlyFlextime,
                    selectedDateFlextimeBalance = liveFlextime,
                    hasTimeBlockOverlap = liveOverlap,
                    projectedEndTime = computeProjectedEndTime(current)
                )
            }
        }
    }

    private fun launchRemainingMinutesTicker() {
        viewModelScope.launch(Dispatchers.Default) {
            _uiState.subscriptionCount
                .map { it > 0 }
                .distinctUntilChanged()
                .collectLatest { hasSubscribers ->
                    if (hasSubscribers) {
                        _isLiveTickerActive.value = true
                        try {
                            while (true) {
                                delay(15_000L)
                                updateLiveWorkTime()
                            }
                        } finally {
                            _isLiveTickerActive.value = false
                        }
                    } else {
                        _isLiveTickerActive.value = false
                    }
                }
        }
    }

    private fun loadDayData() {
        viewModelScope.launch {
            combine(
                dataChangeEventBus.events.onStart { emit(DataChangeEvent.WorkDayChanged) },
                _refreshTrigger,
                _selectedDate,
                _localDayTypeOverride
            ) { _, _, date, override -> Pair(date, override) }
                .flatMapLatest { (date, override) ->
                    val today = LocalDate.now(clock)
                    val yearMonth = YearMonth.from(date)
                    val todayYearMonth = YearMonth.from(today)
                    combine(
                        getSettings(),
                        settingsRepository.getWorkTimeRules(),
                        settingsRepository.observeYearClosingsOrEmpty()
                    ) { settings, workTimeRules, closings ->
                        Triple(settings, workTimeRules, closings)
                    }.flatMapLatest { (settings, workTimeRules, closings) ->
                        val closingsByYear = closings.associateBy { it.year }
                        val selectedYearContextFlow = observeYearContext.observeForFlextime(
                            targetYear = date.year,
                            settings = settings,
                            closingsByYear = closingsByYear,
                            workTimeRules = workTimeRules
                        )
                        val todayYearContextFlow = if (date.year == today.year) {
                            selectedYearContextFlow
                        } else {
                            observeYearContext.observeForFlextime(
                                targetYear = today.year,
                                settings = settings,
                                closingsByYear = closingsByYear,
                                workTimeRules = workTimeRules
                            )
                        }
                        combine(
                            workDayRepository.getWorkDay(date),
                            getMonthWorkDays(yearMonth),
                            settingsRepository.getQuotaRules(),
                            selectedYearContextFlow,
                            todayYearContextFlow
                        ) { arr ->
                            val workDay = arr[0] as WorkDay?
                            @Suppress("UNCHECKED_CAST")
                            val monthDays = arr[1] as List<WorkDay>
                            @Suppress("UNCHECKED_CAST")
                            val rules = arr[2] as List<com.flex.domain.model.QuotaRule>
                            val selectedYearContext = arr[3] as YearContext
                            val todayYearContext = arr[4] as YearContext
                            val selectedYearSettings = selectedYearContext.effectiveSettings
                            val yearDays = selectedYearContext.flextimeWorkDays
                            val todayYearSettings = todayYearContext.effectiveSettings
                            val currentYearFlextimeDays = todayYearContext.flextimeWorkDays

                            val rule = settingsRepository.getQuotaRuleForMonth(yearMonth, rules)
                            val qPercent = rule?.officeQuotaPercent ?: settings.officeQuotaPercent
                            val qDays = rule?.officeQuotaMinDays ?: settings.officeQuotaMinDays

                            val rawDayType = override ?: workDay?.dayType ?: DayType.WORK
                            val selectedDayType = if (rawDayType == DayType.SPECIAL_VACATION &&
                                checkSpecialVacationEligibility.isBlocked(date, selectedYearSettings)
                            ) {
                                DayType.WORK
                            } else {
                                rawDayType
                            }
                        val isBusinessTrip = selectedDayType == DayType.BUSINESS_TRIP

                        val timeBlocks = workDay?.timeBlocks ?: emptyList()
                        val isRunning = timeBlocks.any { it.endTime == null }
                        val baseDayResult = if (isBusinessTrip) calculateDayWorkTime(timeBlocks, isBusinessTrip = true) else calculateDayWorkTime(timeBlocks)
                        val hasOverlap = checkTimeBlockOverlap(timeBlocks, now = LocalTime.now(clock))
                        val isToday = date == today
                        val now = LocalTime.now(clock)
                        val blocksForCalc = if (isRunning && isToday) {
                            timeBlocks.map { block ->
                                if (block.endTime == null) block.copy(endTime = now) else block
                            }
                        } else {
                            timeBlocks
                        }
                        val initialDayResult = if (isRunning && isToday) {
                            if (isBusinessTrip) calculateDayWorkTime(blocksForCalc, isBusinessTrip = true) else calculateDayWorkTime(blocksForCalc)
                        } else {
                            baseDayResult
                        }
                        val initialLiveDelta = if (isRunning && isToday) {
                            initialDayResult.netMinutes - baseDayResult.netMinutes
                        } else {
                            0L
                        }
                        val breakCheckResult = if (settings.breakWarningEnabled) {
                            if (isBusinessTrip) checkBreakViolation(blocksForCalc, now = LocalTime.now(clock), isBusinessTrip = true)
                            else checkBreakViolation(blocksForCalc, now = LocalTime.now(clock))
                        } else {
                            BreakCheckResult(emptyList(), skipped = false)
                        }
                        // Exclude planned days from calculations in current month.
                        // Also exclude today if it's a WORK or BUSINESS_TRIP day with no completed time blocks yet
                        // (running blocks count as 0 min, empty entries from auto-clockin etc.
                        // would wrongly deduct the full daily target before the day is over).
                        fun hasCompletedBlocks(day: WorkDay) = day.timeBlocks.any { it.endTime != null }
                        val actualMonthDays = monthDays.filter { !it.isPlanned }.mapNotNull { day ->
                            val resolved = if (day.date == today && workDay != null && date == today) workDay else day
                            if (resolved.date == today && resolved.dayType.isWorkLike && !hasCompletedBlocks(resolved)) null
                            else resolved
                        }

                        // Cumulative flextime: all year's actual days (not planned), with today replaced
                        val actualYearDays = currentYearFlextimeDays.filter { !it.isPlanned }.mapNotNull { day ->
                            val resolved = if (day.date == today && workDay != null && date == today) workDay else day
                            if (resolved.date == today && resolved.dayType.isWorkLike && !hasCompletedBlocks(resolved)) null
                            else resolved
                        }
                        val baseYDays = yearDays.filter { !it.isPlanned && it.date.isBefore(date) }
                        val baseFlextime = calculateFlextime(baseYDays, selectedYearSettings, yearMonth, workTimeRules)
                        // Monthly sums start from the overtime balance at the beginning of the month
                        val monthStartOvertime = calculateFlextime.overtimeBalanceAtStart(yearDays, selectedYearSettings, yearMonth, workTimeRules)
                        liveSnapshot = LiveCalculationSnapshot(
                            workTimeRules = workTimeRules,
                            monthDays = monthDays,
                            yearDays = currentYearFlextimeDays,
                            monthStartOvertime = monthStartOvertime,
                            todayYearSettings = todayYearSettings
                        )
                        val monthSettings = selectedYearSettings.copy(initialOvertimeMinutes = monthStartOvertime.toInt())

                        val (flextime, monthlyFlextime, liveFlextime, liveMonthlyFlextime) = if (isRunning && isToday) {
                            val todayWithNow = (workDay ?: WorkDay(date = today, location = workDay?.location ?: WorkLocation.OFFICE, dayType = selectedDayType))
                                .copy(dayType = selectedDayType, timeBlocks = blocksForCalc)
                            val liveMDays = monthDays.filter { !it.isPlanned && it.date != today } + listOf(todayWithNow)
                            val liveYDays = currentYearFlextimeDays.filter { !it.isPlanned && it.date != today } + listOf(todayWithNow)
                            val baseMDays = monthDays.filter { !it.isPlanned && it.date.isBefore(today) }
                            listOf(
                                baseFlextime,
                                calculateFlextime(baseMDays, monthSettings, yearMonth, workTimeRules),
                                calculateFlextime(liveYDays, todayYearSettings, todayYearMonth, workTimeRules),
                                calculateFlextime(liveMDays, monthSettings, yearMonth, workTimeRules)
                            )
                        } else {
                            listOf(
                                calculateFlextime(actualYearDays, todayYearSettings, todayYearMonth, workTimeRules),
                                calculateFlextime(actualMonthDays, monthSettings, yearMonth, workTimeRules),
                                null,
                                null
                            )
                        }

                        val daysThroughSelectedDate = yearDays.filter { !it.isPlanned && !it.date.isAfter(date) }.mapNotNull { day ->
                            val resolved = if (day.date == today && workDay != null && date == today) workDay else day
                            if (resolved.date == today && resolved.dayType.isWorkLike && !hasCompletedBlocks(resolved)) null
                            else resolved
                        }
                        val selectedDateFlextime = if (date == today) {
                            if (isRunning) liveFlextime ?: baseFlextime else flextime ?: FlextimeBalance()
                        } else {
                            calculateFlextime(daysThroughSelectedDate, selectedYearSettings, yearMonth, workTimeRules)
                        }

                        val quota = calculateQuota(actualMonthDays, settings, yearMonth, qPercent, qDays, workTimeRules)
                        val officeMin = quota.officeMinutes
                        val requiredMin = quota.requiredOfficeMinutes

                        val ruleForDate = settingsRepository.getWorkTimeRuleForDate(date, workTimeRules)
                        val dailyTarget = getDailyWorkTargetMinutes(
                            date,
                            selectedDayType,
                            settings.dailyWorkMinutes,
                            ruleForDate
                        )

                        Pair(
                            HomeUiState(
                                today = today,
                                selectedDate = date,
                                now = now,
                                workDay = workDay,
                                timeBlocks = timeBlocks,
                                isClockRunning = isRunning,
                                selectedLocation = if (isBusinessTrip) {
                                    WorkLocation.OFFICE
                                } else {
                                    workDay?.location ?: WorkLocation.OFFICE
                                },
                                selectedDayType = selectedDayType,
                                dayWorkTime = initialDayResult,
                                baseDayNetMinutes = baseDayResult.netMinutes,
                                liveFlextimeDelta = initialLiveDelta,
                                flextimeBalance = flextime ?: FlextimeBalance(),
                                baseFlextimeBalance = baseFlextime,
                                availableOvertimeMinutes = baseFlextime.overtimeMinutes,
                                selectedDateFlextimeBalance = selectedDateFlextime,
                                monthlyFlextimeBalance = monthlyFlextime ?: FlextimeBalance(),
                                liveFlextimeBalance = liveFlextime,
                                liveMonthlyFlextimeBalance = liveMonthlyFlextime,
                                quotaStatus = quota,
                                settings = settings,
                                effectiveQuotaPercent = qPercent,
                                effectiveQuotaMinDays = qDays,
                                officeMinutes = officeMin,
                                requiredOfficeMinutes = requiredMin,
                                breakCheckResult = breakCheckResult,
                                hasTimeBlockOverlap = hasOverlap,
                                dailyTargetMinutes = dailyTarget,
                                overtimeDayTargetMinutes = if (hasDailyWorkTarget(date, settings.dailyWorkMinutes, ruleForDate)) {
                                    ruleForDate?.dailyWorkMinutes ?: settings.dailyWorkMinutes
                                } else {
                                    0
                                },
                                isSpecialVacationPaidOut = selectedYearSettings.specialVacationPaidOut
                            ),
                            workTimeRules
                        )
                    }
                    }
                }
                .collect { (state, rules) ->
                    val wasRunning = _uiState.value.isClockRunning
                    val projected = computeProjectedEndTime(state, rules)
                    _uiState.update { state.copy(projectedEndTime = projected) }
                    _remainingMinutes.value = computeRemainingMinutes(state, rules)
                    checkPermissions(state.settings)
                    // Restart service if clocked in and it was just loaded (first emission)
                    if (!wasRunning && state.isClockRunning && state.settings.workTimerNotificationEnabled) {
                        workSessionCoordinator.startWorkTimerIfEnabled(state.settings)
                    }
                }
        }
    }

    fun autoBookPlannedDays() {
        val today = LocalDate.now(clock)
        if (lastAutoBookedDate == today) return
        lastAutoBookedDate = today
        viewModelScope.launch {
            autoBookPlannedDaysUseCase(today)
        }
    }

    fun onResume() {
        val today = LocalDate.now(clock)
        if (today != lastKnownToday) {
            val previousToday = lastKnownToday
            lastKnownToday = today
            if (_selectedDate.value == previousToday) {
                _selectedDate.value = today
            } else {
                refreshFlextimeData()
            }
        }
        checkPermissions()
        autoBookPlannedDays()
        updateLiveWorkTime()
    }

    fun checkPermissions(settings: Settings = _uiState.value.settings) {
        val issues = permissionStatusChecker.checkIssues(settings)
        _uiState.update { it.copy(permissionIssues = issues) }
    }

    fun goToPreviousDay() {
        _localDayTypeOverride.value = null
        _selectedDate.update { it.minusDays(1) }
    }

    fun goToNextDay() {
        _localDayTypeOverride.value = null
        _selectedDate.update { it.plusDays(1) }
    }

    fun goToToday() {
        _localDayTypeOverride.value = null
        _selectedDate.value = LocalDate.now(clock)
    }

    fun navigateToDate(date: LocalDate) {
        _localDayTypeOverride.value = null
        _selectedDate.value = date
    }

    private fun isBusinessTrip(
        state: HomeUiState = _uiState.value,
        dayType: DayType = state.selectedDayType
    ): Boolean = dayType == DayType.BUSINESS_TRIP || state.workDay?.dayType == DayType.BUSINESS_TRIP

    fun clockIn() {
        viewModelScope.launch {
            val state = _uiState.value
            if (PublicHolidays.isHoliday(state.selectedDate)) return@launch
            val now = LocalTime.now(clock).withSecond(0).withNano(0)
            val targetDayType = when {
                state.selectedDayType.isWorkLike -> state.selectedDayType
                state.workDay != null -> state.workDay.dayType
                else -> DayType.WORK
            }
            val isBT = targetDayType == DayType.BUSINESS_TRIP
            val effectiveLocation = if (isBT) WorkLocation.OFFICE else state.selectedLocation

            val workDayId = if (state.workDay == null) {
                workDayRepository.saveWorkDay(
                    WorkDay(
                        date = state.selectedDate,
                        location = effectiveLocation,
                        dayType = targetDayType
                    )
                )
            } else {
                val needsUpdate = state.workDay.isPlanned ||
                    state.workDay.dayType != targetDayType ||
                    state.workDay.location != effectiveLocation
                if (needsUpdate) {
                    workDayRepository.saveWorkDay(
                        state.workDay.copy(
                            isPlanned = false,
                            dayType = targetDayType,
                            location = effectiveLocation
                        )
                    )
                }
                if (state.workDay.isPlanned) {
                    state.workDay.timeBlocks.forEach { workDayRepository.deleteTimeBlock(it) }
                }
                state.workDay.id
            }

            workDayRepository.saveTimeBlock(
                TimeBlock(workDayId = workDayId, startTime = now, location = effectiveLocation)
            )
            workSessionCoordinator.syncSystemState(
                isRunning = true,
                isPaused = false,
                runningBlockStartTime = now,
                isBusinessTrip = isBT,
                settings = state.settings
            )
            _localDayTypeOverride.value = null
        }
    }

    fun clockOut() {
        viewModelScope.launch {
            val state = _uiState.value
            val runningBlock = state.timeBlocks.find { it.endTime == null } ?: return@launch
            if (state.selectedDate == LocalDate.now(clock)) {
                workSessionCoordinator.clockOut()
            } else {
                val now = LocalTime.now(clock).withSecond(0).withNano(0)
                workDayRepository.saveTimeBlock(
                    runningBlock.copy(endTime = now)
                )
                workSessionCoordinator.syncSystemState(isRunning = false, isPaused = false)
            }
        }
    }

    fun setLocation(location: WorkLocation) {
        viewModelScope.launch {
            val state = _uiState.value
            if (PublicHolidays.isHoliday(state.selectedDate) || isBusinessTrip(state)) return@launch
            _uiState.update { it.copy(selectedLocation = location) }
            _uiState.value.workDay?.let { workDay ->
                workDayRepository.saveWorkDay(workDay.copy(location = location))
            }
        }
    }

    private fun isDayTypeSelectionBlocked(dayType: DayType, state: HomeUiState): Boolean {
        val holidayBlocked = PublicHolidays.isHoliday(state.selectedDate)
        val specialVacationBlocked = dayType == DayType.SPECIAL_VACATION &&
            checkSpecialVacationEligibility.isBlocked(state.selectedDate, state.isSpecialVacationPaidOut)
        val overtimeBlocked = dayType == DayType.OVERTIME_DAY && state.isOvertimeDayBlocked
        return holidayBlocked || specialVacationBlocked || overtimeBlocked
    }

    fun setDayType(dayType: DayType) {
        if (isDayTypeSelectionBlocked(dayType, _uiState.value)) return
        _localDayTypeOverride.value = dayType
    }

    fun saveManualEntry(startTime: LocalTime, endTime: LocalTime, location: WorkLocation) {
        viewModelScope.launch {
            val state = _uiState.value
            if (PublicHolidays.isHoliday(state.selectedDate)) return@launch
            val isPaidOutBlocked = checkSpecialVacationEligibility.isBlocked(state.selectedDate, state.isSpecialVacationPaidOut)
            val targetDayType = if (state.selectedDayType == DayType.SPECIAL_VACATION && isPaidOutBlocked) {
                DayType.WORK
            } else {
                state.selectedDayType
            }
            val isBT = targetDayType == DayType.BUSINESS_TRIP
            val effectiveLocation = if (isBT) WorkLocation.OFFICE else location
            val effectiveDayLocation = if (isBT) WorkLocation.OFFICE else state.selectedLocation

            val workDayId = if (state.workDay == null) {
                workDayRepository.saveWorkDay(
                    WorkDay(
                        date = state.selectedDate,
                        location = effectiveDayLocation,
                        dayType = targetDayType
                    )
                )
            } else {
                val needsUpdate = state.workDay.isPlanned ||
                    state.workDay.dayType != targetDayType ||
                    state.workDay.location != effectiveDayLocation
                if (needsUpdate) {
                    workDayRepository.saveWorkDay(
                        state.workDay.copy(
                            isPlanned = false,
                            dayType = targetDayType,
                            location = effectiveDayLocation
                        )
                    )
                }
                if (state.workDay.isPlanned) {
                    state.workDay.timeBlocks.forEach { workDayRepository.deleteTimeBlock(it) }
                }
                state.workDay.id
            }

            workDayRepository.saveTimeBlock(
                TimeBlock(workDayId = workDayId, startTime = startTime, endTime = endTime, location = effectiveLocation)
            )
            _localDayTypeOverride.value = null
        }
    }

    fun saveDurationEntry(totalMinutes: Int, location: WorkLocation) {
        viewModelScope.launch {
            val state = _uiState.value
            if (PublicHolidays.isHoliday(state.selectedDate)) return@launch
            val targetDayType = if (state.selectedDayType == DayType.SPECIAL_VACATION &&
                checkSpecialVacationEligibility.isBlocked(state.selectedDate, state.isSpecialVacationPaidOut)
            ) {
                DayType.WORK
            } else {
                state.selectedDayType
            }
            val start = state.settings.defaultStartTime
            val end = start.plusMinutes(totalMinutes.toLong())
            val isBT = targetDayType == DayType.BUSINESS_TRIP
            val effectiveLocation = if (isBT) WorkLocation.OFFICE else location
            val effectiveDayLocation = if (isBT) WorkLocation.OFFICE else state.selectedLocation

            val workDayId = if (state.workDay == null) {
                workDayRepository.saveWorkDay(
                    WorkDay(
                        date = state.selectedDate,
                        location = effectiveDayLocation,
                        dayType = targetDayType
                    )
                )
            } else {
                val needsUpdate = state.workDay.isPlanned ||
                    state.workDay.dayType != targetDayType ||
                    state.workDay.location != effectiveDayLocation
                if (needsUpdate) {
                    workDayRepository.saveWorkDay(
                        state.workDay.copy(
                            isPlanned = false,
                            dayType = targetDayType,
                            location = effectiveDayLocation
                        )
                    )
                }
                if (state.workDay.isPlanned) {
                    state.workDay.timeBlocks.forEach { workDayRepository.deleteTimeBlock(it) }
                }
                state.workDay.id
            }

            workDayRepository.saveTimeBlock(
                TimeBlock(workDayId = workDayId, startTime = start, endTime = end, isDuration = true, location = effectiveLocation)
            )
            _localDayTypeOverride.value = null
        }
    }

    fun updateTimeBlock(
        block: TimeBlock,
        startTime: LocalTime,
        endTime: LocalTime?,
        location: WorkLocation,
        isDuration: Boolean = block.isDuration
    ) {
        viewModelScope.launch {
            val state = _uiState.value
            val targetDate = state.workDay?.date ?: state.selectedDate
            if (PublicHolidays.isHoliday(targetDate)) return@launch
            val wasRunning = block.endTime == null
            val isNowRunning = endTime == null
            val workDay = state.workDay
            val isBT = isBusinessTrip(state)
            val effectiveLocation = if (isBT) WorkLocation.OFFICE else location
            if (workDay != null && workDay.isPlanned) {
                workDayRepository.saveWorkDay(workDay.copy(isPlanned = false, location = effectiveLocation))
                workDay.timeBlocks.filter { it.id != block.id && it.isDuration }.forEach {
                    workDayRepository.deleteTimeBlock(it)
                }
            }
            workDayRepository.saveTimeBlock(
                block.copy(startTime = startTime, endTime = endTime, location = effectiveLocation, isDuration = isDuration)
            )
            if (wasRunning && !isNowRunning) {
                workSessionCoordinator.syncSystemState(isRunning = false, isPaused = false)
            } else if (isNowRunning) {
                workSessionCoordinator.syncSystemState(
                    isRunning = true,
                    isPaused = false,
                    runningBlockStartTime = startTime,
                    isBusinessTrip = isBT,
                    settings = _uiState.value.settings
                )
            }
        }
    }

    fun toggleTimeBlockLocation(block: TimeBlock) {
        if (PublicHolidays.isHoliday(_uiState.value.selectedDate) || isBusinessTrip()) return
        val newLocation = if (block.location == WorkLocation.OFFICE) WorkLocation.HOME_OFFICE else WorkLocation.OFFICE
        val wasRunning = block.endTime == null
        viewModelScope.launch {
            workDayRepository.saveTimeBlock(block.copy(location = newLocation))
            val currentWorkDay = _uiState.value.workDay
            if (currentWorkDay != null && (wasRunning || currentWorkDay.timeBlocks.size <= 1)) {
                workDayRepository.saveWorkDay(currentWorkDay.copy(location = newLocation))
            }
            if (wasRunning) {
                _uiState.update { it.copy(selectedLocation = newLocation) }
                workSessionCoordinator.syncSystemState(
                    isRunning = true,
                    isPaused = false,
                    runningBlockStartTime = block.startTime,
                    isBusinessTrip = false,
                    settings = _uiState.value.settings
                )
            }
        }
    }


    fun bookTimeBlock(
        block: TimeBlock,
        startTime: LocalTime,
        endTime: LocalTime?,
        location: WorkLocation,
        isDuration: Boolean = block.isDuration
    ) {
        updateTimeBlock(block, startTime, endTime, location, isDuration)
    }

    fun unplanWorkDay() {
        viewModelScope.launch {
            val workDay = _uiState.value.workDay ?: return@launch
            workDayRepository.saveWorkDay(workDay.copy(isPlanned = false))
        }
    }

    fun deleteTimeBlock(timeBlock: TimeBlock) {
        viewModelScope.launch {
            val isRunning = timeBlock.endTime == null
            val workDay = _uiState.value.workDay
            val isLastBlock = workDay != null && workDay.timeBlocks.all { it.id == timeBlock.id }
            workDayRepository.deleteTimeBlock(timeBlock)
            if (isLastBlock) {
                workDayRepository.deleteWorkDay(workDay)
            }
            if (isRunning) {
                workSessionCoordinator.syncSystemState(isRunning = false, isPaused = false)
            }
            _undoEvent.emit(UndoEvent("Block gelöscht") {
                if (isLastBlock) {
                    val newId = workDayRepository.saveWorkDay(workDay.copy(id = 0L))
                    workDayRepository.saveTimeBlock(timeBlock.copy(id = 0L, workDayId = newId))
                } else {
                    workDayRepository.saveTimeBlock(timeBlock.copy(id = 0L))
                }
                if (isRunning) {
                    val state = _uiState.value
                    workSessionCoordinator.syncSystemState(
                        isRunning = true,
                        isPaused = false,
                        runningBlockStartTime = timeBlock.startTime,
                        isBusinessTrip = state.selectedDayType == DayType.BUSINESS_TRIP,
                        settings = state.settings
                    )
                }
            })
        }
    }

    fun saveDayType(dayType: DayType) {
        val state = _uiState.value
        if (isDayTypeSelectionBlocked(dayType, state)) return
        viewModelScope.launch {
            val isBT = dayType == DayType.BUSINESS_TRIP
            val effectiveLoc = if (isBT) WorkLocation.OFFICE else state.selectedLocation
            val existing = state.workDay
            if (existing != null && existing.timeBlocks.isEmpty() && dayType == DayType.WORK) {
                workDayRepository.deleteWorkDay(existing)
                _localDayTypeOverride.value = null
                return@launch
            }
            val updated = if (existing != null) {
                existing.copy(dayType = dayType, location = effectiveLoc, isPlanned = false)
            } else {
                WorkDay(
                    id = 0,
                    date = state.selectedDate,
                    location = effectiveLoc,
                    dayType = dayType,
                    isPlanned = false
                )
            }
            workDayRepository.saveWorkDay(updated)
            if (isBT && existing != null) {
                existing.timeBlocks.forEach { block ->
                    if (block.location != WorkLocation.OFFICE) {
                        workDayRepository.saveTimeBlock(block.copy(location = WorkLocation.OFFICE))
                    }
                }
            }
            if (state.isClockRunning) {
                val runningBlock = state.timeBlocks.find { it.endTime == null }
                workSessionCoordinator.syncSystemState(
                    isRunning = true,
                    isPaused = false,
                    runningBlockStartTime = runningBlock?.startTime,
                    isBusinessTrip = isBT,
                    settings = state.settings
                )
            }
            _localDayTypeOverride.value = null
        }
    }

    fun deleteDay() {
        viewModelScope.launch {
            val workDay = _uiState.value.workDay ?: return@launch
            val wasRunning = workDay.timeBlocks.any { it.endTime == null }
            workDay.timeBlocks.forEach { workDayRepository.deleteTimeBlock(it) }
            workDayRepository.deleteWorkDay(workDay)
            if (wasRunning) {
                workSessionCoordinator.syncSystemState(isRunning = false, isPaused = false)
            }
            _localDayTypeOverride.value = null
        }
    }

    fun refreshFlextimeData() {
        _refreshTrigger.update { it + 1 }
    }
}
