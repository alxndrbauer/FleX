package com.flex.ui.settings

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flex.ui.settings.components.BadgeType
import com.flex.ui.settings.components.GeofenceBadge
import com.flex.ui.settings.components.GeofenceEventHistorySection
import com.flex.ui.settings.components.GeofenceLocationCard
import com.flex.ui.settings.components.GeofenceMapPreviewCard
import com.flex.ui.settings.components.GeofencePermissionsCard
import com.flex.ui.settings.components.GeofenceRadiusCard
import com.flex.ui.settings.components.GeofenceStatusPill
import com.flex.ui.settings.components.formatGeofenceTimestamp
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import kotlinx.coroutines.delay
import java.util.Locale

private const val MAX_LATITUDE = 90.0
private const val MAX_LONGITUDE = 180.0

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeofenceSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val geofenceStatus by viewModel.geofenceStatus.collectAsStateWithLifecycle()
    val geofenceRegistration by viewModel.geofenceRegistration.collectAsStateWithLifecycle()
    val geofenceLastEvent by viewModel.geofenceLastEvent.collectAsStateWithLifecycle()
    val geofenceEventHistory by viewModel.geofenceEventHistory.collectAsStateWithLifecycle()
    var historyExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var geofenceEnabled by remember(settings.geofenceEnabled) { mutableStateOf(settings.geofenceEnabled) }
    var geofenceAddress by remember(settings.geofenceAddress) { mutableStateOf(settings.geofenceAddress) }
    var geofenceLat by remember(settings.geofenceLat) {
        mutableStateOf(if (settings.geofenceLat == 0.0) "" else "%.6f".format(Locale.US, settings.geofenceLat))
    }
    var geofenceLon by remember(settings.geofenceLon) {
        mutableStateOf(if (settings.geofenceLon == 0.0) "" else "%.6f".format(Locale.US, settings.geofenceLon))
    }
    var geofenceRadius by remember(settings.geofenceRadiusMeters) {
        mutableStateOf(settings.geofenceRadiusMeters.toInt().toString())
    }
    var geofenceError by remember { mutableStateOf(false) }
    var missingCoordinateError by remember(settings.geofenceLat, settings.geofenceLon) {
        mutableStateOf(false)
    }
    var geofenceSaved by remember { mutableStateOf(false) }

    val currentRadiusFloat = (geofenceRadius.replace(',', '.').toFloatOrNull() ?: 150f).coerceIn(50f, 1000f)

    val lifecycleOwner = LocalLifecycleOwner.current
    var statusRefreshKey by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) statusRefreshKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(geofenceSaved) {
        if (geofenceSaved) {
            delay(2500)
            geofenceSaved = false
        }
    }

    val enableGeofencingIfValid: () -> Unit = {
        val resolution = resolveGeofenceEnableState(
            latText = geofenceLat,
            lonText = geofenceLon,
            radiusText = geofenceRadius,
            fallbackCoords = settings.geofenceLat to settings.geofenceLon,
            fallbackRadiusMeters = settings.geofenceRadiusMeters
        )
        geofenceEnabled = resolution.enabled
        missingCoordinateError = resolution.showCoordinateError
        resolution.coordinates?.let { coords ->
            viewModel.saveGeofenceSettings(
                true,
                coords.first,
                coords.second,
                resolution.radiusMeters,
                geofenceAddress
            )
        }
    }

    val backgroundLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        statusRefreshKey++
        if (granted) {
            enableGeofencingIfValid()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        statusRefreshKey++
        if (granted) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            } else {
                enableGeofencingIfValid()
            }
        }
    }

    val hasFineLocation = remember(statusRefreshKey) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val hasBackgroundLocation = remember(statusRefreshKey) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    val hasNotificationPermission = remember(statusRefreshKey) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val isLocationEnabled = remember(statusRefreshKey) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        LocationManagerCompat.isLocationEnabled(locationManager)
    }
    val isIgnoringBatteryOpt = remember(statusRefreshKey) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }
    val hasPlayServices = remember(statusRefreshKey) {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }
    val isBackgroundRestricted = remember(statusRefreshKey) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        activityManager.isBackgroundRestricted
    }
    val registrationTime = remember(geofenceRegistration.atEpochMs) {
        geofenceRegistration.atEpochMs?.let { formatGeofenceTimestamp(it) }
    }
    val lastEventTime = remember(geofenceLastEvent.atEpochMs) {
        geofenceLastEvent.atEpochMs?.let { formatGeofenceTimestamp(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Geofencing") },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNavigateBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Card 1: Geofence-Aktivierung & Status ────────────────────
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        if (geofenceEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = if (geofenceEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Büro-Geofencing",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Automatisches Stempeln am Standort",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        GeofenceStatusPill(
                            isEnabled = geofenceEnabled,
                            status = geofenceStatus
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Geofencing aktivieren",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Stempelt ein beim Betreten und aus beim Verlassen des Büros",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = geofenceEnabled,
                            onCheckedChange = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (enabled) {
                                    if (hasFineLocation) {
                                        if (!hasBackgroundLocation) {
                                            backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                        } else {
                                            enableGeofencingIfValid()
                                        }
                                    } else {
                                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    }
                                } else {
                                    geofenceEnabled = false
                                    missingCoordinateError = false
                                    val coords = resolveValidCoordinates(
                                        geofenceLat,
                                        geofenceLon,
                                        settings.geofenceLat,
                                        settings.geofenceLon
                                    ) ?: (0.0 to 0.0)
                                    val radius = geofenceRadius.replace(',', '.').toFloatOrNull()
                                        ?: settings.geofenceRadiusMeters
                                    viewModel.saveGeofenceSettings(
                                        false,
                                        coords.first,
                                        coords.second,
                                        radius,
                                        geofenceAddress
                                    )
                                }
                            }
                        )
                    }

                    // GPS- und Status-Badges
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "System- und Berechtigungsstatus",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isLocationEnabled) {
                            GeofenceBadge(Icons.Default.LocationOn, "Standortdienste an", BadgeType.SUCCESS)
                        } else {
                            GeofenceBadge(Icons.Default.LocationOff, "Standortdienste aus", BadgeType.ERROR) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            }
                        }

                        when {
                            hasFineLocation && hasBackgroundLocation -> {
                                GeofenceBadge(Icons.Default.GpsFixed, "GPS: Immer erlaubt", BadgeType.SUCCESS)
                            }
                            hasFineLocation -> {
                                GeofenceBadge(Icons.Default.GpsNotFixed, "Hintergrund-GPS fehlt", BadgeType.WARNING) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                                }
                            }
                            else -> {
                                GeofenceBadge(Icons.Default.LocationOff, "GPS fehlt", BadgeType.ERROR) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                }
                            }
                        }

                        when (geofenceStatus) {
                            GeofenceStatus.REGISTERED -> GeofenceBadge(
                                Icons.Default.CheckCircle,
                                "Geofence registriert${registrationTime?.let { " · $it" }.orEmpty()}",
                                BadgeType.SUCCESS
                            )
                            GeofenceStatus.FAILED -> GeofenceBadge(
                                Icons.Default.Error,
                                "Registrierung fehlgeschlagen${registrationTime?.let { " · $it" }.orEmpty()}",
                                BadgeType.ERROR
                            )
                            GeofenceStatus.UNKNOWN -> GeofenceBadge(
                                Icons.Default.LocationOn,
                                if (geofenceEnabled) "Noch nicht registriert" else "Dienst inaktiv",
                                BadgeType.NEUTRAL
                            )
                        }

                        when {
                            geofenceLastEvent.atEpochMs == null -> GeofenceBadge(
                                Icons.Default.Info,
                                "Noch kein Geofence-Event",
                                BadgeType.NEUTRAL
                            )
                            geofenceLastEvent.errorCode != null -> {
                                val errorText = when (geofenceLastEvent.errorCode) {
                                    1000 -> "Standort nicht verfügbar"
                                    1001 -> "Zu viele Geofences"
                                    1002 -> "Zu viele PendingIntents"
                                    else -> "Geofence-Fehler ${geofenceLastEvent.errorCode}"
                                }
                                GeofenceBadge(
                                    Icons.Default.Error,
                                    "$errorText${lastEventTime?.let { " · $it" }.orEmpty()}",
                                    BadgeType.ERROR
                                )
                            }
                            else -> {
                                val transitionText = when (geofenceLastEvent.transition) {
                                    1 -> "ENTER"
                                    2 -> "EXIT"
                                    4 -> "DWELL"
                                    else -> "Transition ${geofenceLastEvent.transition}"
                                }
                                GeofenceBadge(
                                    Icons.Default.Info,
                                    "Letztes Event: $transitionText${lastEventTime?.let { " · $it" }.orEmpty()}",
                                    BadgeType.NEUTRAL
                                )
                            }
                        }

                        if (hasPlayServices) {
                            GeofenceBadge(Icons.Default.CheckCircle, "Play Services OK", BadgeType.SUCCESS)
                        } else {
                            GeofenceBadge(Icons.Default.Error, "Play Services fehlen", BadgeType.ERROR)
                        }

                        if (hasNotificationPermission) {
                            GeofenceBadge(Icons.Default.Notifications, "Benachrichtigungen an", BadgeType.SUCCESS)
                        } else {
                            GeofenceBadge(Icons.Default.NotificationsOff, "Benachrichtigungen fehlen", BadgeType.WARNING) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        }

                        if (isIgnoringBatteryOpt) {
                            GeofenceBadge(Icons.Default.BatteryChargingFull, "Akku unbeschränkt", BadgeType.SUCCESS)
                        } else {
                            GeofenceBadge(Icons.Default.BatterySaver, "Akku-Sparmodus aktiv", BadgeType.WARNING) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }
                        }

                        if (isBackgroundRestricted) {
                            GeofenceBadge(Icons.Default.BatterySaver, "Hintergrund eingeschränkt", BadgeType.ERROR) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            }
                        }
                    }

                    GeofenceEventHistorySection(
                        history = geofenceEventHistory,
                        expanded = historyExpanded,
                        onToggleExpanded = { historyExpanded = !historyExpanded },
                        onClearHistory = { viewModel.clearGeofenceEventHistory() }
                    )
                }
            }

            val parsedLat = parseValidLatitude(geofenceLat)
            val parsedLon = parseValidLongitude(geofenceLon)
            val validCoordinates = parseValidCoordinates(geofenceLat, geofenceLon)
            val isZeroOrigin = parsedLat == 0.0 && parsedLon == 0.0
            val isLatError = (geofenceLat.isNotBlank() && parsedLat == null) ||
                isZeroOrigin ||
                (missingCoordinateError && parsedLat == null)
            val isLonError = (geofenceLon.isNotBlank() && parsedLon == null) ||
                isZeroOrigin ||
                (missingCoordinateError && parsedLon == null)

            // ── Card 2: Büro-Standort ─────────────────────────────────────
            GeofenceLocationCard(
                address = geofenceAddress,
                latText = geofenceLat,
                lonText = geofenceLon,
                isError = geofenceError,
                isLatError = isLatError,
                isLonError = isLonError,
                onAddressChange = {
                    geofenceAddress = it
                    geofenceError = false
                },
                onLatChange = {
                    geofenceLat = it.replace(',', '.')
                    geofenceError = false
                    missingCoordinateError = false
                },
                onLonChange = {
                    geofenceLon = it.replace(',', '.')
                    geofenceError = false
                    missingCoordinateError = false
                },
                onGeocodeAddress = {
                    viewModel.geocodeAddress(
                        geofenceAddress,
                        onResult = { lat, lon ->
                            geofenceLat = "%.6f".format(Locale.US, lat)
                            geofenceLon = "%.6f".format(Locale.US, lon)
                            geofenceError = false
                            missingCoordinateError = false
                        },
                        onError = { geofenceError = true }
                    )
                },
                onFetchCurrentLocation = {
                    viewModel.fetchCurrentLocation(
                        onResult = { lat, lon ->
                            geofenceLat = "%.6f".format(Locale.US, lat)
                            geofenceLon = "%.6f".format(Locale.US, lon)
                            geofenceError = false
                            missingCoordinateError = false
                        },
                        onError = { geofenceError = true }
                    )
                }
            )

            // ── Card 3: Radius-Einstellung & Speichern ────────────────────
            GeofenceRadiusCard(
                currentRadiusFloat = currentRadiusFloat,
                canSave = validCoordinates != null,
                isSaved = geofenceSaved,
                onRadiusChange = { geofenceRadius = it },
                onSave = {
                    val (lat, lon) = parseValidCoordinates(geofenceLat, geofenceLon) ?: return@GeofenceRadiusCard
                    viewModel.saveGeofenceSettings(geofenceEnabled, lat, lon, currentRadiusFloat, geofenceAddress)
                    geofenceSaved = true
                }
            )

            // ── Card 4: Map-Vorschau ──────────────────────────────────────
            GeofenceMapPreviewCard(
                lat = validCoordinates?.first ?: 0.0,
                lon = validCoordinates?.second ?: 0.0,
                radiusMeters = currentRadiusFloat
            )

            // ── Card 5: Berechtigungen & Akku ─────────────────────────────
            GeofencePermissionsCard(
                isIgnoringBatteryOpt = isIgnoringBatteryOpt,
                onOpenAppSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
                onDisableBatteryOptimization = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

internal fun parseValidLatitude(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()
        ?.takeIf { it.isFinite() && it in -MAX_LATITUDE..MAX_LATITUDE }

internal fun parseValidLongitude(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()
        ?.takeIf { it.isFinite() && it in -MAX_LONGITUDE..MAX_LONGITUDE }

internal fun parseValidCoordinates(latText: String, lonText: String): Pair<Double, Double>? {
    val lat = parseValidLatitude(latText)
    val lon = parseValidLongitude(lonText)
    return lat?.let { validLat ->
        lon?.takeIf { !(validLat == 0.0 && it == 0.0) }?.let { validLat to it }
    }
}

private fun resolveValidCoordinates(
    latText: String,
    lonText: String,
    fallbackLat: Double,
    fallbackLon: Double
): Pair<Double, Double>? {
    parseValidCoordinates(latText, lonText)?.let { return it }
    val validFallback = fallbackLat.isFinite() &&
        fallbackLon.isFinite() &&
        fallbackLat in -MAX_LATITUDE..MAX_LATITUDE &&
        fallbackLon in -MAX_LONGITUDE..MAX_LONGITUDE &&
        !(fallbackLat == 0.0 && fallbackLon == 0.0)
    return if (validFallback) fallbackLat to fallbackLon else null
}

internal data class GeofenceEnableResolution(
    val enabled: Boolean,
    val coordinates: Pair<Double, Double>?,
    val radiusMeters: Float,
    val showCoordinateError: Boolean
)

internal fun resolveGeofenceEnableState(
    latText: String,
    lonText: String,
    radiusText: String,
    fallbackCoords: Pair<Double, Double>,
    fallbackRadiusMeters: Float
): GeofenceEnableResolution {
    val coords = resolveValidCoordinates(
        latText,
        lonText,
        fallbackCoords.first,
        fallbackCoords.second
    )
    val radius = radiusText.replace(',', '.').toFloatOrNull() ?: fallbackRadiusMeters
    return if (coords != null) {
        GeofenceEnableResolution(
            enabled = true,
            coordinates = coords,
            radiusMeters = radius,
            showCoordinateError = false
        )
    } else {
        GeofenceEnableResolution(
            enabled = false,
            coordinates = null,
            radiusMeters = radius,
            showCoordinateError = true
        )
    }
}
