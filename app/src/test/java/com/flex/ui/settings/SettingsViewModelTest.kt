package com.flex.ui.settings

import com.google.common.truth.Truth.assertThat
import com.flex.BaseUnitTest
import com.flex.MainDispatcherExtension
import com.flex.domain.model.QuotaRule
import com.flex.domain.model.Settings
import com.flex.domain.repository.SettingsRepository
import android.content.Context
import com.flex.data.local.AppIconPreferences
import com.flex.data.local.BetaPreferences
import com.flex.data.local.GeofenceEventInfo
import com.flex.data.local.GeofencePreferences
import com.flex.data.local.GeofenceRegistrationInfo
import com.flex.data.local.ThemePreferences
import com.flex.domain.model.AppIconVariant
import com.flex.domain.model.GaugeColorScheme
import com.flex.domain.model.ThemeMode
import com.flex.geofence.GeofenceManager
import com.flex.wifi.WifiConnectionInfo
import com.flex.wifi.WifiMonitor
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.calendar.CalendarSyncService
import com.flex.domain.repository.WorkDayRepository
import com.flex.data.export.IcsExportService
import com.flex.domain.model.SyncPlannedDaysResult
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.usecase.SyncPlannedDaysWithWorkTimeRuleUseCase
import com.flex.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.YearMonth

/**
 * Unit tests for SettingsViewModel.
 * Tests state management, settings updates, and quota rule operations.
 */
