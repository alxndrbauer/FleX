package com.flex.ui.settings

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flex.calendar.CalendarInfo
import com.flex.calendar.CalendarSyncService
import com.flex.data.local.AppIconPreferences
import com.flex.data.local.BetaPreferences
import com.flex.data.local.GeofenceEventInfo
import com.flex.data.local.GeofenceLogEntry
import com.flex.data.local.GeofencePreferences
import com.flex.data.local.GeofenceRegistrationInfo
import com.flex.data.local.ThemePreferences
import com.flex.data.export.IcsExportService
import com.flex.domain.model.AppIconVariant
import com.flex.domain.model.DayType
import com.flex.domain.model.FederalState
import com.flex.domain.model.GaugeColorScheme
import com.flex.domain.model.QuotaRule
import com.flex.domain.model.Settings
import com.flex.domain.model.ThemeMode
import com.flex.domain.model.WorkTimeRule
import com.flex.widget.WidgetUpdater
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.GetSettingsUseCase
import com.flex.domain.usecase.SyncPlannedDaysWithWorkTimeRuleUseCase
import com.flex.di.IoDispatcher
import com.flex.geofence.GeofenceManager
import com.flex.wifi.WifiConnectionInfo
import com.flex.wifi.WifiMonitor
import com.google.android.gms.location.GeofencingRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.flex.domain.model.SyncPlannedDaysResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

