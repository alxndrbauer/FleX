package com.flex.ui.settings

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flex.BuildConfig
import com.flex.R
import com.flex.data.update.UpdateChecker
import com.flex.data.update.UpdateDownloader
import com.flex.data.update.UpdateInfo
import com.flex.domain.model.GaugeColorScheme
import com.flex.domain.model.ThemeMode
import com.flex.tile.QuickSettingsTileService
import com.flex.ui.components.ChevronTrailing
import com.flex.ui.components.SettingsGroup
import com.flex.ui.components.SettingsGroupDivider
import com.flex.ui.components.SettingsHeaderCard
import com.flex.ui.components.SettingsItem
import com.flex.ui.components.SettingsSectionHeader
import com.flex.ui.format.TimeFormatters
import com.flex.ui.format.TimeFormatters.toHoursMinutes
import com.flex.ui.format.TimeFormatters.toSignedHoursMinutes
import com.flex.ui.settings.dialogs.SettingsDialogType
import com.flex.ui.settings.dialogs.SettingsScreenDialogs
import com.flex.ui.update.UpdateDialog
import com.flex.ui.yearchange.YearChangeDialog
import com.flex.ui.yearchange.YearChangeViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val SETTINGS_TAG = "SettingsScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateToBackup: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onNavigateToGeofence: () -> Unit = {},
    onNavigateToWifi: () -> Unit = {},
    onNavigateToQuotaRules: () -> Unit = {},
    onNavigateToWorkTimeRules: () -> Unit = {},
    onNavigateToCalendar: () -> Unit = {},
    onShowOnboarding: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
    yearChangeViewModel: YearChangeViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val quotaRules by viewModel.quotaRules.collectAsStateWithLifecycle()
    val workTimeRules by viewModel.workTimeRules.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val gaugeColorScheme by viewModel.gaugeColorScheme.collectAsStateWithLifecycle()
    val betaUpdatesEnabled by viewModel.betaUpdatesEnabled.collectAsStateWithLifecycle()
    val appIconVariant by viewModel.appIconVariant.collectAsStateWithLifecycle()
    val yearChangeState by yearChangeViewModel.uiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var activeDialog by remember { mutableStateOf<SettingsDialogType?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 100.dp)
    ) {
        item {
            SettingsHeaderCard(
                title = "Einstellungen",
                subtitle = "FleX Konfiguration & Präferenzen",
                versionLabel = "v${BuildConfig.VERSION_NAME}"
            )
        }

        // ── Darstellung ──────────────────────────────────────────────
        item { SettingsSectionHeader("Darstellung", Icons.Default.Palette, MaterialTheme.colorScheme.primary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Design",
                    subtitle = when (themeMode) {
                        ThemeMode.SYSTEM -> "System"
                        ThemeMode.LIGHT -> "Hell"
                        ThemeMode.DARK -> "Dunkel"
                        ThemeMode.AMOLED -> "AMOLED"
                    },
                    icon = Icons.Default.Palette,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { activeDialog = SettingsDialogType.THEME }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Ring-Farbe",
                    subtitle = when (gaugeColorScheme) {
                        GaugeColorScheme.THEME -> "Design-Farben"
                        GaugeColorScheme.CLASSIC_GREEN -> "Klassisch grün"
                    },
                    icon = Icons.Default.Palette,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { activeDialog = SettingsDialogType.GAUGE_COLOR }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "App-Symbol & Name",
                    subtitle = appIconVariant.displayName,
                    icon = Icons.Default.PhoneAndroid,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { activeDialog = SettingsDialogType.APP_ICON }
                )
            }
        }

        // ── Arbeitszeit ───────────────────────────────────────────────
        item { SettingsSectionHeader("Arbeitszeit", Icons.Default.Schedule, MaterialTheme.colorScheme.tertiary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Tagesarbeitszeit",
                    subtitle = settings.dailyWorkMinutes.toHoursMinutes(),
                    icon = Icons.Default.Schedule,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { activeDialog = SettingsDialogType.DAILY_WORK_TIME }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Monatssoll",
                    subtitle = settings.monthlyWorkMinutes.toHoursMinutes(),
                    icon = Icons.Default.CalendarMonth,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { activeDialog = SettingsDialogType.MONTHLY_WORK_TIME }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Standard-Startzeit",
                    subtitle = settings.defaultStartTime.format(TimeFormatters.TIME_HH_MM) + " Uhr",
                    icon = Icons.Default.Schedule,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { activeDialog = SettingsDialogType.DEFAULT_START_TIME }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Arbeitszeit-Zeiträume",
                    subtitle = if (workTimeRules.isEmpty()) "Keine Regeln – Standard gilt" else "${workTimeRules.size} ${if (workTimeRules.size == 1) "Regel" else "Regeln"} aktiv",
                    icon = Icons.Default.DateRange,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { onNavigateToWorkTimeRules() }
                )
            }
        }

        // ── Büro-Quote ────────────────────────────────────────────────
        item { SettingsSectionHeader("Büro-Quote", Icons.Default.Business, MaterialTheme.colorScheme.secondary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Standard-Quote",
                    subtitle = "${settings.officeQuotaPercent}% · ${settings.officeQuotaMinDays} Tage min.",
                    icon = Icons.Default.Business,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { activeDialog = SettingsDialogType.QUOTA }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Quoten-Zeiträume",
                    subtitle = if (quotaRules.isEmpty()) "Keine Regeln – Standard gilt" else "${quotaRules.size} ${if (quotaRules.size == 1) "Regel" else "Regeln"} aktiv",
                    icon = Icons.Default.DateRange,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onNavigateToQuotaRules() }
                )
            }
        }

        // ── Urlaub & Gleitzeit ────────────────────────────────────────
        item { SettingsSectionHeader("Urlaub & Gleitzeit", Icons.Default.BeachAccess, MaterialTheme.colorScheme.primary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Gleitzeit-Anfangssaldo",
                    subtitle = settings.initialFlextimeMinutes.toSignedHoursMinutes(),
                    icon = Icons.Default.SwapHoriz,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { activeDialog = SettingsDialogType.FLEXTIME }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Überstunden-Anfangssaldo",
                    subtitle = settings.initialOvertimeMinutes.toSignedHoursMinutes(),
                    icon = Icons.Default.Timer,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { activeDialog = SettingsDialogType.OVERTIME }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Urlaubstage & Überträge",
                    subtitle = "${settings.annualVacationDays} Jahrestage · ${settings.carryOverVacationDays} Übertrag · ${settings.specialVacationDays} Sonder",
                    icon = Icons.Default.BeachAccess,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { activeDialog = SettingsDialogType.VACATION }
                )
            }
        }

        // ── Automatisierung ───────────────────────────────────────────
        item { SettingsSectionHeader("Automatisierung", Icons.Default.Sync, MaterialTheme.colorScheme.tertiary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Geofencing",
                    subtitle = if (settings.geofenceEnabled) "Aktiviert · ${settings.geofenceAddress.ifBlank { "Kein Standort" }}" else "Deaktiviert",
                    icon = Icons.Default.LocationOn,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { onNavigateToGeofence() }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "WLAN Auto-Stempeln",
                    subtitle = if (settings.wifiAutoStampEnabled) "Aktiviert · ${settings.wifiSsid.ifBlank { "Kein WLAN" }}" else "Deaktiviert",
                    icon = Icons.Default.Wifi,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { onNavigateToWifi() }
                )
            }
        }

        // ── Benachrichtigungen ────────────────────────────────────────
        item { SettingsSectionHeader("Benachrichtigungen", Icons.Default.Notifications, MaterialTheme.colorScheme.secondary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Pausen-Warnung",
                    subtitle = "Warnung bei Verstößen gegen §4 ArbZG",
                    icon = Icons.Default.Notifications,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        viewModel.updateSettings(settings.copy(breakWarningEnabled = !settings.breakWarningEnabled))
                    },
                    trailing = {
                        Switch(
                            checked = settings.breakWarningEnabled,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.updateSettings(settings.copy(breakWarningEnabled = it))
                            }
                        )
                    }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Laufzeit-Anzeige",
                    subtitle = "Zeigt die aktive Arbeitszeit in der Statusleiste",
                    icon = Icons.Default.Timer,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        viewModel.updateSettings(settings.copy(workTimerNotificationEnabled = !settings.workTimerNotificationEnabled))
                    },
                    trailing = {
                        Switch(
                            checked = settings.workTimerNotificationEnabled,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.updateSettings(settings.copy(workTimerNotificationEnabled = it))
                            }
                        )
                    }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Schnelleinstellungen",
                    subtitle = "Kachel zum Kontrollzentrum hinzufügen",
                    icon = Icons.Default.Widgets,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    trailing = {
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val statusBarManager = context.getSystemService(StatusBarManager::class.java)
                                statusBarManager?.requestAddTileService(
                                    ComponentName(context, QuickSettingsTileService::class.java),
                                    context.getString(R.string.app_name),
                                    Icon.createWithResource(context, R.drawable.ic_notification),
                                    context.mainExecutor
                                ) { /* callback */ }
                            }
                        ) {
                            Text("Hinzufügen")
                        }
                    }
                )
            }
        }

        // ── Kalender ──────────────────────────────────────────────────
        item { SettingsSectionHeader("Kalender", Icons.Default.CalendarToday, MaterialTheme.colorScheme.primary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Kalender-Synchronisation & Export",
                    subtitle = if (settings.calendarSyncEnabled) "Synchronisation aktiv" else "Deaktiviert",
                    icon = Icons.Default.CalendarToday,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onNavigateToCalendar() }
                )
            }
        }

        // ── Regional ─────────────────────────────────────────────────
        item { SettingsSectionHeader("Regional", Icons.Default.LocationOn, MaterialTheme.colorScheme.secondary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Bundesland",
                    subtitle = settings.federalState.displayName,
                    icon = Icons.Default.LocationOn,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { activeDialog = SettingsDialogType.FEDERAL_STATE }
                )
            }
        }

        // ── Daten & Backup ───────────────────────────────────────────
        item { SettingsSectionHeader("Daten & Backup", Icons.Default.Backup, MaterialTheme.colorScheme.tertiary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Backup & Wiederherstellung",
                    subtitle = "Daten exportieren & importieren",
                    icon = Icons.Default.Backup,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { onNavigateToBackup() }
                )
            }
        }

        // ── Info ──────────────────────────────────────────────────────
        item { SettingsSectionHeader("Info", Icons.Default.Info, MaterialTheme.colorScheme.primary) }
        item {
            SettingsGroup {
                SettingsItem(
                    title = "Neues Jahr beginnen",
                    subtitle = "Jahr ${settings.settingsYear + 1} vorbereiten",
                    icon = Icons.Default.CalendarMonth,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { yearChangeViewModel.openDialog() }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Einführung wiederholen",
                    subtitle = "Onboarding erneut anzeigen",
                    icon = Icons.Default.Update,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onShowOnboarding() }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Nach Update suchen",
                    subtitle = "Auf neue Version prüfen",
                    icon = Icons.Default.Update,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    trailing = {
                        if (isCheckingUpdate) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        else ChevronTrailing()
                    },
                    onClick = {
                        if (!isCheckingUpdate) {
                            isCheckingUpdate = true
                            scope.launch {
                                try {
                                    val update = UpdateChecker.checkForUpdate(
                                        BuildConfig.VERSION_CODE,
                                        includeBeta = betaUpdatesEnabled
                                    )
                                    if (update != null) {
                                        pendingUpdate = update
                                    } else {
                                        activeDialog = SettingsDialogType.NO_UPDATE
                                    }
                                } finally {
                                    isCheckingUpdate = false
                                }
                            }
                        }
                    }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Beta-Updates",
                    subtitle = if (betaUpdatesEnabled) {
                        "Aktiviert · Vorabversionen werden angeboten"
                    } else {
                        "Deaktiviert · Nur stabile Versionen"
                    },
                    icon = Icons.Default.BugReport,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        if (betaUpdatesEnabled) {
                            viewModel.setBetaUpdatesEnabled(false)
                        } else {
                            activeDialog = SettingsDialogType.BETA_OPT_IN
                        }
                    },
                    trailing = {
                        Switch(
                            checked = betaUpdatesEnabled,
                            onCheckedChange = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (enabled) {
                                    activeDialog = SettingsDialogType.BETA_OPT_IN
                                } else {
                                    viewModel.setBetaUpdatesEnabled(false)
                                }
                            }
                        )
                    }
                )
                SettingsGroupDivider()
                SettingsItem(
                    title = "Über FleX",
                    subtitle = "Version & Kontakt",
                    icon = Icons.Default.Info,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onNavigateToAbout() }
                )
            }
        }
    }

    // ── Dialogs ───────────────────────────────────────────────────────

    pendingUpdate?.let { update ->
        UpdateDialog(
            updateInfo = update,
            isDownloading = isDownloading,
            onDismiss = { if (!isDownloading) pendingUpdate = null },
            onUpdate = {
                if (!isDownloading) {
                    if (!context.packageManager.canRequestPackageInstalls()) {
                        UpdateDownloader.openInstallPermissionSettings(context)
                    } else {
                        isDownloading = true
                        scope.launch {
                            try {
                                val result = runCatching {
                                    UpdateDownloader.downloadAndInstall(context, update.downloadUrl)
                                }
                                result.exceptionOrNull()?.let { error ->
                                    if (error is CancellationException) throw error
                                    Log.w(SETTINGS_TAG, "Update download failed", error)
                                    val msg = error.localizedMessage ?: "Unbekannter Fehler"
                                    Toast.makeText(
                                        context,
                                        "Download fehlgeschlagen: $msg",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                                if (result.isSuccess) {
                                    pendingUpdate = null
                                }
                            } finally {
                                isDownloading = false
                            }
                        }
                    }
                }
            }
        )
    }

    if (yearChangeState.showDialog) {
        YearChangeDialog(
            state = yearChangeState,
            onDismiss = { yearChangeViewModel.dismiss() },
            onConfirm = { carryOver, annual ->
                yearChangeViewModel.applyYearChange(carryOver, annual)
            }
        )
    }

    SettingsScreenDialogs(
        activeDialog = activeDialog,
        settings = settings,
        themeMode = themeMode,
        gaugeColorScheme = gaugeColorScheme,
        appIconVariant = appIconVariant,
        onDismiss = { activeDialog = null },
        onUpdateSettings = viewModel::updateSettings,
        onSetThemeMode = viewModel::setThemeMode,
        onSetGaugeColorScheme = viewModel::setGaugeColorScheme,
        onSetAppIconVariant = viewModel::setAppIconVariant,
        onSetBetaUpdatesEnabled = viewModel::setBetaUpdatesEnabled,
        onUpdateFederalState = viewModel::updateFederalState
    )
}
