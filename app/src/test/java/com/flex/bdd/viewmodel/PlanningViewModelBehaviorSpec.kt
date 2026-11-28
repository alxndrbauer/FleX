package com.flex.bdd.viewmodel

import com.flex.domain.events.UndoEvent
import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.QuotaStatus
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.BuildPrognosisDaysUseCase
import com.flex.domain.model.SyncPlannedDaysResult
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.flex.domain.usecase.CalculateQuotaUseCase
import com.flex.domain.usecase.DayFlextimeDelta
import com.flex.domain.usecase.DayWorkTimeResult
import com.flex.domain.usecase.GetMonthWorkDaysUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.domain.usecase.SyncPlannedDaysWithWorkTimeRuleUseCase
import com.flex.ui.planning.PlanType
import com.flex.ui.planning.PlanningViewModel
import com.flex.support.TestDates
import com.flex.support.fixedClock
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class PlanningViewModelBehaviorSpec : BehaviorSpec({

    val testDispatcher = UnconfinedTestDispatcher()

    beforeSpec {
        Dispatchers.setMain(testDispatcher)
    }

    afterSpec {
        Dispatchers.resetMain()
    }

    fun findFirstWorkday(month: YearMonth): LocalDate {
        return (1..28)
            .map { month.atDay(it) }
            .first { it.dayOfWeek !in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) && !PublicHolidays.isHoliday(it) }
    }

    fun setupPlanningViewModel(
        workDayRepository: WorkDayRepository = mockk(relaxed = true),
        settingsRepository: SettingsRepository = mockk(relaxed = true),
        syncPlannedDaysWithWorkTimeRuleUseCase: SyncPlannedDaysWithWorkTimeRuleUseCase = mockk(relaxed = true),
        monthWorkDays: List<WorkDay> = emptyList(),
        calculateDayWorkTime: CalculateDayWorkTimeUseCase = CalculateDayWorkTimeUseCase(),
        settings: Settings = Settings(dailyWorkMinutes = 420),
        workTimeRules: List<com.flex.domain.model.WorkTimeRule> = emptyList(),
        yearWorkDays: Map<Int, List<WorkDay>> = emptyMap(),
        flextimeBalance: ((List<WorkDay>) -> FlextimeBalance)? = null
    ): Pair<WorkDayRepository, PlanningViewModel> {
        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val buildPrognosisDays = mockk<BuildPrognosisDaysUseCase>(relaxed = true)

        every { getSettings() } returns flowOf(settings)
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(workTimeRules)
        every { settingsRepository.getQuotaRuleForMonth(any(), any()) } returns null
        every { settingsRepository.getWorkTimeRuleForDate(any(), any()) } returns null
        every { workDayRepository.getWorkDaysForYear(any()) } answers { flowOf(yearWorkDays[firstArg<Int>()] ?: emptyList()) }
        every { calculateFlextime(any(), any(), any(), any()) } answers {
            flextimeBalance?.invoke(firstArg()) ?: FlextimeBalance(totalMinutes = 120)
        }
        every { calculateFlextime.calculateDayDelta(any(), any(), any(), any()) } answers {
            val day = firstArg<WorkDay>()
            val availableBefore = thirdArg<Long>()
            val bal = flextimeBalance?.invoke(listOf(day))
            if (bal != null) {
                DayFlextimeDelta(
                    flextimeDeltaMinutes = bal.totalMinutes,
                    overtimeDeltaMinutes = bal.overtimeMinutes - availableBefore
                )
            } else {
                DayFlextimeDelta(0L, 0L)
            }
        }
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { buildPrognosisDays(any(), any(), any(), any()) } answers { secondArg() }
        every { getMonthWorkDays(any()) } returns flowOf(monthWorkDays)
        val realSyncUseCase = SyncPlannedDaysWithWorkTimeRuleUseCase(
            workDayRepository, settingsRepository, getSettings, calculateDayWorkTime
        )
        every { syncPlannedDaysWithWorkTimeRuleUseCase.canSyncPlannedDays(any(), any(), any(), any()) } answers {
            realSyncUseCase.canSyncPlannedDays(firstArg(), secondArg(), thirdArg(), arg(3))
        }
        every { syncPlannedDaysWithWorkTimeRuleUseCase.detectPreviousDailyMinutes(any(), any(), any(), any()) } answers {
            realSyncUseCase.detectPreviousDailyMinutes(firstArg(), secondArg(), thirdArg(), arg(3))
        }

        val vm = PlanningViewModel(
            getMonthWorkDays = getMonthWorkDays,
            getSettings = getSettings,
            workDayRepository = workDayRepository,
            settingsRepository = settingsRepository,
            calculateDayWorkTime = calculateDayWorkTime,
            calculateQuota = calculateQuota,
            calculateFlextime = calculateFlextime,
            buildPrognosisDays = buildPrognosisDays,
            syncPlannedDaysWithWorkTimeRuleUseCase = syncPlannedDaysWithWorkTimeRuleUseCase,
            clock = fixedClock()
        )
        return Pair(workDayRepository, vm)
    }

    Given("ein initialisiertes PlanningViewModel für den Folgemonat") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)
        val plannedWorkDay = WorkDay(
            id = 1L,
            date = nextMonth.atDay(10),
            location = WorkLocation.OFFICE,
            dayType = DayType.WORK,
            isPlanned = true
        )

        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val workDayRepository = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepository = mockk<SettingsRepository>(relaxed = true)
        val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val buildPrognosisDays = mockk<BuildPrognosisDaysUseCase>(relaxed = true)

        val quotaExpected = QuotaStatus(
            officeDays = 8,
            homeOfficeDays = 12,
            officePercent = 40.0,
            percentQuotaMet = true,
            daysQuotaMet = true
        )

        every { getSettings() } returns flowOf(Settings())
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(emptyList())
        every { settingsRepository.getQuotaRuleForMonth(any(), any()) } returns null
        every { settingsRepository.getWorkTimeRuleForDate(any(), any()) } returns null
        every { workDayRepository.getWorkDaysForYear(any()) } returns flowOf(emptyList())
        every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(480, 480, 0, false)
        every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(480, 480, 0, false)
        every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance(totalMinutes = 120)
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns quotaExpected
        every { buildPrognosisDays(any(), any(), any(), any()) } answers { secondArg() }
        every { getMonthWorkDays(nextMonth) } returns flowOf(listOf(plannedWorkDay))
        every { getMonthWorkDays(match { it != nextMonth }) } returns flowOf(emptyList())

        val viewModel = PlanningViewModel(
            getMonthWorkDays, getSettings, workDayRepository, settingsRepository,
            calculateDayWorkTime, calculateQuota, calculateFlextime, buildPrognosisDays,
            mockk(relaxed = true),
            clock = fixedClock()
        )

        When("der State geladen ist") {
            Then("zeigt yearMonth auf den nächsten Monat") {
                viewModel.uiState.value.yearMonth shouldBe nextMonth
            }

            Then("sind die geplanten Tage und die Quotenprognose geladen") {
                viewModel.uiState.value.workDays shouldHaveSize 1
                viewModel.uiState.value.workDays.first().isPlanned.shouldBeTrue()
                viewModel.uiState.value.quotaStatus.officePercent shouldBe 40.0
                viewModel.uiState.value.quotaStatus.percentQuotaMet.shouldBeTrue()
            }

            Then("ist die Gleitzeitprognose vorhanden") {
                viewModel.uiState.value.flextimeBalance.totalMinutes shouldBe 120
            }
        }
    }

    Given("das Planen eines Bürotags (OFFICE)") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)
        val dateOffice = findFirstWorkday(nextMonth)
        val (workDayRepository, viewModel) = setupPlanningViewModel()
        coEvery { workDayRepository.saveWorkDay(any()) } returns 101L

        When("planDay mit PlanType.OFFICE aufgerufen wird") {
            viewModel.setSelectedPlanType(PlanType.OFFICE)
            viewModel.planDay(dateOffice)

            Then("wird ein geplanter WorkDay mit OFFICE und ein TimeBlock gespeichert") {
                val wdSlot = slot<WorkDay>()
                coVerify { workDayRepository.saveWorkDay(capture(wdSlot)) }
                wdSlot.captured.date shouldBe dateOffice
                wdSlot.captured.location shouldBe WorkLocation.OFFICE
                wdSlot.captured.dayType shouldBe DayType.WORK
                wdSlot.captured.isPlanned.shouldBeTrue()

                val tbSlot = slot<TimeBlock>()
                coVerify { workDayRepository.saveTimeBlock(capture(tbSlot)) }
                tbSlot.captured.location shouldBe WorkLocation.OFFICE
                tbSlot.captured.isDuration.shouldBeTrue()
            }
        }
    }

    Given("das Planen eines Home-Office-Tags (HOME_OFFICE)") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)
        val dateHomeOffice = findFirstWorkday(nextMonth)
        val (workDayRepository, viewModel) = setupPlanningViewModel()
        coEvery { workDayRepository.saveWorkDay(any()) } returns 102L

        When("planDay mit PlanType.HOME_OFFICE aufgerufen wird") {
            viewModel.setSelectedPlanType(PlanType.HOME_OFFICE)
            viewModel.planDay(dateHomeOffice)

            Then("wird ein geplanter WorkDay mit HOME_OFFICE und ein TimeBlock gespeichert") {
                val wdSlot = slot<WorkDay>()
                coVerify { workDayRepository.saveWorkDay(capture(wdSlot)) }
                wdSlot.captured.date shouldBe dateHomeOffice
                wdSlot.captured.location shouldBe WorkLocation.HOME_OFFICE
                wdSlot.captured.dayType shouldBe DayType.WORK
                wdSlot.captured.isPlanned.shouldBeTrue()

                val tbSlot = slot<TimeBlock>()
                coVerify { workDayRepository.saveTimeBlock(capture(tbSlot)) }
                tbSlot.captured.location shouldBe WorkLocation.HOME_OFFICE
            }
        }
    }

    Given("das Planen eines Urlaubstags (VACATION)") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)
        val dateVacation = findFirstWorkday(nextMonth)
        val (workDayRepository, viewModel) = setupPlanningViewModel()
        coEvery { workDayRepository.saveWorkDay(any()) } returns 103L

        When("planDay mit PlanType.VACATION aufgerufen wird") {
            viewModel.setSelectedPlanType(PlanType.VACATION)
            viewModel.planDay(dateVacation)

            Then("wird ein geplanter WorkDay mit DayType VACATION ohne TimeBlock gespeichert") {
                val wdSlot = slot<WorkDay>()
                coVerify { workDayRepository.saveWorkDay(capture(wdSlot)) }
                wdSlot.captured.date shouldBe dateVacation
                wdSlot.captured.dayType shouldBe DayType.VACATION
                wdSlot.captured.isPlanned.shouldBeTrue()

                coVerify(exactly = 0) { workDayRepository.saveTimeBlock(any()) }
            }
        }
    }

    Given("das Entfernen eines geplanten Tages") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)
        val plannedDate = findFirstWorkday(nextMonth)
        val plannedWorkDay = WorkDay(
            id = 50L,
            date = plannedDate,
            location = WorkLocation.OFFICE,
            dayType = DayType.WORK,
            isPlanned = true
        )

        val workDaysFlow = MutableStateFlow(listOf(plannedWorkDay))
        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val workDayRepository = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepository = mockk<SettingsRepository>(relaxed = true)
        val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val buildPrognosisDays = mockk<BuildPrognosisDaysUseCase>(relaxed = true)

        every { getSettings() } returns flowOf(Settings())
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(emptyList())
        every { settingsRepository.getQuotaRuleForMonth(any(), any()) } returns null
        every { settingsRepository.getWorkTimeRuleForDate(any(), any()) } returns null
        every { workDayRepository.getWorkDaysForYear(any()) } returns flowOf(emptyList())
        every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { buildPrognosisDays(any(), any(), any(), any()) } answers { secondArg() }
        every { getMonthWorkDays(nextMonth) } returns workDaysFlow

        val viewModel = PlanningViewModel(
            getMonthWorkDays, getSettings, workDayRepository, settingsRepository,
            calculateDayWorkTime, calculateQuota, calculateFlextime, buildPrognosisDays,
            mockk(relaxed = true),
            clock = fixedClock()
        )

        When("removePlan für diesen Tag aufgerufen wird") {
            var receivedUndoEvent: UndoEvent? = null
            val collectJob = launch(UnconfinedTestDispatcher()) {
                viewModel.undoEvent.collect { receivedUndoEvent = it }
            }

            viewModel.removePlan(plannedDate)

            Then("wird der geplante WorkDay aus dem Repository gelöscht") {
                coVerify { workDayRepository.deleteWorkDay(plannedWorkDay) }
            }

            Then("wird ein UndoEvent mit 'Plan entfernt' emittiert") {
                receivedUndoEvent.shouldNotBeNull()
                receivedUndoEvent.message shouldBe "Plan entfernt"
            }

            collectJob.cancel()
        }
    }

    Given("das Anwenden des Standardmonats") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)

        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val workDayRepository = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepository = mockk<SettingsRepository>(relaxed = true)
        val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val buildPrognosisDays = mockk<BuildPrognosisDaysUseCase>(relaxed = true)

        every { getSettings() } returns flowOf(Settings())
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(emptyList())
        every { settingsRepository.getQuotaRuleForMonth(any(), any()) } returns null
        every { settingsRepository.getWorkTimeRuleForDate(any(), any()) } returns null
        every { workDayRepository.getWorkDaysForYear(any()) } returns flowOf(emptyList())
        every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { buildPrognosisDays(any(), any(), any(), any()) } answers { secondArg() }
        every { getMonthWorkDays(any()) } returns flowOf(emptyList())

        val savedWorkDays = mutableListOf<WorkDay>()
        coEvery { workDayRepository.saveWorkDay(capture(savedWorkDays)) } returns 1L

        val viewModel = PlanningViewModel(
            getMonthWorkDays, getSettings, workDayRepository, settingsRepository,
            calculateDayWorkTime, calculateQuota, calculateFlextime, buildPrognosisDays,
            mockk(relaxed = true),
            clock = fixedClock()
        )

        When("applyStandardMonth mit PlanType OFFICE aufgerufen wird") {
            viewModel.applyStandardMonth(PlanType.OFFICE)

            Then("werden alle regulären Werktage des Monats als Büro geplant angelegt") {
                savedWorkDays.shouldHaveSize(
                    (1..nextMonth.lengthOfMonth())
                        .map { nextMonth.atDay(it) }
                        .count { it.dayOfWeek !in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) && !PublicHolidays.isHoliday(it) }
                )
                savedWorkDays.all { it.location == WorkLocation.OFFICE && it.isPlanned }.shouldBeTrue()
            }
        }
    }

    Given("die Monatsübersichten für Folgemonate") {
        val (workDayRepository, viewModel) = setupPlanningViewModel()

        When("der State initialisiert ist") {
            Then("enthält monthSummaries genau 12 Monatsübersichten ab aktuellem Monat") {
                val summaries = viewModel.uiState.value.monthSummaries
                summaries shouldHaveSize 12
                val currentMonth = YearMonth.from(TestDates.FRIDAY)
                summaries.first().yearMonth shouldBe currentMonth
                summaries.last().yearMonth shouldBe currentMonth.plusMonths(11)
            }
        }
    }

    Given("die Synchronisation geplanter Tage mit Arbeitszeitregeln") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)
        val syncUseCase = mockk<SyncPlannedDaysWithWorkTimeRuleUseCase>(relaxed = true)
        val (_, viewModel) = setupPlanningViewModel(
            syncPlannedDaysWithWorkTimeRuleUseCase = syncUseCase
        )

        When("die Anzahl betroffener geplanter Tage abgefragt wird (getAffectedPlannedDaysCount)") {
            coEvery { syncUseCase.countAffectedPlannedDays(nextMonth, nextMonth) } returns 6

            Then("delegiert die Methode an countAffectedPlannedDays mit dem ausgewählten Monat") {
                val count = viewModel.getAffectedPlannedDaysCount()
                count shouldBe 6
                coVerify { syncUseCase.countAffectedPlannedDays(nextMonth, nextMonth) }
            }
        }

        When("syncPlannedDays aufgerufen wird") {
            coEvery {
                syncUseCase.syncMonth(
                    month = nextMonth,
                    removeNonWorkDays = true,
                    previousDailyMinutes = any()
                )
            } returns SyncPlannedDaysResult(
                updatedDaysCount = 4,
                removedDaysCount = 2,
                untouchedCustomDaysCount = 1
            )

            var receivedUndoEvent: UndoEvent? = null
            val collectJob = launch(UnconfinedTestDispatcher()) {
                viewModel.undoEvent.collect { receivedUndoEvent = it }
            }

            viewModel.syncPlannedDays(removeNonWorkDays = true)

            Then("wird syncMonth aufgerufen und ein UndoEvent mit passender Nachricht emittiert") {
                coVerify {
                    syncUseCase.syncMonth(
                        month = nextMonth,
                        removeNonWorkDays = true,
                        previousDailyMinutes = any()
                    )
                }
                receivedUndoEvent.shouldNotBeNull()
                receivedUndoEvent.message shouldBe "4 Tage an Regel angepasst, 2 gelöscht (1 individuelle beibehalten)"
            }

            collectJob.cancel()
        }
    }

    Given("die Prüfung, ob der Sync-Button aktiv sein soll (canSyncPlannedDays)") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)

        When("alle geplanten Tage bereits der aktuellen Arbeitszeit-Regel entsprechen") {
            val matchingDay = WorkDay(
                id = 1L,
                date = nextMonth.atDay(10),
                location = WorkLocation.OFFICE,
                dayType = DayType.WORK,
                isPlanned = true,
                timeBlocks = listOf(TimeBlock(id = 1L, workDayId = 1L, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 0), isDuration = true))
            )
            val rule = com.flex.domain.model.WorkTimeRule(id = 1L, validFrom = nextMonth, dailyWorkMinutes = 480, monthlyWorkMinutes = 9600)
            val (_, vm) = setupPlanningViewModel(
                workTimeRules = listOf(rule),
                monthWorkDays = listOf(matchingDay)
            )

            Then("ist canSyncPlannedDays false (Button bleibt inaktiv)") {
                vm.uiState.value.canSyncPlannedDays shouldBe false
            }
        }

        When("geplante Tage eine veraltete Standard-Arbeitszeit haben") {
            val outdatedDay = WorkDay(
                id = 2L,
                date = nextMonth.atDay(11),
                location = WorkLocation.OFFICE,
                dayType = DayType.WORK,
                isPlanned = true,
                timeBlocks = listOf(TimeBlock(id = 2L, workDayId = 2L, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(15, 0), isDuration = true))
            )
            val rule = com.flex.domain.model.WorkTimeRule(id = 1L, validFrom = nextMonth, dailyWorkMinutes = 480, monthlyWorkMinutes = 9600)

            val (_, vm) = setupPlanningViewModel(
                workTimeRules = listOf(rule),
                monthWorkDays = listOf(outdatedDay),
                settings = Settings(dailyWorkMinutes = 420)
            )

            Then("ist canSyncPlannedDays true (Button wird aktiv)") {
                vm.uiState.value.canSyncPlannedDays shouldBe true
            }
        }
    }

    Given("das Planen eines Überstundentags") {
        val nextMonth = YearMonth.from(TestDates.FRIDAY).plusMonths(1)
        val date = nextMonth.atDay(13)

        When("im Monat kein Überstundenguthaben vorhanden ist") {
            val (_, viewModel) = setupPlanningViewModel()

            Then("wird der Überstundentag nicht angeboten") {
                viewModel.uiState.value.hasOvertimeAvailable shouldBe false
            }

            viewModel.setSelectedPlanType(PlanType.OVERTIME_DAY)

            Then("bleibt der Planungstyp unverändert") {
                viewModel.uiState.value.selectedPlanType shouldBe PlanType.OFFICE
            }
        }

        When("mit Überstundenguthaben vor dem Tag geplant wird") {
            val (workDayRepository, viewModel) = setupPlanningViewModel(
                flextimeBalance = { days ->
                    if (days.size <= 1) FlextimeBalance(overtimeMinutes = 600) else FlextimeBalance()
                }
            )
            coEvery { workDayRepository.saveWorkDay(any()) } returns 101L

            viewModel.setSelectedPlanType(PlanType.OVERTIME_DAY)
            viewModel.planDay(date)

            Then("wird ein geplanter Überstundentag gespeichert") {
                val daySlot = slot<WorkDay>()
                coVerify { workDayRepository.saveWorkDay(capture(daySlot)) }
                daySlot.captured.date shouldBe date
                daySlot.captured.dayType shouldBe DayType.OVERTIME_DAY
                daySlot.captured.isPlanned.shouldBeTrue()
            }

            Then("wird der Überstundentag angeboten und das Guthaben vor dem Tag gemeldet") {
                viewModel.uiState.value.hasOvertimeAvailable shouldBe true
                viewModel.uiState.value.overtimeMinutesBefore(date) shouldBe 600
            }
        }

        When("das Guthaben vor dem Tag bereits aufgebraucht ist") {
            val daysBefore = (1..12).map {
                WorkDay(
                    id = it.toLong(),
                    date = nextMonth.atDay(it),
                    location = WorkLocation.HOME_OFFICE,
                    dayType = DayType.WORK,
                    isPlanned = true
                )
            }
            val (workDayRepository, viewModel) = setupPlanningViewModel(
                monthWorkDays = daysBefore,
                flextimeBalance = { days ->
                    if (days.isEmpty()) FlextimeBalance(overtimeMinutes = 600)
                    else FlextimeBalance(overtimeMinutes = 600 - days.first().date.dayOfMonth * 100L)
                }
            )
            coEvery { workDayRepository.saveWorkDay(any()) } returns 101L
            var message: String? = null
            val collectJob = launch(UnconfinedTestDispatcher()) {
                viewModel.messages.collect { message = it }
            }

            Then("wird das verbrauchte Guthaben vor dem Tag gemeldet") {
                viewModel.uiState.value.overtimeMinutesBefore(date) shouldBe -600
            }

            viewModel.setSelectedPlanType(PlanType.OVERTIME_DAY)
            viewModel.planDay(date)

            Then("wird kein Tag gespeichert") {
                coVerify(exactly = 0) { workDayRepository.saveWorkDay(any()) }
            }

            Then("erklärt eine Meldung die Sperre") {
                message shouldBe "Überstundentag nicht möglich: kein Überstundenguthaben vorhanden"
            }

            collectJob.cancel()
        }

        When("der Vortag das Guthaben vollständig aufbraucht") {
            val target = nextMonth.atDay(14)
            val days = (1..14).map {
                WorkDay(
                    id = it.toLong(),
                    date = nextMonth.atDay(it),
                    location = WorkLocation.HOME_OFFICE,
                    dayType = DayType.WORK,
                    isPlanned = true
                )
            }
            val (workDayRepository, viewModel) = setupPlanningViewModel(
                monthWorkDays = days,
                flextimeBalance = { plannedDays ->
                    when {
                        plannedDays.isEmpty() -> FlextimeBalance(overtimeMinutes = 600)
                        plannedDays.first().date.dayOfMonth == 13 -> FlextimeBalance(overtimeMinutes = 0)
                        else -> FlextimeBalance(overtimeMinutes = 600)
                    }
                }
            )
            coEvery { workDayRepository.saveWorkDay(any()) } returns 101L

            Then("ist vor dem Tag kein Guthaben mehr verfügbar") {
                viewModel.uiState.value.overtimeMinutesBefore(target) shouldBe 0
            }

            viewModel.setSelectedPlanType(PlanType.OVERTIME_DAY)
            viewModel.planDay(target)

            Then("wird kein Tag gespeichert") {
                coVerify(exactly = 0) { workDayRepository.saveWorkDay(any()) }
            }
        }

        When("der Tag kein Tagessoll hat (Samstag)") {
            val saturday = nextMonth.atDay(7)
            val (workDayRepository, viewModel) = setupPlanningViewModel(
                flextimeBalance = { FlextimeBalance(overtimeMinutes = 600) }
            )
            coEvery { workDayRepository.saveWorkDay(any()) } returns 101L
            var message: String? = null
            val collectJob = launch(UnconfinedTestDispatcher()) {
                viewModel.messages.collect { message = it }
            }

            viewModel.setSelectedPlanType(PlanType.OVERTIME_DAY)
            viewModel.planDay(saturday)

            Then("wird kein Tag gespeichert") {
                coVerify(exactly = 0) { workDayRepository.saveWorkDay(any()) }
            }

            Then("erklärt eine Meldung das fehlende Tagessoll") {
                message shouldBe "Überstundentag nicht möglich: an diesem Tag kein Tagessoll"
            }

            collectJob.cancel()
        }
    }

    Given("die Planung liegt im Januar des Folgejahres") {
        val january = YearMonth.of(2027, 1)
        val decemberDay = WorkDay(
            date = LocalDate.of(2026, 12, 15),
            location = WorkLocation.HOME_OFFICE,
            dayType = DayType.WORK
        )
        val (_, viewModel) = setupPlanningViewModel(
            settings = Settings(settingsYear = 2026),
            yearWorkDays = mapOf(2026 to listOf(decemberDay)),
            flextimeBalance = { days ->
                if (days.any { it.date == decemberDay.date }) FlextimeBalance(overtimeMinutes = 600)
                else FlextimeBalance()
            }
        )
        viewModel.navigateToMonth(january)

        Then("ist der Überstundentag im Januar verfügbar") {
            viewModel.uiState.value.hasOvertimeAvailable shouldBe true
            viewModel.uiState.value.overtimeMinutesBefore(january.atDay(4)) shouldBe 600
        }
    }

    Given("die Planung liegt im Februar des Folgejahres") {
        val february = YearMonth.of(2027, 2)
        val decemberDay = WorkDay(
            date = LocalDate.of(2026, 12, 15),
            location = WorkLocation.HOME_OFFICE,
            dayType = DayType.WORK
        )
        val (_, viewModel) = setupPlanningViewModel(
            settings = Settings(settingsYear = 2026),
            yearWorkDays = mapOf(2026 to listOf(decemberDay)),
            flextimeBalance = { days ->
                if (days.any { it.date == decemberDay.date }) FlextimeBalance(overtimeMinutes = 600)
                else FlextimeBalance()
            }
        )
        viewModel.navigateToMonth(february)

        Then("ist der Überstundentag im Februar verfügbar") {
            viewModel.uiState.value.hasOvertimeAvailable shouldBe true
            viewModel.uiState.value.overtimeMinutesBefore(february.atDay(4)) shouldBe 600
        }
    }
})