enum class GeofenceStatus { UNKNOWN, REGISTERED, FAILED }

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val getSettings: GetSettingsUseCase,
    private val settingsRepository: SettingsRepository,
    private val themePreferences: ThemePreferences,
    private val betaPreferences: BetaPreferences,
    private val appIconPreferences: AppIconPreferences,
    private val geofencePreferences: GeofencePreferences,
    private val geofenceManager: GeofenceManager,
    private val wifiMonitor: WifiMonitor,
    private val wifiConnectionInfo: WifiConnectionInfo,
    private val calendarSyncService: CalendarSyncService,
    private val workDayRepository: WorkDayRepository,
    private val icsExportService: IcsExportService,
    private val syncPlannedDaysWithWorkTimeRuleUseCase: SyncPlannedDaysWithWorkTimeRuleUseCase,
    private val widgetUpdater: WidgetUpdater,
    private val clock: Clock = Clock.systemDefaultZone(),
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    fun currentDate(): LocalDate = LocalDate.now(clock)

    fun currentYearMonth(): YearMonth = YearMonth.now(clock)

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _quotaRules = MutableStateFlow<List<QuotaRule>>(emptyList())
    val quotaRules: StateFlow<List<QuotaRule>> = _quotaRules.asStateFlow()

    private val _workTimeRules = MutableStateFlow<List<WorkTimeRule>>(emptyList())
    val workTimeRules: StateFlow<List<WorkTimeRule>> = _workTimeRules.asStateFlow()

    private val _syncResultEvent = MutableSharedFlow<SyncPlannedDaysResult>()
    val syncResultEvent: SharedFlow<SyncPlannedDaysResult> = _syncResultEvent.asSharedFlow()

    private val _geofenceStatus = MutableStateFlow(GeofenceStatus.UNKNOWN)
    val geofenceStatus: StateFlow<GeofenceStatus> = _geofenceStatus.asStateFlow()
    val geofenceRegistration: StateFlow<GeofenceRegistrationInfo> = geofencePreferences.registration
    val geofenceLastEvent: StateFlow<GeofenceEventInfo> = geofencePreferences.lastEvent
    val geofenceEventHistory: StateFlow<List<GeofenceLogEntry>> = geofencePreferences.eventHistory

    val themeMode: StateFlow<ThemeMode> = themePreferences.themeModeFlow
    val gaugeColorScheme: StateFlow<GaugeColorScheme> = themePreferences.gaugeColorSchemeFlow
    val betaUpdatesEnabled: StateFlow<Boolean> = betaPreferences.betaUpdatesEnabledFlow
    val appIconVariant: StateFlow<AppIconVariant> = appIconPreferences.variantFlow

    init {
        viewModelScope.launch {
            getSettings().collect { s ->
                _settings.value = s
                updateGeofenceStatus(s)
            }
        }
        viewModelScope.launch {
            geofencePreferences.registration.collect { updateGeofenceStatus(_settings.value) }
        }
        viewModelScope.launch {
            settingsRepository.getQuotaRules().collect { _quotaRules.value = it }
        }
        viewModelScope.launch {
            settingsRepository.getWorkTimeRules().collect { _workTimeRules.value = it }
        }
    }

    private fun updateGeofenceStatus(settings: Settings) {
        val registration = geofencePreferences.registration.value
        _geofenceStatus.value = when {
            !settings.geofenceEnabled ||
                settings.geofenceLat == 0.0 ||
                settings.geofenceLon == 0.0 -> GeofenceStatus.UNKNOWN
            registration.success == true -> GeofenceStatus.REGISTERED
            registration.success == false -> GeofenceStatus.FAILED
            else -> GeofenceStatus.UNKNOWN
        }
    }

    fun updateSettings(settings: Settings) {
        viewModelScope.launch {
            settingsRepository.saveSettings(settings)
            if (settings.geofenceEnabled && settings.geofenceLat != 0.0 && settings.geofenceLon != 0.0) {
                geofenceManager.scheduleMorningCheck(settings.defaultStartTime)
            }
        }
    }

    fun updateFederalState(state: FederalState) {
        viewModelScope.launch {
            settingsRepository.saveSettings(_settings.value.copy(federalState = state))
        }
    }

    fun addQuotaRule(rule: QuotaRule) {
        viewModelScope.launch {
            settingsRepository.saveQuotaRule(rule)
        }
    }

    fun deleteQuotaRule(rule: QuotaRule) {
        viewModelScope.launch {
            settingsRepository.deleteQuotaRule(rule)
        }
    }

    suspend fun getAffectedPlannedDaysCount(fromMonth: YearMonth): Int {
        return syncPlannedDaysWithWorkTimeRuleUseCase.countAffectedPlannedDays(fromMonth)
    }

    fun addWorkTimeRule(
        rule: WorkTimeRule,
        syncPlannedDays: Boolean = false,
        removeNonWorkDays: Boolean = false,
        previousDailyMinutes: Int? = null
    ) {
        viewModelScope.launch {
            settingsRepository.saveWorkTimeRule(rule)
            if (syncPlannedDays) {
                val result = syncPlannedDaysWithWorkTimeRuleUseCase.syncRange(
                    fromMonth = rule.validFrom,
                    removeNonWorkDays = removeNonWorkDays,
                    previousDailyMinutes = previousDailyMinutes
                )
                _syncResultEvent.emit(result)
            }
        }
    }

    fun updateWorkTimeRule(
        rule: WorkTimeRule,
        syncPlannedDays: Boolean = false,
        removeNonWorkDays: Boolean = false,
        previousDailyMinutes: Int? = null
    ) {
        viewModelScope.launch {
            settingsRepository.saveWorkTimeRule(rule)
            if (syncPlannedDays) {
                val result = syncPlannedDaysWithWorkTimeRuleUseCase.syncRange(
                    fromMonth = rule.validFrom,
                    removeNonWorkDays = removeNonWorkDays,
                    previousDailyMinutes = previousDailyMinutes
                )
                _syncResultEvent.emit(result)
            }
        }
    }

    fun deleteWorkTimeRule(
        rule: WorkTimeRule,
        syncPlannedDays: Boolean = false,
        removeNonWorkDays: Boolean = false
    ) {
        viewModelScope.launch {
            settingsRepository.deleteWorkTimeRule(rule)
            if (syncPlannedDays) {
                val result = syncPlannedDaysWithWorkTimeRuleUseCase.syncRange(
                    fromMonth = rule.validFrom,
                    removeNonWorkDays = removeNonWorkDays,
                    previousDailyMinutes = rule.dailyWorkMinutes
                )
                _syncResultEvent.emit(result)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        themePreferences.setThemeMode(mode)
    }

    fun setBetaUpdatesEnabled(enabled: Boolean) {
        betaPreferences.setBetaUpdatesEnabled(enabled)
    }

    fun setGaugeColorScheme(scheme: GaugeColorScheme) {
        themePreferences.setGaugeColorScheme(scheme)
        viewModelScope.launch { widgetUpdater.updateAll() }
    }

    fun setAppIconVariant(variant: AppIconVariant) {
        appIconPreferences.setVariant(variant)
    }

    // Returns Pair(lat, lon) or null if address not found
    fun geocodeAddress(address: String, onResult: (Double, Double) -> Unit, onError: () -> Unit) {
        viewModelScope.launch(ioDispatcher) {
            runCatching {
                Geocoder(context, Locale.getDefault()).getFromLocationName(address, 1) { results ->
                    val loc = results.firstOrNull()
                    viewModelScope.launch(Dispatchers.Main) {
                        if (loc != null) onResult(loc.latitude, loc.longitude) else onError()
                    }
                }
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Log.w("SettingsViewModel", "Geocoding failed", error)
                withContext(Dispatchers.Main) { onError() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation(onResult: (Double, Double) -> Unit, onError: () -> Unit) {
        try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()

            fun fallbackToLastLocation() {
                client.lastLocation
                    .addOnSuccessListener { loc ->
                        if (loc != null) onResult(loc.latitude, loc.longitude) else onError()
                    }
                    .addOnFailureListener { onError() }
            }

            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { loc ->
                    if (loc != null) onResult(loc.latitude, loc.longitude) else fallbackToLastLocation()
                }
                .addOnFailureListener { fallbackToLastLocation() }
        } catch (_: Exception) {
            onError()
        }
    }

    fun getCurrentWifiSsid(): String? = wifiConnectionInfo.currentSsid()

    fun saveWifiSettings(enabled: Boolean, ssid: String) {
        viewModelScope.launch {
            val trimmedSsid = ssid.trim()
            settingsRepository.saveSettings(
                _settings.value.copy(
                    wifiAutoStampEnabled = enabled,
                    wifiSsid = trimmedSsid
                )
            )
            if (enabled && trimmedSsid.isNotBlank()) {
                wifiMonitor.register(trimmedSsid)
            } else {
                wifiMonitor.unregister()
            }
        }
    }

    fun getAvailableCalendars(): List<CalendarInfo> = calendarSyncService.getAvailableCalendars()

    fun saveCalendarSettings(
        enabled: Boolean,
        calendarId: Long,
        syncTypes: String,
        syncOffice: Boolean,
        syncHomeOffice: Boolean,
        eventPrefix: String,
        noAlarm: Boolean
    ) {
        viewModelScope.launch {
            settingsRepository.saveSettings(
                _settings.value.copy(
                    calendarSyncEnabled = enabled,
                    calendarId = calendarId,
                    calendarSyncTypes = syncTypes,
                    calendarSyncOffice = syncOffice,
                    calendarSyncHomeOffice = syncHomeOffice,
                    calendarEventPrefix = eventPrefix,
                    calendarEventNoAlarm = noAlarm
                )
            )
        }
    }

    fun cleanupOrphanedMappings(onResult: (removed: Int, total: Int) -> Unit) {
        viewModelScope.launch {
            val (removed, total) = calendarSyncService.cleanupOrphanedMappings()
            onResult(removed, total)
        }
    }

    fun syncAllToCalendar(start: LocalDate, end: LocalDate, onResult: (synced: Int, total: Int) -> Unit) {
        viewModelScope.launch {
            val settings = _settings.value
            if (!settings.calendarSyncEnabled || settings.calendarId == -1L) return@launch
            val days = workDayRepository.getWorkDaysInRange(start, end).firstOrNull() ?: return@launch
            val (synced, total) = calendarSyncService.syncAll(days, settings)
            onResult(synced, total)
        }
    }

    fun exportToIcs(
        start: LocalDate,
        end: LocalDate,
        syncTypes: String,
        syncOffice: Boolean,
        syncHomeOffice: Boolean,
        onResult: (String, Int) -> Unit
    ) {
        viewModelScope.launch {
            val settings = _settings.value.copy(
                calendarSyncTypes = syncTypes,
                calendarSyncOffice = syncOffice,
                calendarSyncHomeOffice = syncHomeOffice
            )
            val (content, count) = withContext(ioDispatcher) {
                val days = workDayRepository.getWorkDaysInRange(start, end).firstOrNull() ?: emptyList()
                icsExportService.exportToIcs(days, settings)
            }
            onResult(content, count)
        }
    }

    fun clearGeofenceEventHistory() {
        geofencePreferences.clearEventHistory()
    }

    fun saveGeofenceSettings(enabled: Boolean, lat: Double, lon: Double, radius: Float, address: String = "") {
        Log.d("GeoDebug", "saveGeofenceSettings called: enabled=$enabled, radius=$radius")
        viewModelScope.launch {
            settingsRepository.saveSettings(
                _settings.value.copy(
                    geofenceEnabled = enabled,
                    geofenceLat = lat,
                    geofenceLon = lon,
                    geofenceRadiusMeters = radius,
                    geofenceAddress = address
                )
            )
            if (enabled && lat != 0.0 && lon != 0.0) {
                geofenceManager.scheduleMorningCheck(_settings.value.defaultStartTime)
                geofenceManager.registerGeofence(
                    lat = lat,
                    lon = lon,
                    radiusMeters = radius,
                    initialTrigger = GeofencingRequest.INITIAL_TRIGGER_ENTER,
                    source = "Speichern",
                    onSuccess = {
                        Log.d("GeoDebug", "registerGeofence SUCCESS → REGISTERED")
                        _geofenceStatus.value = GeofenceStatus.REGISTERED
                    },
                    onFailure = { e ->
                        Log.e("GeoDebug", "registerGeofence FAILED: ${e.message}")
                        _geofenceStatus.value = GeofenceStatus.FAILED
                    }
                )
            } else {
                Log.d("GeoDebug", "saveGeofenceSettings: disabled or location unset → UNKNOWN")
                geofenceManager.removeGeofence()
                _geofenceStatus.value = GeofenceStatus.UNKNOWN
            }
        }
    }
}