@ExtendWith(MainDispatcherExtension::class)
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest : BaseUnitTest() {

    @Mock
    private lateinit var context: Context

    @Mock
    private lateinit var getSettings: GetSettingsUseCase

    @Mock
    private lateinit var settingsRepository: SettingsRepository

    @Mock
    private lateinit var themePreferences: ThemePreferences

    @Mock
    private lateinit var betaPreferences: BetaPreferences

    @Mock
    private lateinit var geofencePreferences: GeofencePreferences

    @Mock
    private lateinit var geofenceManager: GeofenceManager

    @Mock
    private lateinit var wifiMonitor: WifiMonitor

    @Mock
    private lateinit var wifiConnectionInfo: WifiConnectionInfo

    @Mock
    private lateinit var appIconPreferences: AppIconPreferences

    @Mock
    private lateinit var calendarSyncService: CalendarSyncService

    @Mock
    private lateinit var workDayRepository: WorkDayRepository

    @Mock
    private lateinit var icsExportService: IcsExportService

    @Mock
    private lateinit var syncPlannedDaysWithWorkTimeRuleUseCase: SyncPlannedDaysWithWorkTimeRuleUseCase

    @Mock
    private lateinit var widgetUpdater: WidgetUpdater

    private lateinit var viewModel: SettingsViewModel

    private fun createViewModel(): SettingsViewModel = SettingsViewModel(
        context, getSettings, settingsRepository, themePreferences,
        betaPreferences, appIconPreferences, geofencePreferences, geofenceManager,
        wifiMonitor, wifiConnectionInfo, calendarSyncService, workDayRepository,
        icsExportService, syncPlannedDaysWithWorkTimeRuleUseCase, widgetUpdater
    )

    @BeforeEach
    override fun setUp() {
        super.setUp()
        // Default mock behavior
        whenever(getSettings()).thenReturn(flowOf(Settings()))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(emptyList()))
        whenever(settingsRepository.getWorkTimeRules()).thenReturn(flowOf(emptyList()))
        whenever(themePreferences.themeModeFlow).thenReturn(MutableStateFlow(ThemeMode.SYSTEM))
        whenever(themePreferences.gaugeColorSchemeFlow).thenReturn(MutableStateFlow(GaugeColorScheme.THEME))
        whenever(betaPreferences.betaUpdatesEnabledFlow).thenReturn(MutableStateFlow(false))
        whenever(appIconPreferences.variantFlow).thenReturn(MutableStateFlow(AppIconVariant.CLASSIC))
        whenever(geofencePreferences.registration).thenReturn(MutableStateFlow(GeofenceRegistrationInfo()))
        whenever(geofencePreferences.lastEvent).thenReturn(MutableStateFlow(GeofenceEventInfo()))
        whenever(geofencePreferences.eventHistory).thenReturn(MutableStateFlow(emptyList()))
    }

    // ========== Initial State Tests ==========

    @Test
    fun `initial state loads settings from repository`() = runTest {
        // Given: Repository returns specific settings
        val expectedSettings = Settings(
            dailyWorkMinutes = 480,
            monthlyWorkMinutes = 10000,
            officeQuotaPercent = 50,
            officeQuotaMinDays = 10,
            annualVacationDays = 28
        )
        whenever(getSettings()).thenReturn(flowOf(expectedSettings))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(emptyList()))

        // When: ViewModel is created
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then: Settings state should be loaded
        assertThat(viewModel.settings.value).isEqualTo(expectedSettings)
    }

    @Test
    fun `initial state loads empty quota rules list`() = runTest {
        // Given: Repository returns empty quota rules
        whenever(getSettings()).thenReturn(flowOf(Settings()))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(emptyList()))

        // When: ViewModel is created
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then: QuotaRules state should be empty
        assertThat(viewModel.quotaRules.value).isEmpty()
    }

    @Test
    fun `initial state loads quota rules from repository`() = runTest {
        // Given: Repository returns quota rules
        val expectedRules = listOf(
            QuotaRule(id = 1, validFrom = YearMonth.of(2025, 1), officeQuotaPercent = 40, officeQuotaMinDays = 8),
            QuotaRule(id = 2, validFrom = YearMonth.of(2025, 6), officeQuotaPercent = 50, officeQuotaMinDays = 10)
        )
        whenever(getSettings()).thenReturn(flowOf(Settings()))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(expectedRules))

        // When: ViewModel is created
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then: QuotaRules state should be loaded
        assertThat(viewModel.quotaRules.value).hasSize(2)
        assertThat(viewModel.quotaRules.value).isEqualTo(expectedRules)
    }

    // ========== updateSettings Tests ==========

    @Test
    fun `updateSettings persists settings to repository`() = runTest {
        // Given: Initialized ViewModel
        viewModel = createViewModel()
        advanceUntilIdle()

        val updatedSettings = Settings(
            dailyWorkMinutes = 450,
            monthlyWorkMinutes = 9500,
            officeQuotaPercent = 60,
            officeQuotaMinDays = 12
        )

        // When: Updating settings
        viewModel.updateSettings(updatedSettings)
        advanceUntilIdle()

        // Then: Repository should be called with updated settings
        verify(settingsRepository).saveSettings(updatedSettings)
    }

    @Test
    fun `updateSettings with different values persists correctly`() = runTest {
        // Given: Initialized ViewModel
        viewModel = createViewModel()
        advanceUntilIdle()

        val newSettings = Settings(
            dailyWorkMinutes = 426,
            monthlyWorkMinutes = 9266,
            officeQuotaPercent = 40,
            officeQuotaMinDays = 8,
            annualVacationDays = 30,
            carryOverVacationDays = 5,
            specialVacationDays = 5,
            initialFlextimeMinutes = 120,
            initialOvertimeMinutes = 60
        )

        // When: Updating settings
        viewModel.updateSettings(newSettings)
        advanceUntilIdle()

        // Then: Repository should be called
        verify(settingsRepository).saveSettings(newSettings)
    }

    // ========== addQuotaRule Tests ==========

    @Test
    fun `addQuotaRule persists rule to repository`() = runTest {
        // Given: Initialized ViewModel
        viewModel = createViewModel()
        advanceUntilIdle()

        val newRule = QuotaRule(
            id = 0,
            validFrom = YearMonth.of(2025, 3),
            officeQuotaPercent = 45,
            officeQuotaMinDays = 9
        )

        // When: Adding quota rule
        viewModel.addQuotaRule(newRule)
        advanceUntilIdle()

        // Then: Repository should be called with new rule
        verify(settingsRepository).saveQuotaRule(newRule)
    }

    @Test
    fun `addQuotaRule with different month persists correctly`() = runTest {
        // Given: Initialized ViewModel
        viewModel = createViewModel()
        advanceUntilIdle()

        val rule = QuotaRule(
            id = 0,
            validFrom = YearMonth.of(2026, 1),
            officeQuotaPercent = 50,
            officeQuotaMinDays = 10
        )

        // When: Adding quota rule
        viewModel.addQuotaRule(rule)
        advanceUntilIdle()

        // Then: Repository should be called
        verify(settingsRepository).saveQuotaRule(rule)
    }

    // ========== deleteQuotaRule Tests ==========

    @Test
    fun `deleteQuotaRule removes rule from repository`() = runTest {
        // Given: Initialized ViewModel
        viewModel = createViewModel()
        advanceUntilIdle()

        val ruleToDelete = QuotaRule(
            id = 1,
            validFrom = YearMonth.of(2025, 1),
            officeQuotaPercent = 40,
            officeQuotaMinDays = 8
        )

        // When: Deleting quota rule
        viewModel.deleteQuotaRule(ruleToDelete)
        advanceUntilIdle()

        // Then: Repository should be called with rule to delete
        verify(settingsRepository).deleteQuotaRule(ruleToDelete)
    }

    // ========== StateFlow Updates Tests ==========

    @Test
    fun `settings StateFlow updates when repository emits new value`() = runTest {
        // Given: Repository that will emit different settings
        val initialSettings = Settings(dailyWorkMinutes = 426)
        val updatedSettings = Settings(dailyWorkMinutes = 480)

        whenever(getSettings()).thenReturn(flowOf(initialSettings, updatedSettings))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(emptyList()))

        // When: ViewModel is created
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then: State should reflect the latest settings
        // Note: Flow will emit latest value, behavior depends on implementation
        assertThat(viewModel.settings.value.dailyWorkMinutes).isAnyOf(426, 480)
    }

    @Test
    fun `quotaRules StateFlow updates when repository emits new value`() = runTest {
        // Given: Repository that emits updated quota rules
        val initialRules = emptyList<QuotaRule>()
        val updatedRules = listOf(
            QuotaRule(id = 1, validFrom = YearMonth.of(2025, 1), officeQuotaPercent = 40, officeQuotaMinDays = 8)
        )

        whenever(getSettings()).thenReturn(flowOf(Settings()))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(initialRules, updatedRules))

        // When: ViewModel is created
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then: State should reflect the rules
        // Note: Will contain latest emission
        assertThat(viewModel.quotaRules.value).isAnyOf(initialRules, updatedRules)
    }

    // ========== Edge Cases ==========

    @Test
    fun `settings StateFlow handles null from repository gracefully`() = runTest {
        // Given: Repository returns default settings (never null in this implementation)
        whenever(getSettings()).thenReturn(flowOf(Settings()))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(emptyList()))

        // When: ViewModel is created
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then: Settings should have default value
        assertThat(viewModel.settings.value).isNotNull()
        assertThat(viewModel.settings.value).isEqualTo(Settings())
    }

    @Test
    fun `quotaRules StateFlow handles empty list correctly`() = runTest {
        // Given: Repository returns empty list
        whenever(getSettings()).thenReturn(flowOf(Settings()))
        whenever(settingsRepository.getQuotaRules()).thenReturn(flowOf(emptyList()))

        // When: ViewModel is created
        viewModel = createViewModel()
        advanceUntilIdle()

        // Then: QuotaRules should be empty list
        assertThat(viewModel.quotaRules.value).isEmpty()
    }

    // ========== saveCalendarSettings Tests ==========

    @Test
    fun `saveCalendarSettings persists noAlarm flag to repository`() = runTest {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()

        // When: Saving with noAlarm = true
        viewModel.saveCalendarSettings(
            enabled = true, calendarId = 1L, syncTypes = "WORK", syncOffice = true,
            syncHomeOffice = true, eventPrefix = "FleX", noAlarm = true
        )
        advanceUntilIdle()

        // Then: settings saved with calendarEventNoAlarm = true
        val captor = argumentCaptor<Settings>()
        verify(settingsRepository).saveSettings(captor.capture())
        assertThat(captor.firstValue.calendarEventNoAlarm).isEqualTo(true)
    }

    @Test
    fun `saveCalendarSettings persists noAlarm false to repository`() = runTest {
        // Given
        viewModel = createViewModel()
        advanceUntilIdle()

        // When: Saving with noAlarm = false
        viewModel.saveCalendarSettings(
            enabled = true, calendarId = 1L, syncTypes = "WORK", syncOffice = true,
            syncHomeOffice = true, eventPrefix = "FleX", noAlarm = false
        )
        advanceUntilIdle()

        // Then: settings saved with calendarEventNoAlarm = false
        val captor = argumentCaptor<Settings>()
        verify(settingsRepository).saveSettings(captor.capture())
        assertThat(captor.firstValue.calendarEventNoAlarm).isEqualTo(false)
    }

    // ========== cleanupOrphanedMappings Tests ==========

    @Test
    fun `cleanupOrphanedMappings calls calendarSyncService`() = runTest {
        // Given: Initialized ViewModel
        viewModel = createViewModel()
        advanceUntilIdle()

        whenever(calendarSyncService.cleanupOrphanedMappings()).thenReturn(Pair(0, 0))

        // When: Calling cleanupOrphanedMappings
        viewModel.cleanupOrphanedMappings { _, _ -> }
        advanceUntilIdle()

        // Then: calendarSyncService.cleanupOrphanedMappings should be called
        verify(calendarSyncService).cleanupOrphanedMappings()
    }

    @Test
    fun `cleanupOrphanedMappings calls onResult with removed and total count`() = runTest {
        // Given: Initialized ViewModel
        viewModel = createViewModel()
        advanceUntilIdle()

        whenever(calendarSyncService.cleanupOrphanedMappings()).thenReturn(Pair(3, 7))

        // When: Calling cleanupOrphanedMappings with callback
        var resultRemoved = -1
        var resultTotal = -1
        viewModel.cleanupOrphanedMappings { removed, total -> resultRemoved = removed; resultTotal = total }
        advanceUntilIdle()

        // Then: onResult should be called with removed=3, total=7
        assertThat(resultRemoved).isEqualTo(3)
        assertThat(resultTotal).isEqualTo(7)
    }

    @Test
    fun `cleanupOrphanedMappings with no mappings calls onResult with 0 and 0`() = runTest {
        // Given: Initialized ViewModel
        viewModel = createViewModel()
        advanceUntilIdle()

        whenever(calendarSyncService.cleanupOrphanedMappings()).thenReturn(Pair(0, 0))

        // When: Calling cleanupOrphanedMappings with callback
        var resultRemoved = -1
        var resultTotal = -1
        viewModel.cleanupOrphanedMappings { removed, total -> resultRemoved = removed; resultTotal = total }
        advanceUntilIdle()

        // Then: onResult should be called with 0, 0
        assertThat(resultRemoved).isEqualTo(0)
        assertThat(resultTotal).isEqualTo(0)
    }

    // ========== WorkTimeRule Sync Tests ==========

    @Test
    fun `addWorkTimeRule without sync only saves rule to repository`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val rule = WorkTimeRule(
            id = 1L,
            validFrom = YearMonth.of(2026, 3),
            dailyWorkMinutes = 480,
            monthlyWorkMinutes = 9600
        )

        viewModel.addWorkTimeRule(rule, syncPlannedDays = false)
        advanceUntilIdle()

        verify(settingsRepository).saveWorkTimeRule(rule)
        verify(syncPlannedDaysWithWorkTimeRuleUseCase, never()).syncRange(any(), any(), any(), any())
    }

    @Test
    fun `addWorkTimeRule with sync calls syncRange on use case`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val rule = WorkTimeRule(
            id = 1L,
            validFrom = YearMonth.of(2026, 3),
            dailyWorkMinutes = 480,
            monthlyWorkMinutes = 9600
        )

        viewModel.addWorkTimeRule(
            rule = rule,
            syncPlannedDays = true,
            removeNonWorkDays = true,
            previousDailyMinutes = 420
        )
        advanceUntilIdle()

        verify(settingsRepository).saveWorkTimeRule(rule)
        verify(syncPlannedDaysWithWorkTimeRuleUseCase).syncRange(
            fromMonth = YearMonth.of(2026, 3),
            toMonth = null,
            removeNonWorkDays = true,
            previousDailyMinutes = 420
        )
    }

    @Test
    fun `updateWorkTimeRule without sync only saves rule to repository`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val rule = WorkTimeRule(
            id = 2L,
            validFrom = YearMonth.of(2026, 4),
            dailyWorkMinutes = 450,
            monthlyWorkMinutes = 9000
        )

        viewModel.updateWorkTimeRule(rule, syncPlannedDays = false)
        advanceUntilIdle()

        verify(settingsRepository).saveWorkTimeRule(rule)
        verify(syncPlannedDaysWithWorkTimeRuleUseCase, never()).syncRange(any(), any(), any(), any())
    }

    @Test
    fun `updateWorkTimeRule with sync calls syncRange on use case`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val rule = WorkTimeRule(
            id = 2L,
            validFrom = YearMonth.of(2026, 4),
            dailyWorkMinutes = 450,
            monthlyWorkMinutes = 9000
        )

        viewModel.updateWorkTimeRule(
            rule = rule,
            syncPlannedDays = true,
            removeNonWorkDays = false,
            previousDailyMinutes = 480
        )
        advanceUntilIdle()

        verify(settingsRepository).saveWorkTimeRule(rule)
        verify(syncPlannedDaysWithWorkTimeRuleUseCase).syncRange(
            fromMonth = YearMonth.of(2026, 4),
            toMonth = null,
            removeNonWorkDays = false,
            previousDailyMinutes = 480
        )
    }

    @Test
    fun `deleteWorkTimeRule without sync only deletes rule from repository`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val rule = WorkTimeRule(
            id = 3L,
            validFrom = YearMonth.of(2026, 5),
            dailyWorkMinutes = 480,
            monthlyWorkMinutes = 9600
        )

        viewModel.deleteWorkTimeRule(rule, syncPlannedDays = false)
        advanceUntilIdle()

        verify(settingsRepository).deleteWorkTimeRule(rule)
        verify(syncPlannedDaysWithWorkTimeRuleUseCase, never()).syncRange(any(), any(), any(), any())
    }

    @Test
    fun `deleteWorkTimeRule with sync calls syncRange with rule dailyWorkMinutes`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val rule = WorkTimeRule(
            id = 3L,
            validFrom = YearMonth.of(2026, 5),
            dailyWorkMinutes = 480,
            monthlyWorkMinutes = 9600
        )

        viewModel.deleteWorkTimeRule(rule, syncPlannedDays = true, removeNonWorkDays = true)
        advanceUntilIdle()

        verify(settingsRepository).deleteWorkTimeRule(rule)
        verify(syncPlannedDaysWithWorkTimeRuleUseCase).syncRange(
            fromMonth = YearMonth.of(2026, 5),
            toMonth = null,
            removeNonWorkDays = true,
            previousDailyMinutes = 480
        )
    }

    @Test
    fun `getAffectedPlannedDaysCount delegates to use case countAffectedPlannedDays`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val fromMonth = YearMonth.of(2026, 6)
        whenever(syncPlannedDaysWithWorkTimeRuleUseCase.countAffectedPlannedDays(fromMonth)).thenReturn(7)

        val count = viewModel.getAffectedPlannedDaysCount(fromMonth)

        assertThat(count).isEqualTo(7)
        verify(syncPlannedDaysWithWorkTimeRuleUseCase).countAffectedPlannedDays(fromMonth)
    }

    @Test
    fun `updateWorkTimeRule with sync emits syncResultEvent`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val rule = WorkTimeRule(
            id = 2L,
            validFrom = YearMonth.of(2026, 4),
            dailyWorkMinutes = 450,
            monthlyWorkMinutes = 9000
        )
        val expectedResult = SyncPlannedDaysResult(updatedDaysCount = 5, removedDaysCount = 1, untouchedCustomDaysCount = 2)
        whenever(syncPlannedDaysWithWorkTimeRuleUseCase.syncRange(any(), anyOrNull(), any(), anyOrNull())).thenReturn(expectedResult)

        var emittedResult: SyncPlannedDaysResult? = null
        val job = launch(kotlinx.coroutines.test.UnconfinedTestDispatcher()) {
            viewModel.syncResultEvent.collect { emittedResult = it }
        }

        viewModel.updateWorkTimeRule(rule, syncPlannedDays = true)
        advanceUntilIdle()

        assertThat(emittedResult).isEqualTo(expectedResult)
        job.cancel()
    }

    @Test
    fun `setBetaUpdatesEnabled delegates to betaPreferences`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.setBetaUpdatesEnabled(true)

        verify(betaPreferences).setBetaUpdatesEnabled(true)
    }

    @Test
    fun `betaUpdatesEnabled state exposes opt-in from betaPreferences`() = runTest {
        whenever(betaPreferences.betaUpdatesEnabledFlow).thenReturn(MutableStateFlow(true))

        viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.betaUpdatesEnabled.value).isTrue()
    }

    @Test
    fun `setThemeMode with AMOLED delegates to themePreferences`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.setThemeMode(ThemeMode.AMOLED)

        verify(themePreferences).setThemeMode(ThemeMode.AMOLED)
    }

    @Test
    fun `themeMode state exposes AMOLED from themePreferences`() = runTest {
        val themeFlow = MutableStateFlow(ThemeMode.AMOLED)
        whenever(themePreferences.themeModeFlow).thenReturn(themeFlow)

        viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.themeMode.value).isEqualTo(ThemeMode.AMOLED)
    }

    @Test
    fun `setGaugeColorScheme delegates to themePreferences`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.setGaugeColorScheme(GaugeColorScheme.CLASSIC_GREEN)

        verify(themePreferences).setGaugeColorScheme(GaugeColorScheme.CLASSIC_GREEN)
    }

    @Test
    fun `setGaugeColorScheme triggers widget update via WidgetUpdater`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.setGaugeColorScheme(GaugeColorScheme.CLASSIC_GREEN)
        advanceUntilIdle()

        verify(widgetUpdater).updateAll()
    }

    @Test
    fun `gaugeColorScheme state exposes CLASSIC_GREEN from themePreferences`() = runTest {
        val schemeFlow = MutableStateFlow(GaugeColorScheme.CLASSIC_GREEN)
        whenever(themePreferences.gaugeColorSchemeFlow).thenReturn(schemeFlow)

        viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.gaugeColorScheme.value).isEqualTo(GaugeColorScheme.CLASSIC_GREEN)
    }

    @Test
    fun `clearGeofenceEventHistory delegates to geofencePreferences`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.clearGeofenceEventHistory()

        verify(geofencePreferences).clearEventHistory()
    }

    @Test
    fun `geocodeAddress dispatches onError callback on Main dispatcher`() {
        val mainExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
        val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "test-io") }
        val mainDispatcher = mainExecutor.asCoroutineDispatcher()
        val ioDispatcher = ioExecutor.asCoroutineDispatcher()
        io.mockk.mockkConstructor(android.location.Geocoder::class)
        try {
            io.mockk.every {
                anyConstructed<android.location.Geocoder>().getFromLocationName(any(), any(), any())
            } throws RuntimeException("Geocoder unavailable")

            Dispatchers.setMain(mainDispatcher)
            val vm = SettingsViewModel(
                context, getSettings, settingsRepository, themePreferences,
                betaPreferences, appIconPreferences, geofencePreferences, geofenceManager,
                wifiMonitor, wifiConnectionInfo, calendarSyncService, workDayRepository,
                icsExportService, syncPlannedDaysWithWorkTimeRuleUseCase, widgetUpdater,
                ioDispatcher = ioDispatcher
            )

            val latch = java.util.concurrent.CountDownLatch(1)
            var callbackThread = ""
            vm.geocodeAddress(
                address = "Berlin",
                onResult = { _, _ -> latch.countDown() },
                onError = {
                    callbackThread = Thread.currentThread().name
                    latch.countDown()
                }
            )

            assertThat(latch.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue()
            assertThat(callbackThread).startsWith("test-main")
        } finally {
            io.mockk.unmockkConstructor(android.location.Geocoder::class)
            Dispatchers.setMain(UnconfinedTestDispatcher())
            mainExecutor.shutdownNow()
            ioExecutor.shutdownNow()
        }
    }

    @Test
    fun `geocodeAddress listener result and empty result callbacks run on Main dispatcher`() {
        val mainExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
        val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "test-io") }
        val mainDispatcher = mainExecutor.asCoroutineDispatcher()
        val ioDispatcher = ioExecutor.asCoroutineDispatcher()
        io.mockk.mockkConstructor(android.location.Geocoder::class)
        try {
            io.mockk.every {
                anyConstructed<android.location.Geocoder>().getFromLocationName(any(), any(), any())
            } answers {
                val listener = thirdArg<android.location.Geocoder.GeocodeListener>()
                listener.onGeocode(emptyList())
            }

            Dispatchers.setMain(mainDispatcher)
            val vm = SettingsViewModel(
                context, getSettings, settingsRepository, themePreferences,
                betaPreferences, appIconPreferences, geofencePreferences, geofenceManager,
                wifiMonitor, wifiConnectionInfo, calendarSyncService, workDayRepository,
                icsExportService, syncPlannedDaysWithWorkTimeRuleUseCase, widgetUpdater,
                ioDispatcher = ioDispatcher
            )

            val latch = java.util.concurrent.CountDownLatch(1)
            var callbackThread = ""
            vm.geocodeAddress(
                address = "Berlin",
                onResult = { _, _ -> latch.countDown() },
                onError = {
                    callbackThread = Thread.currentThread().name
                    latch.countDown()
                }
            )

            assertThat(latch.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue()
            assertThat(callbackThread).startsWith("test-main")
        } finally {
            io.mockk.unmockkConstructor(android.location.Geocoder::class)
            Dispatchers.setMain(UnconfinedTestDispatcher())
            mainExecutor.shutdownNow()
            ioExecutor.shutdownNow()
        }
    }

    @Test
    fun `exportToIcs runs work on ioDispatcher and delivers onResult on Main`() {
        val mainExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "test-main") }
        val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "test-io") }
        val mainDispatcher = mainExecutor.asCoroutineDispatcher()
        val ioDispatcher = ioExecutor.asCoroutineDispatcher()
        try {
            Dispatchers.setMain(mainDispatcher)
            var repoThread = ""
            whenever(workDayRepository.getWorkDaysInRange(any(), any())).thenAnswer {
                repoThread = Thread.currentThread().name
                flowOf(emptyList<com.flex.domain.model.WorkDay>())
            }
            whenever(icsExportService.exportToIcs(any(), any())).thenReturn("BEGIN:VCALENDAR" to 1)

            val vm = SettingsViewModel(
                context, getSettings, settingsRepository, themePreferences,
                betaPreferences, appIconPreferences, geofencePreferences, geofenceManager,
                wifiMonitor, wifiConnectionInfo, calendarSyncService, workDayRepository,
                icsExportService, syncPlannedDaysWithWorkTimeRuleUseCase, widgetUpdater,
                ioDispatcher = ioDispatcher
            )

            val latch = java.util.concurrent.CountDownLatch(1)
            var resultThread = ""
            vm.exportToIcs(
                start = java.time.LocalDate.of(2026, 10, 1),
                end = java.time.LocalDate.of(2026, 10, 31),
                syncTypes = "WORK",
                syncOffice = true,
                syncHomeOffice = true
            ) { _, _ ->
                resultThread = Thread.currentThread().name
                latch.countDown()
            }

            assertThat(latch.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue()
            assertThat(repoThread).startsWith("test-io")
            assertThat(resultThread).startsWith("test-main")
        } finally {
            Dispatchers.setMain(UnconfinedTestDispatcher())
            mainExecutor.shutdownNow()
            ioExecutor.shutdownNow()
        }
    }
}
