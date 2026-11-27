package com.flex.bdd.viewmodel

import android.content.Context
import com.flex.data.backup.BackupPreferences
import com.flex.data.local.WhatsNewPreferences
import com.flex.domain.events.DataChangeEventBus
import com.flex.domain.events.UndoEvent
import com.flex.domain.model.BreakCheckResult
import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.domain.model.QuotaStatus
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.AutoBookPlannedDaysUseCase
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.flex.domain.usecase.CalculateQuotaUseCase
import com.flex.domain.usecase.CheckBreakViolationUseCase
import com.flex.domain.usecase.CheckTimeBlockOverlapUseCase
import com.flex.domain.usecase.DayWorkTimeResult
import com.flex.domain.usecase.GetMonthWorkDaysUseCase
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.automation.WorkSessionCoordinator
import com.flex.ui.home.HomeViewModel
import com.flex.support.TestDates
import com.flex.support.fixedClock
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelBehaviorSpec : BehaviorSpec({

    val testDispatcher = UnconfinedTestDispatcher()

    beforeSpec {
        Dispatchers.setMain(testDispatcher)
    }

    afterSpec {
        Dispatchers.resetMain()
    }

    fun setupDependencies(): Pair<WorkDayRepository, HomeViewModel> {
        val context = mockk<Context>(relaxed = true)
        val workDayRepository = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepository = mockk<SettingsRepository>(relaxed = true)
        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
        val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
        val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
        val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
        val backupPreferences = mockk<BackupPreferences>(relaxed = true)
        val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)
        val checkTimeBlockOverlap = CheckTimeBlockOverlapUseCase()

        every { getSettings() } returns flowOf(Settings())
        every { getMonthWorkDays(any()) } returns flowOf(emptyList())
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(emptyList())
        every { workDayRepository.getWorkDaysForYear(any()) } returns flowOf(emptyList())
        every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { dataChangeEventBus.events } returns MutableSharedFlow()
        every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
        every { checkBreakViolation(any(), any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
        every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
        every { backupPreferences.isAutoBackupEnabled } returns false

        val vm = HomeViewModel(
            workDayRepository = workDayRepository,
            settingsRepository = settingsRepository,
            getMonthWorkDays = getMonthWorkDays,
            getSettings = getSettings,
            calculateDayWorkTime = calculateDayWorkTime,
            calculateFlextime = calculateFlextime,
            calculateQuota = calculateQuota,
            dataChangeEventBus = dataChangeEventBus,
            checkBreakViolation = checkBreakViolation,
            workSessionCoordinator = workSessionCoordinator,
            whatsNewPreferences = whatsNewPreferences,
            permissionStatusChecker = com.flex.ui.home.PermissionStatusChecker(context, backupPreferences),
            autoBookPlannedDaysUseCase = autoBookPlannedDays,
            checkTimeBlockOverlap = checkTimeBlockOverlap,
            clock = fixedClock()
        )
        return Pair(workDayRepository, vm)
    }

    Given("ein noch nicht gestarteter Arbeitstag") {
        val today = TestDates.FRIDAY
        val workDayFlow = MutableStateFlow<WorkDay?>(null)

        val context = mockk<Context>(relaxed = true)
        val workDayRepository = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepository = mockk<SettingsRepository>(relaxed = true)
        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
        val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
        val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
        val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
        val backupPreferences = mockk<BackupPreferences>(relaxed = true)
        val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)

        coEvery { workDayRepository.getWorkDay(today) } returns workDayFlow
        every { getSettings() } returns flowOf(Settings())
        every { getMonthWorkDays(any()) } returns flowOf(emptyList())
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(emptyList())
        every { workDayRepository.getWorkDaysForYear(any()) } returns flowOf(emptyList())
        every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { dataChangeEventBus.events } returns MutableSharedFlow()
        every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
        every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
        every { backupPreferences.isAutoBackupEnabled } returns false

        val viewModel = HomeViewModel(
            workDayRepository, settingsRepository, getMonthWorkDays,
            getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
            dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
            whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
            clock = fixedClock()
        )

        When("der initiale State geladen ist") {
            Then("zeigt der State den heutigen Tag") {
                viewModel.uiState.value.today shouldBe today
            }

            Then("ist die Stempeluhr nicht aktiv") {
                viewModel.uiState.value.isClockRunning.shouldBeFalse()
            }

            Then("sind keine Zeitblöcke vorhanden") {
                viewModel.uiState.value.timeBlocks.shouldBeEmpty()
            }
        }
    }

    Given("ein Nutzer stempelt sich im Büro ein") {
        val today = TestDates.FRIDAY
        val workDayFlow = MutableStateFlow<WorkDay?>(null)
        var currentWorkDay: WorkDay? = null

        val context = mockk<Context>(relaxed = true)
        val workDayRepository = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepository = mockk<SettingsRepository>(relaxed = true)
        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
        val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
        val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
        val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
        val backupPreferences = mockk<BackupPreferences>(relaxed = true)
        val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)

        coEvery { workDayRepository.getWorkDay(today) } returns workDayFlow
        coEvery { workDayRepository.saveWorkDay(any()) } answers {
            val wd = firstArg<WorkDay>()
            val saved = if (wd.id == 0L) wd.copy(id = 1L) else wd
            currentWorkDay = saved
            workDayFlow.value = saved
            saved.id
        }
        coEvery { workDayRepository.saveTimeBlock(any()) } answers {
            val tb = firstArg<TimeBlock>()
            val saved = if (tb.id == 0L) tb.copy(id = 10L) else tb
            val existing = currentWorkDay ?: WorkDay(id = 1L, date = today, location = tb.location)
            val updated = existing.copy(timeBlocks = listOf(saved))
            currentWorkDay = updated
            workDayFlow.value = updated
            saved.id
        }

        every { getSettings() } returns flowOf(Settings())
        every { getMonthWorkDays(any()) } returns flowOf(emptyList())
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(emptyList())
        every { workDayRepository.getWorkDaysForYear(any()) } returns flowOf(emptyList())
        every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { dataChangeEventBus.events } returns MutableSharedFlow()
        every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
        every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
        every { backupPreferences.isAutoBackupEnabled } returns false

        val viewModel = HomeViewModel(
            workDayRepository, settingsRepository, getMonthWorkDays,
            getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
            dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
            whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
            clock = fixedClock()
        )

        When("clockIn mit OFFICE ausgeführt wird") {
            viewModel.setLocation(WorkLocation.OFFICE)
            viewModel.clockIn()

            Then("wird isClockRunning true") {
                viewModel.uiState.value.isClockRunning.shouldBeTrue()
            }

            Then("erscheint ein offener Block mit WorkLocation OFFICE") {
                viewModel.uiState.value.timeBlocks.shouldHaveSize(1)
                val block = viewModel.uiState.value.timeBlocks.first()
                block.endTime.shouldBeNull()
                block.location shouldBe WorkLocation.OFFICE
            }

            Then("wurde der WorkDay im Repository persistiert") {
                coVerify { workDayRepository.saveWorkDay(match { it.location == WorkLocation.OFFICE }) }
            }
        }
    }

    Given("ein laufender Arbeitsblock beim Ausstempeln") {
        val today = TestDates.FRIDAY
        val runningBlock = TimeBlock(id = 10L, workDayId = 1L, startTime = LocalTime.of(9, 0), endTime = null, location = WorkLocation.OFFICE)
        val initialDay = WorkDay(id = 1L, date = today, location = WorkLocation.OFFICE, timeBlocks = listOf(runningBlock))
        val workDayFlow = MutableStateFlow<WorkDay?>(initialDay)
        var currentWorkDay: WorkDay? = initialDay

        val context = mockk<Context>(relaxed = true)
        val workDayRepository = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepository = mockk<SettingsRepository>(relaxed = true)
        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
        val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
        val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
        val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
        val backupPreferences = mockk<BackupPreferences>(relaxed = true)
        val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)

        coEvery { workDayRepository.getWorkDay(today) } returns workDayFlow
        coEvery { workDayRepository.saveTimeBlock(any()) } answers {
            val tb = firstArg<TimeBlock>()
            val updated = currentWorkDay!!.copy(timeBlocks = listOf(tb))
            currentWorkDay = updated
            workDayFlow.value = updated
            tb.id
        }
        coEvery { workSessionCoordinator.clockOut() } answers {
            val day = currentWorkDay!!
            val updated = day.copy(
                timeBlocks = day.timeBlocks.map {
                    if (it.endTime == null) it.copy(endTime = LocalTime.of(16, 0)) else it
                }
            )
            currentWorkDay = updated
            workDayFlow.value = updated
            true
        }

        every { getSettings() } returns flowOf(Settings())
        every { getMonthWorkDays(any()) } returns flowOf(emptyList())
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(emptyList())
        every { workDayRepository.getWorkDaysForYear(any()) } returns flowOf(emptyList())
        every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { dataChangeEventBus.events } returns MutableSharedFlow()
        every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
        every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
        every { backupPreferences.isAutoBackupEnabled } returns false

        val viewModel = HomeViewModel(
            workDayRepository, settingsRepository, getMonthWorkDays,
            getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
            dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
            whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
            clock = fixedClock()
        )

        When("clockOut aufgerufen wird") {
            viewModel.clockOut()

            Then("wird der Block abgeschlossen und isClockRunning wird false") {
                viewModel.uiState.value.isClockRunning.shouldBeFalse()
                val block = viewModel.uiState.value.timeBlocks.first()
                block.endTime.shouldNotBeNull()
            }
        }
    }

    Given("die Erfassung eines manuellen Eintrags") {
        val (workDayRepository, viewModel) = setupDependencies()
        val start = LocalTime.of(8, 30)
        val end = LocalTime.of(16, 30)

        When("saveManualEntry aufgerufen wird") {
            viewModel.saveManualEntry(start, end, WorkLocation.OFFICE)

            Then("wird ein neuer TimeBlock im Repository persistiert") {
                val blockSlot = slot<TimeBlock>()
                coVerify { workDayRepository.saveTimeBlock(capture(blockSlot)) }
                blockSlot.captured.startTime shouldBe start
                blockSlot.captured.endTime shouldBe end
                blockSlot.captured.location shouldBe WorkLocation.OFFICE
                blockSlot.captured.isDuration.shouldBeFalse()
            }
        }
    }

    Given("die Erfassung eines Dauer-Eintrags") {
        val (workDayRepository, viewModel) = setupDependencies()

        When("saveDurationEntry mit 480 Minuten gespeichert wird") {
            viewModel.saveDurationEntry(480, WorkLocation.HOME_OFFICE)

            Then("wird ein TimeBlock mit isDuration = true persistiert") {
                val blockSlot = slot<TimeBlock>()
                coVerify { workDayRepository.saveTimeBlock(capture(blockSlot)) }
                blockSlot.captured.isDuration.shouldBeTrue()
                blockSlot.captured.location shouldBe WorkLocation.HOME_OFFICE
                blockSlot.captured.endTime shouldBe blockSlot.captured.startTime.plusMinutes(480)
            }
        }
    }

    Given("das Löschen eines Zeitblocks mit UndoEvent") {
        val (workDayRepository, viewModel) = setupDependencies()
        val block = TimeBlock(id = 55L, workDayId = 1L, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(12, 0))

        When("deleteTimeBlock ausgeführt wird") {
            var receivedUndoEvent: UndoEvent? = null
            val collectJob = launch(UnconfinedTestDispatcher()) {
                viewModel.undoEvent.collect { receivedUndoEvent = it }
            }

            viewModel.deleteTimeBlock(block)

            Then("wird der Block aus dem Repository gelöscht") {
                coVerify { workDayRepository.deleteTimeBlock(block) }
            }

            Then("wird ein UndoEvent emittiert") {
                receivedUndoEvent.shouldNotBeNull()
                receivedUndoEvent.message shouldBe "Block gelöscht"
            }

            collectJob.cancel()
        }
    }

    Given("das Umschalten des Standorts eines Blocks") {
        val (workDayRepository, viewModel) = setupDependencies()
        val officeBlock = TimeBlock(id = 22L, workDayId = 1L, startTime = LocalTime.of(10, 0), endTime = LocalTime.of(14, 0), location = WorkLocation.OFFICE)

        When("toggleTimeBlockLocation aufgerufen wird") {
            viewModel.toggleTimeBlockLocation(officeBlock)

            Then("wechselt der Standort des Blocks zu HOME_OFFICE") {
                coVerify { workDayRepository.saveTimeBlock(match { it.id == 22L && it.location == WorkLocation.HOME_OFFICE }) }
            }
        }

        When("toggleTimeBlockLocation für HOME_OFFICE aufgerufen wird") {
            val hoBlock = officeBlock.copy(location = WorkLocation.HOME_OFFICE)
            viewModel.toggleTimeBlockLocation(hoBlock)

            Then("wechselt der Standort zurück zu OFFICE") {
                coVerify { workDayRepository.saveTimeBlock(match { it.id == 22L && it.location == WorkLocation.OFFICE }) }
            }
        }
    }

    Given("das Löschen eines Tages") {
        val today = TestDates.FRIDAY
        val block1 = TimeBlock(id = 1L, workDayId = 10L, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(12, 0))
        val block2 = TimeBlock(id = 2L, workDayId = 10L, startTime = LocalTime.of(13, 0), endTime = LocalTime.of(17, 0))
        val workDay = WorkDay(id = 10L, date = today, timeBlocks = listOf(block1, block2))

        val context = mockk<Context>(relaxed = true)
        val workDayRepository = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepository = mockk<SettingsRepository>(relaxed = true)
        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
        val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
        val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
        val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
        val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
        val backupPreferences = mockk<BackupPreferences>(relaxed = true)
        val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)

        coEvery { workDayRepository.getWorkDay(today) } returns flowOf(workDay)
        every { getSettings() } returns flowOf(Settings())
        every { getMonthWorkDays(any()) } returns flowOf(emptyList())
        every { settingsRepository.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepository.getWorkTimeRules() } returns flowOf(emptyList())
        every { workDayRepository.getWorkDaysForYear(any()) } returns flowOf(emptyList())
        every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
        every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { dataChangeEventBus.events } returns MutableSharedFlow()
        every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
        every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
        every { backupPreferences.isAutoBackupEnabled } returns false

        val viewModel = HomeViewModel(
            workDayRepository, settingsRepository, getMonthWorkDays,
            getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
            dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
            whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
            clock = fixedClock()
        )

        When("deleteDay aufgerufen wird") {
            viewModel.deleteDay()

            Then("werden alle Zeitblöcke des Tages gelöscht") {
                coVerify { workDayRepository.deleteTimeBlock(block1) }
                coVerify { workDayRepository.deleteTimeBlock(block2) }
            }

            Then("wird der WorkDay gelöscht") {
                coVerify { workDayRepository.deleteWorkDay(workDay) }
            }
        }
    }

    Given("das Eintragen von Sonderurlaub über den Home-Screen (HomeViewModel)") {
        val dateBeforeDeadline = LocalDate.of(2026, 6, 15)
        val dateAfterDeadline = LocalDate.of(2026, 11, 1)

        When("alle Sonderurlaubstage für das Jahr ausgezahlt wurden") {
            val paidOutSettings = Settings(settingsYear = 2026, specialVacationPaidOut = true)
            val (workDayRepository, viewModel) = setupDependencies()
            // We configure settings with specialVacationPaidOut = true
            val context = mockk<Context>(relaxed = true)
            val settingsRepo = mockk<SettingsRepository>(relaxed = true)
            val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
            val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
            val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
            val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
            val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
            val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
            val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
            val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
            val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
            val backupPreferences = mockk<BackupPreferences>(relaxed = true)
            val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)
            val customRepo = mockk<WorkDayRepository>(relaxed = true)

            every { getSettings() } returns flowOf(paidOutSettings)
            every { getMonthWorkDays(any()) } returns flowOf(emptyList())
            every { settingsRepo.getQuotaRules() } returns flowOf(emptyList())
            every { settingsRepo.getWorkTimeRules() } returns flowOf(emptyList())
            every { customRepo.getWorkDaysForYear(any()) } returns flowOf(emptyList())
            coEvery { customRepo.getWorkDay(any()) } returns flowOf(null)
            every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
            every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
            every { dataChangeEventBus.events } returns MutableSharedFlow()
            every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
            every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
            every { backupPreferences.isAutoBackupEnabled } returns false

            val customVm = HomeViewModel(
                customRepo, settingsRepo, getMonthWorkDays,
                getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
                dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
                whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
                CheckTimeBlockOverlapUseCase(),
                clock = fixedClock()
            )
            customVm.navigateToDate(dateBeforeDeadline)
            customVm.setDayType(DayType.SPECIAL_VACATION)
            customVm.saveDayType(DayType.SPECIAL_VACATION)

            Then("wird kein Sonderurlaub im Repository gespeichert") {
                coVerify(exactly = 0) { customRepo.saveWorkDay(match { it.dayType == DayType.SPECIAL_VACATION }) }
            }

            Then("wird der ausgewählte Tagestyp nicht auf SPECIAL_VACATION gesetzt") {
                customVm.uiState.value.selectedDayType shouldNotBe DayType.SPECIAL_VACATION
            }
        }

        When("der ausgewählte Tag nach dem 31. Oktober liegt") {
            val normalSettings = Settings(settingsYear = 2026, specialVacationPaidOut = false)
            val context = mockk<Context>(relaxed = true)
            val settingsRepo = mockk<SettingsRepository>(relaxed = true)
            val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
            val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
            val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
            val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
            val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
            val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
            val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
            val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
            val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
            val backupPreferences = mockk<BackupPreferences>(relaxed = true)
            val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)
            val customRepo = mockk<WorkDayRepository>(relaxed = true)

            every { getSettings() } returns flowOf(normalSettings)
            every { getMonthWorkDays(any()) } returns flowOf(emptyList())
            every { settingsRepo.getQuotaRules() } returns flowOf(emptyList())
            every { settingsRepo.getWorkTimeRules() } returns flowOf(emptyList())
            every { customRepo.getWorkDaysForYear(any()) } returns flowOf(emptyList())
            coEvery { customRepo.getWorkDay(any()) } returns flowOf(null)
            every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
            every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
            every { dataChangeEventBus.events } returns MutableSharedFlow()
            every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
            every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
            every { backupPreferences.isAutoBackupEnabled } returns false

            val customVm = HomeViewModel(
                customRepo, settingsRepo, getMonthWorkDays,
                getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
                dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
                whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
                CheckTimeBlockOverlapUseCase(),
                clock = fixedClock()
            )
            customVm.navigateToDate(dateAfterDeadline)
            customVm.setDayType(DayType.SPECIAL_VACATION)
            customVm.saveDayType(DayType.SPECIAL_VACATION)

            Then("wird nach dem 31. Oktober kein Sonderurlaub gespeichert") {
                coVerify(exactly = 0) { customRepo.saveWorkDay(match { it.dayType == DayType.SPECIAL_VACATION }) }
            }

            Then("wird der Tagestyp nach dem 31. Oktober nicht auf SPECIAL_VACATION gesetzt") {
                customVm.uiState.value.selectedDayType shouldNotBe DayType.SPECIAL_VACATION
            }
        }

        When("Sonderurlaub nicht ausgezahlt ist und der Tag vor dem 31. Oktober liegt") {
            val normalSettings = Settings(settingsYear = 2026, specialVacationPaidOut = false)
            val context = mockk<Context>(relaxed = true)
            val settingsRepo = mockk<SettingsRepository>(relaxed = true)
            val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
            val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
            val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
            val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
            val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
            val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
            val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
            val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
            val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
            val backupPreferences = mockk<BackupPreferences>(relaxed = true)
            val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)
            val customRepo = mockk<WorkDayRepository>(relaxed = true)

            every { getSettings() } returns flowOf(normalSettings)
            every { getMonthWorkDays(any()) } returns flowOf(emptyList())
            every { settingsRepo.getQuotaRules() } returns flowOf(emptyList())
            every { settingsRepo.getWorkTimeRules() } returns flowOf(emptyList())
            every { customRepo.getWorkDaysForYear(any()) } returns flowOf(emptyList())
            coEvery { customRepo.getWorkDay(any()) } returns flowOf(null)
            every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance()
            every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
            every { dataChangeEventBus.events } returns MutableSharedFlow()
            every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
            every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
            every { backupPreferences.isAutoBackupEnabled } returns false

            val customVm = HomeViewModel(
                customRepo, settingsRepo, getMonthWorkDays,
                getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
                dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
                whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
                CheckTimeBlockOverlapUseCase(),
                clock = fixedClock()
            )
            customVm.navigateToDate(dateBeforeDeadline)
            customVm.setDayType(DayType.SPECIAL_VACATION)
            customVm.saveDayType(DayType.SPECIAL_VACATION)

            Then("wird der Sonderurlaub wie gewohnt im Repository gespeichert") {
                coVerify { customRepo.saveWorkDay(match { it.dayType == DayType.SPECIAL_VACATION && it.date == dateBeforeDeadline }) }
            }
        }
    }

    Given("das Eintragen eines Überstundentags über den Home-Screen (HomeViewModel)") {
        val date = LocalDate.of(2026, 6, 15)

        fun buildViewModel(repo: WorkDayRepository, overtimeMinutes: Long): HomeViewModel {
            val context = mockk<Context>(relaxed = true)
            val settingsRepo = mockk<SettingsRepository>(relaxed = true)
            val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
            val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
            val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
            val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
            val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
            val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
            val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
            val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
            val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
            val backupPreferences = mockk<BackupPreferences>(relaxed = true)
            val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)

            every { getSettings() } returns flowOf(Settings(settingsYear = 2026))
            every { getMonthWorkDays(any()) } returns flowOf(emptyList())
            every { settingsRepo.getQuotaRules() } returns flowOf(emptyList())
            every { settingsRepo.getWorkTimeRules() } returns flowOf(emptyList())
            every { settingsRepo.getWorkTimeRuleForDate(any(), any()) } returns null
            every { repo.getWorkDaysForYear(any()) } returns flowOf(emptyList())
            coEvery { repo.getWorkDay(any()) } returns flowOf(null)
            every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateFlextime(any(), any(), any(), any()) } returns FlextimeBalance(overtimeMinutes = overtimeMinutes)
            every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
            every { dataChangeEventBus.events } returns MutableSharedFlow()
            every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
            every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
            every { backupPreferences.isAutoBackupEnabled } returns false

            return HomeViewModel(
                repo, settingsRepo, getMonthWorkDays,
                getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
                dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
                whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
                CheckTimeBlockOverlapUseCase(),
                clock = fixedClock()
            )
        }

        When("kein Überstundenguthaben vorhanden ist") {
            val repo = mockk<WorkDayRepository>(relaxed = true)
            val vm = buildViewModel(repo, overtimeMinutes = 0)
            vm.navigateToDate(date)
            vm.setDayType(DayType.OVERTIME_DAY)
            vm.saveDayType(DayType.OVERTIME_DAY)

            Then("ist der Überstundentag im UI-State gesperrt") {
                vm.uiState.value.isOvertimeDayBlocked shouldBe true
            }

            Then("wird kein Überstundentag im Repository gespeichert") {
                coVerify(exactly = 0) { repo.saveWorkDay(match { it.dayType == DayType.OVERTIME_DAY }) }
            }

            Then("wird der ausgewählte Tagestyp nicht auf OVERTIME_DAY gesetzt") {
                vm.uiState.value.selectedDayType shouldNotBe DayType.OVERTIME_DAY
            }
        }

        When("ein Überstundenguthaben vorhanden ist") {
            val repo = mockk<WorkDayRepository>(relaxed = true)
            val vm = buildViewModel(repo, overtimeMinutes = 120)
            vm.navigateToDate(date)
            vm.setDayType(DayType.OVERTIME_DAY)
            vm.saveDayType(DayType.OVERTIME_DAY)

            Then("ist der Überstundentag nicht gesperrt") {
                vm.uiState.value.isOvertimeDayBlocked shouldBe false
            }

            Then("werden verbrauchte und verbleibende Überstunden ausgewiesen") {
                vm.uiState.value.overtimeDayTargetMinutes shouldBe 426
                vm.uiState.value.overtimeDayUsedMinutes shouldBe 120
                vm.uiState.value.overtimeDayRemainingMinutes shouldBe 0
            }

            Then("wird der Überstundentag im Repository gespeichert") {
                coVerify { repo.saveWorkDay(match { it.dayType == DayType.OVERTIME_DAY && it.date == date }) }
            }
        }
        When("der Tag kein Tagessoll hat (Samstag)") {
            val repo = mockk<WorkDayRepository>(relaxed = true)
            val vm = buildViewModel(repo, overtimeMinutes = 120)
            val saturday = LocalDate.of(2026, 6, 13)
            vm.navigateToDate(saturday)
            vm.setDayType(DayType.OVERTIME_DAY)
            vm.saveDayType(DayType.OVERTIME_DAY)

            Then("ist der Überstundentag gesperrt und hat kein Tagessoll") {
                vm.uiState.value.overtimeDayTargetMinutes shouldBe 0
                vm.uiState.value.isOvertimeDayBlocked shouldBe true
            }

            Then("wird kein Überstundentag im Repository gespeichert") {
                coVerify(exactly = 0) { repo.saveWorkDay(match { it.dayType == DayType.OVERTIME_DAY }) }
            }
        }
    }

    Given("ein Überstundentag im Folgejahr vor dem Jahreswechsel") {
        val decemberDay = WorkDay(
            date = LocalDate.of(2026, 12, 15),
            location = WorkLocation.HOME_OFFICE,
            dayType = DayType.WORK
        )

        fun buildViewModel(): HomeViewModel {
            val context = mockk<Context>(relaxed = true)
            val repo = mockk<WorkDayRepository>(relaxed = true)
            val settingsRepo = mockk<SettingsRepository>(relaxed = true)
            val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
            val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
            val calculateDayWorkTime = mockk<CalculateDayWorkTimeUseCase>(relaxed = true)
            val calculateFlextime = mockk<CalculateFlextimeUseCase>(relaxed = true)
            val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
            val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
            val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
            val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
            val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
            val backupPreferences = mockk<BackupPreferences>(relaxed = true)
            val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)

            every { getSettings() } returns flowOf(Settings(settingsYear = 2026))
            every { getMonthWorkDays(any()) } returns flowOf(emptyList())
            every { settingsRepo.getQuotaRules() } returns flowOf(emptyList())
            every { settingsRepo.getWorkTimeRules() } returns flowOf(emptyList())
            every { settingsRepo.getWorkTimeRuleForDate(any(), any()) } returns null
            every { repo.getWorkDaysForYear(2026) } returns flowOf(listOf(decemberDay))
            every { repo.getWorkDaysForYear(match { it != 2026 }) } returns flowOf(emptyList())
            coEvery { repo.getWorkDay(any()) } returns flowOf(null)
            every { calculateDayWorkTime(any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateDayWorkTime(any(), any()) } returns DayWorkTimeResult(0, 0, 0, false)
            every { calculateFlextime(any(), any(), any(), any()) } answers {
                if (firstArg<List<WorkDay>>().any { it.date == decemberDay.date }) FlextimeBalance(overtimeMinutes = 600)
                else FlextimeBalance()
            }
            every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
            every { dataChangeEventBus.events } returns MutableSharedFlow()
            every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
            every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
            every { backupPreferences.isAutoBackupEnabled } returns false

            return HomeViewModel(
                repo, settingsRepo, getMonthWorkDays,
                getSettings, calculateDayWorkTime, calculateFlextime, calculateQuota,
                dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
                whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
                CheckTimeBlockOverlapUseCase(),
                clock = fixedClock()
            )
        }

        When("der Tag im Januar liegt") {
            val viewModel = buildViewModel()
            viewModel.navigateToDate(LocalDate.of(2027, 1, 4))

            Then("zählt der Dezember des Vorjahres zum verfügbaren Guthaben") {
                viewModel.uiState.value.availableOvertimeMinutes shouldBe 600
                viewModel.uiState.value.isOvertimeDayBlocked shouldBe false
            }
        }

        When("der Tag im Februar liegt") {
            val viewModel = buildViewModel()
            viewModel.navigateToDate(LocalDate.of(2027, 2, 4))

            Then("zählt der Dezember des Vorjahres zum verfügbaren Guthaben") {
                viewModel.uiState.value.availableOvertimeMinutes shouldBe 600
                viewModel.uiState.value.isOvertimeDayBlocked shouldBe false
            }
        }
    }

    Given("ein HomeViewModel beim Navigieren in ein abgeschlossenes Vorjahr mit YearClosing-Snapshot") {
        val realCalc = CalculateFlextimeUseCase(CalculateDayWorkTimeUseCase())
        val settings2026 = Settings(
            dailyWorkMinutes = 420,
            settingsYear = 2026,
            initialFlextimeMinutes = 360,
            specialVacationPaidOut = false
        )
        val closing2025 = com.flex.domain.model.YearClosing(
            year = 2025,
            annualVacationDays = 30,
            carryOverVacationDays = 4,
            specialVacationDays = 5,
            specialVacationPaidOut = true,
            startFlextimeMinutes = 60,
            startOvertimeMinutes = 0,
            endFlextimeMinutes = 360,
            endOvertimeMinutes = 0,
            usedVacationDays = 20
        )
        val day2025 = WorkDay(
            id = 1L,
            date = LocalDate.of(2025, 3, 3),
            dayType = DayType.BUSINESS_TRIP,
            location = WorkLocation.OFFICE,
            isPlanned = false,
            timeBlocks = listOf(
                TimeBlock(
                    workDayId = 1L,
                    startTime = LocalTime.of(8, 0),
                    endTime = LocalTime.of(20, 0),
                    isDuration = true
                )
            )
        )

        val context = mockk<Context>(relaxed = true)
        val repo = mockk<WorkDayRepository>(relaxed = true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)
        val getMonthWorkDays = mockk<GetMonthWorkDaysUseCase>(relaxed = true)
        val getSettings = mockk<GetSettingsUseCase>(relaxed = true)
        val calculateDayWorkTime = CalculateDayWorkTimeUseCase()
        val calculateQuota = mockk<CalculateQuotaUseCase>(relaxed = true)
        val dataChangeEventBus = mockk<DataChangeEventBus>(relaxed = true)
        val checkBreakViolation = mockk<CheckBreakViolationUseCase>(relaxed = true)
        val workSessionCoordinator = mockk<WorkSessionCoordinator>(relaxed = true)
        val whatsNewPreferences = mockk<WhatsNewPreferences>(relaxed = true)
        val backupPreferences = mockk<BackupPreferences>(relaxed = true)
        val autoBookPlannedDays = mockk<AutoBookPlannedDaysUseCase>(relaxed = true)

        every { getSettings() } returns flowOf(settings2026)
        every { settingsRepo.getYearClosings() } returns flowOf(listOf(closing2025))
        every { settingsRepo.getQuotaRules() } returns flowOf(emptyList())
        every { settingsRepo.getWorkTimeRules() } returns flowOf(emptyList())
        every { getMonthWorkDays(any()) } returns flowOf(emptyList())
        every { repo.getWorkDaysForYear(2025) } returns flowOf(listOf(day2025))
        every { repo.getWorkDaysForYear(match { it != 2025 }) } returns flowOf(emptyList())
        coEvery { repo.getWorkDay(any()) } returns flowOf(null)
        every { calculateQuota(any(), any(), any(), any(), any(), any()) } returns QuotaStatus()
        every { dataChangeEventBus.events } returns MutableSharedFlow()
        every { checkBreakViolation(any(), any()) } returns BreakCheckResult(emptyList(), skipped = false)
        every { whatsNewPreferences.getLastSeenVersionCode() } returns 0
        every { backupPreferences.isAutoBackupEnabled } returns false

        val vm = HomeViewModel(
            repo, settingsRepo, getMonthWorkDays,
            getSettings, calculateDayWorkTime, realCalc, calculateQuota,
            dataChangeEventBus, checkBreakViolation, workSessionCoordinator,
            whatsNewPreferences, com.flex.ui.home.PermissionStatusChecker(context, backupPreferences), autoBookPlannedDays,
            CheckTimeBlockOverlapUseCase(),
            clock = fixedClock()
        )

        When("ein Datum im abgeschlossenen Jahr 2025 ausgewählt wird") {
            vm.navigateToDate(LocalDate.of(2025, 3, 3))

            Then("beträgt der Gleitzeitsaldo Ende des Tages 360 Min ohne Doppelzählung und isSpecialVacationPaidOut ist true") {
                vm.uiState.value.selectedDateFlextimeBalance.totalMinutes shouldBe 360L
                vm.uiState.value.isSpecialVacationPaidOut shouldBe true
            }
        }
    }
})
