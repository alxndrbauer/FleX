package com.flex.ui.settings

import android.Manifest
import android.content.ContentResolver
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flex.calendar.CalendarInfo
import com.flex.ui.components.ChevronTrailing
import com.flex.ui.components.SettingsGroup
import com.flex.ui.components.SettingsGroupDivider
import com.flex.ui.components.SettingsIcon
import com.flex.ui.components.SettingsSectionHeader
import com.flex.ui.settings.dialogs.CalendarFederalStateDialog
import com.flex.ui.settings.dialogs.CalendarPickerDialog
import com.flex.ui.settings.dialogs.CalendarTypesDialog
import com.flex.ui.settings.dialogs.IcsExportDialog
import com.flex.ui.settings.dialogs.SyncRangeDialog
import com.flex.ui.settings.dialogs.formatSyncTypesSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private const val CALENDAR_TAG = "CalendarSettingsScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showCalendarPickerDialog by remember { mutableStateOf(false) }
    var showCalendarTypesDialog by remember { mutableStateOf(false) }
    var showSyncRangeDialog by remember { mutableStateOf(false) }
    var showIcsRangeDialog by remember { mutableStateOf(false) }
    var showFederalStateDialog by remember { mutableStateOf(false) }
    var pendingEnableCalendarSync by remember { mutableStateOf(false) }
    var pendingOpenCalendarPicker by remember { mutableStateOf(false) }
    var availableCalendars by remember { mutableStateOf<List<CalendarInfo>>(emptyList()) }
    var pendingIcsContent by remember { mutableStateOf<String?>(null) }
    var pendingIcsCount by remember { mutableIntStateOf(0) }
    var permissionRefreshKey by remember { mutableIntStateOf(0) }

    fun hasCalendarPermission(): Boolean {
        val hasRead = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        val hasWrite = ContextCompat.checkSelfPermission(
            context, Manifest.permission.WRITE_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        return hasRead && hasWrite
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionRefreshKey++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(permissionRefreshKey) {
        availableCalendars = if (hasCalendarPermission()) {
            viewModel.getAvailableCalendars()
        } else {
            emptyList()
        }
    }

    val icsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri ->
        val count = pendingIcsCount
        val content = pendingIcsContent
        pendingIcsContent = null
        if (uri != null && content != null) {
            scope.launch {
                runCatching {
                    writeIcsContentToUri(context.contentResolver, uri, content)
                }.onSuccess {
                    snackbarHostState.showSnackbar("$count Einträge exportiert")
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Log.w(CALENDAR_TAG, "ICS export failed", error)
                    val msg = error.localizedMessage ?: "Unbekannter Fehler"
                    snackbarHostState.showSnackbar("Export fehlgeschlagen: $msg")
                }
            }
        }
    }

    LaunchedEffect(pendingIcsContent) {
        if (pendingIcsContent != null) {
            icsLauncher.launch("flex_export.ics")
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        permissionRefreshKey++
        if (granted) {
            availableCalendars = viewModel.getAvailableCalendars()
            when {
                pendingOpenCalendarPicker -> {
                    showCalendarPickerDialog = true
                }
                pendingEnableCalendarSync -> {
                    if (settings.calendarId != -1L) {
                        viewModel.saveCalendarSettings(
                            enabled = true,
                            calendarId = settings.calendarId,
                            syncTypes = settings.calendarSyncTypes,
                            syncOffice = settings.calendarSyncOffice,
                            syncHomeOffice = settings.calendarSyncHomeOffice,
                            eventPrefix = settings.calendarEventPrefix,
                            noAlarm = settings.calendarEventNoAlarm
                        )
                    } else {
                        showCalendarPickerDialog = true
                    }
                }
            }
        }
        pendingOpenCalendarPicker = false
        pendingEnableCalendarSync = false
    }

    fun requestCalendarPermissionOrPick() {
        pendingEnableCalendarSync = true
        if (hasCalendarPermission()) {
            availableCalendars = viewModel.getAvailableCalendars()
            if (settings.calendarId != -1L) {
                viewModel.saveCalendarSettings(
                    enabled = true,
                    calendarId = settings.calendarId,
                    syncTypes = settings.calendarSyncTypes,
                    syncOffice = settings.calendarSyncOffice,
                    syncHomeOffice = settings.calendarSyncHomeOffice,
                    eventPrefix = settings.calendarEventPrefix,
                    noAlarm = settings.calendarEventNoAlarm
                )
            } else {
                showCalendarPickerDialog = true
            }
            pendingEnableCalendarSync = false
        } else {
            calendarPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kalender & Feiertage") },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigateBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // ── 1. Google / Gerätekalender Synchronisation ────────────────
            SettingsSectionHeader("Gerätekalender & Sync", Icons.Default.Sync, MaterialTheme.colorScheme.primary)
            SettingsGroup {
                ListItem(
                    headlineContent = { Text("Mit Gerätekalender synchronisieren") },
                    supportingContent = {
                        if (settings.calendarSyncEnabled && settings.calendarId != -1L) {
                            val cal = availableCalendars.find { it.id == settings.calendarId }
                            Text(cal?.let { "${it.displayName} (${it.accountName})" } ?: "Aktiv – Kalender ausgewählt")
                        } else {
                            Text("Deaktiviert")
                        }
                    },
                    leadingContent = {
                        SettingsIcon(
                            Icons.Default.CalendarToday,
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = settings.calendarSyncEnabled,
                            onCheckedChange = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (enabled) {
                                    if (settings.calendarId != -1L && hasCalendarPermission()) {
                                        viewModel.saveCalendarSettings(
                                            enabled = true,
                                            calendarId = settings.calendarId,
                                            syncTypes = settings.calendarSyncTypes,
                                            syncOffice = settings.calendarSyncOffice,
                                            syncHomeOffice = settings.calendarSyncHomeOffice,
                                            eventPrefix = settings.calendarEventPrefix,
                                            noAlarm = settings.calendarEventNoAlarm
                                        )
                                    } else {
                                        requestCalendarPermissionOrPick()
                                    }
                                } else {
                                    viewModel.saveCalendarSettings(
                                        enabled = false,
                                        calendarId = settings.calendarId,
                                        syncTypes = settings.calendarSyncTypes,
                                        syncOffice = settings.calendarSyncOffice,
                                        syncHomeOffice = settings.calendarSyncHomeOffice,
                                        eventPrefix = settings.calendarEventPrefix,
                                        noAlarm = settings.calendarEventNoAlarm
                                    )
                                }
                            }
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                )

                if (settings.calendarSyncEnabled) {
                    SettingsGroupDivider()
                    ListItem(
                        headlineContent = { Text("Kalender wechseln") },
                        supportingContent = {
                            val activeCal = availableCalendars.find { it.id == settings.calendarId }
                            Text(activeCal?.displayName ?: "Anderen Kalender auswählen")
                        },
                        leadingContent = {
                            SettingsIcon(
                                Icons.Default.DateRange,
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        },
                        trailingContent = { ChevronTrailing() },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (hasCalendarPermission()) {
                                availableCalendars = viewModel.getAvailableCalendars()
                                showCalendarPickerDialog = true
                            } else {
                                pendingOpenCalendarPicker = true
                                calendarPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR
                                    )
                                )
                            }
                        }
                    )
                    SettingsGroupDivider()
                    ListItem(
                        headlineContent = { Text("Synchronisierte Typen") },
                        supportingContent = { Text(formatSyncTypesSummary(settings.calendarSyncTypes)) },
                        leadingContent = {
                            SettingsIcon(
                                Icons.Default.Sync,
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        },
                        trailingContent = { ChevronTrailing() },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showCalendarTypesDialog = true
                        }
                    )
                    SettingsGroupDivider()
                    var prefixText by remember(settings.calendarEventPrefix) {
                        mutableStateOf(settings.calendarEventPrefix)
                    }
                    val currentPrefixText by rememberUpdatedState(prefixText)
                    val currentSettings by rememberUpdatedState(settings)

                    DisposableEffect(Unit) {
                        onDispose {
                            if (currentPrefixText != currentSettings.calendarEventPrefix) {
                                viewModel.saveCalendarSettings(
                                    enabled = currentSettings.calendarSyncEnabled,
                                    calendarId = currentSettings.calendarId,
                                    syncTypes = currentSettings.calendarSyncTypes,
                                    syncOffice = currentSettings.calendarSyncOffice,
                                    syncHomeOffice = currentSettings.calendarSyncHomeOffice,
                                    eventPrefix = currentPrefixText,
                                    noAlarm = currentSettings.calendarEventNoAlarm
                                )
                            }
                        }
                    }

                    ListItem(
                        headlineContent = { Text("Präfix für Kalendertitel") },
                        supportingContent = {
                            OutlinedTextField(
                                value = prefixText,
                                onValueChange = { prefixText = it },
                                placeholder = { Text("Kein Präfix (z.B. FleX)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        if (prefixText != settings.calendarEventPrefix) {
                                            viewModel.saveCalendarSettings(
                                                enabled = settings.calendarSyncEnabled,
                                                calendarId = settings.calendarId,
                                                syncTypes = settings.calendarSyncTypes,
                                                syncOffice = settings.calendarSyncOffice,
                                                syncHomeOffice = settings.calendarSyncHomeOffice,
                                                eventPrefix = prefixText,
                                                noAlarm = settings.calendarEventNoAlarm
                                            )
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .onFocusChanged { focusState ->
                                        if (!focusState.isFocused && prefixText != settings.calendarEventPrefix) {
                                            viewModel.saveCalendarSettings(
                                                enabled = settings.calendarSyncEnabled,
                                                calendarId = settings.calendarId,
                                                syncTypes = settings.calendarSyncTypes,
                                                syncOffice = settings.calendarSyncOffice,
                                                syncHomeOffice = settings.calendarSyncHomeOffice,
                                                eventPrefix = prefixText,
                                                noAlarm = settings.calendarEventNoAlarm
                                            )
                                        }
                                    }
                            )
                        },
                        leadingContent = {
                            SettingsIcon(
                                Icons.Default.Title,
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    )
                    SettingsGroupDivider()
                    ListItem(
                        headlineContent = { Text("Keine Erinnerungen") },
                        supportingContent = {
                            Text("Entfernt automatische Alarme aus synchronisierten Terminen")
                        },
                        leadingContent = {
                            SettingsIcon(
                                Icons.Default.NotificationsOff,
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = settings.calendarEventNoAlarm,
                                onCheckedChange = { noAlarm ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.saveCalendarSettings(
                                        enabled = settings.calendarSyncEnabled,
                                        calendarId = settings.calendarId,
                                        syncTypes = settings.calendarSyncTypes,
                                        syncOffice = settings.calendarSyncOffice,
                                        syncHomeOffice = settings.calendarSyncHomeOffice,
                                        eventPrefix = prefixText,
                                        noAlarm = noAlarm
                                    )
                                }
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    )
                }
            }

            // ── 2. Manuelle Synchronisation & Wartung ─────────────────────
            if (settings.calendarSyncEnabled) {
                SettingsSectionHeader("Wartung & Aktionen", Icons.Default.DeleteSweep, MaterialTheme.colorScheme.tertiary)
                SettingsGroup {
                    ListItem(
                        headlineContent = { Text("Alle synchronisieren") },
                        supportingContent = { Text("Vorhandene Einträge jetzt einmalig übertragen") },
                        leadingContent = {
                            SettingsIcon(
                                Icons.Default.Sync,
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        },
                        trailingContent = { ChevronTrailing() },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSyncRangeDialog = true
                        }
                    )
                    SettingsGroupDivider()
                    ListItem(
                        headlineContent = { Text("Verwaiste Mappings bereinigen") },
                        supportingContent = { Text("Verknüpfungen zu gelöschten Einträgen entfernen") },
                        leadingContent = {
                            SettingsIcon(
                                Icons.Default.DeleteSweep,
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer
                            )
                        },
                        trailingContent = { ChevronTrailing() },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            viewModel.cleanupOrphanedMappings { removed, total ->
                                scope.launch {
                                    val msg = if (total == 0) {
                                        "Keine Verknüpfungen vorhanden"
                                    } else {
                                        "$removed von $total Verknüpfungen bereinigt"
                                    }
                                    snackbarHostState.showSnackbar(msg)
                                }
                            }
                        }
                    )
                }
            }

            // ── 3. Export & Teilen ─────────────────────────────────────────
            SettingsSectionHeader("Export & Teilen", Icons.Default.IosShare, MaterialTheme.colorScheme.secondary)
            SettingsGroup {
                ListItem(
                    headlineContent = { Text("Als .ics exportieren") },
                    supportingContent = { Text("Kalendereinträge als universelle iCalendar-Datei teilen") },
                    leadingContent = {
                        SettingsIcon(
                            Icons.Default.IosShare,
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    },
                    trailingContent = { ChevronTrailing() },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showIcsRangeDialog = true
                    }
                )
            }

            // ── 4. Feiertage & Region ─────────────────────────────────────
            SettingsSectionHeader("Feiertage", Icons.Default.CalendarToday, MaterialTheme.colorScheme.primary)
            SettingsGroup {
                ListItem(
                    headlineContent = { Text("Bundesland für gesetzliche Feiertage") },
                    supportingContent = {
                        Text("${settings.federalState.displayName} · Feiertage werden automatisch berücksichtigt")
                    },
                    leadingContent = {
                        SettingsIcon(
                            Icons.Default.EventAvailable,
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    },
                    trailingContent = { ChevronTrailing() },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showFederalStateDialog = true
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // ── Dialoge ────────────────────────────────────────────────────────────

    if (showCalendarPickerDialog) {
        CalendarPickerDialog(
            availableCalendars = availableCalendars,
            selectedCalendarId = settings.calendarId,
            onSelect = { cal ->
                viewModel.saveCalendarSettings(
                    enabled = true,
                    calendarId = cal.id,
                    syncTypes = settings.calendarSyncTypes,
                    syncOffice = settings.calendarSyncOffice,
                    syncHomeOffice = settings.calendarSyncHomeOffice,
                    eventPrefix = settings.calendarEventPrefix,
                    noAlarm = settings.calendarEventNoAlarm
                )
                showCalendarPickerDialog = false
            },
            onDismiss = { showCalendarPickerDialog = false }
        )
    }

    if (showFederalStateDialog) {
        CalendarFederalStateDialog(
            selectedState = settings.federalState,
            onSelect = { state ->
                viewModel.updateFederalState(state)
                showFederalStateDialog = false
            },
            onDismiss = { showFederalStateDialog = false }
        )
    }

    if (showSyncRangeDialog) {
        SyncRangeDialog(
            today = viewModel.currentDate(),
            onConfirm = { start, end ->
                showSyncRangeDialog = false
                viewModel.syncAllToCalendar(start, end) { synced, total ->
                    scope.launch {
                        snackbarHostState.showSnackbar("$synced von $total Einträgen synchronisiert")
                    }
                }
            },
            onDismiss = { showSyncRangeDialog = false }
        )
    }

    if (showIcsRangeDialog) {
        IcsExportDialog(
            initialTypes = settings.calendarSyncTypes,
            initialOffice = settings.calendarSyncOffice,
            initialHomeOffice = settings.calendarSyncHomeOffice,
            today = viewModel.currentDate(),
            onConfirm = { start, end, types, office, homeOffice ->
                showIcsRangeDialog = false
                viewModel.exportToIcs(start, end, types, office, homeOffice) { icsContent, count ->
                    pendingIcsCount = count
                    pendingIcsContent = icsContent
                }
            },
            onDismiss = { showIcsRangeDialog = false }
        )
    }

    if (showCalendarTypesDialog) {
        CalendarTypesDialog(
            initialTypes = settings.calendarSyncTypes,
            initialOffice = settings.calendarSyncOffice,
            initialHomeOffice = settings.calendarSyncHomeOffice,
            onConfirm = { types, office, homeOffice ->
                viewModel.saveCalendarSettings(
                    enabled = settings.calendarSyncEnabled,
                    calendarId = settings.calendarId,
                    syncTypes = types,
                    syncOffice = office,
                    syncHomeOffice = homeOffice,
                    eventPrefix = settings.calendarEventPrefix,
                    noAlarm = settings.calendarEventNoAlarm
                )
                showCalendarTypesDialog = false
            },
            onDismiss = { showCalendarTypesDialog = false }
        )
    }
}

internal suspend fun writeIcsContentToUri(
    contentResolver: ContentResolver,
    uri: Uri,
    content: String,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    withContext(ioDispatcher) {
        val stream = contentResolver.openOutputStream(uri)
            ?: throw IOException("Ausgabestream konnte nicht geöffnet werden")
        stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }
}
