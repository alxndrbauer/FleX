package com.flex

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.rememberNavController
import com.flex.automation.AutomationRestorer
import com.flex.automation.WorkSessionCoordinator
import com.flex.data.local.OnboardingPreferences
import com.flex.data.local.ThemePreferences
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.ThemeMode
import com.flex.domain.model.WorkLocation
import com.flex.ui.navigation.FlexNavGraph
import com.flex.ui.navigation.Screen
import com.flex.ui.theme.FlexTheme
import com.flex.ui.theme.LocalGaugeColorScheme
import com.flex.ui.update.AppUpdateViewModel
import com.flex.ui.update.UpdateDialog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

internal const val SHORTCUT_ACTION_EXTRA = "shortcut_action"
internal const val HOLIDAY_CLOCK_IN_BLOCKED_MSG = "Feiertag – Einstempeln nicht möglich"

internal fun shouldHandleShortcutOnCreate(hasSavedInstanceState: Boolean): Boolean = !hasSavedInstanceState

internal fun shouldNavigateShortcutEvent(onboardingCompleted: Boolean): Boolean = onboardingCompleted

internal fun handleShortcutAction(
    intent: Intent?,
    isNewIntent: Boolean,
    onboardingCompleted: Boolean,
    onClockIn: (WorkLocation) -> Unit,
    onNavigateMonthNewIntent: (String) -> Unit,
    onSetInitialRoute: (String) -> Unit
) {
    when (intent?.getStringExtra(SHORTCUT_ACTION_EXTRA)) {
        "CLOCK_IN_OFFICE" -> onClockIn(WorkLocation.OFFICE)
        "CLOCK_IN_HOME_OFFICE" -> onClockIn(WorkLocation.HOME_OFFICE)
        "NAVIGATE_MONTH" -> {
            val monthRoute = Screen.Month.createRoute()
            if (isNewIntent) {
                if (shouldNavigateShortcutEvent(onboardingCompleted)) {
                    onNavigateMonthNewIntent(monthRoute)
                }
            } else {
                onSetInitialRoute(monthRoute)
            }
        }
    }
    intent?.removeExtra(SHORTCUT_ACTION_EXTRA)
}

internal suspend fun performShortcutClockIn(
    location: WorkLocation,
    today: LocalDate,
    workSessionCoordinator: WorkSessionCoordinator,
    onHolidayBlocked: () -> Unit
) {
    val clockedIn = workSessionCoordinator.clockIn(location)
    if (!clockedIn && PublicHolidays.isHoliday(today)) {
        onHolidayBlocked()
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var themePreferences: ThemePreferences
    @Inject lateinit var onboardingPreferences: OnboardingPreferences
    @Inject lateinit var workSessionCoordinator: WorkSessionCoordinator
    @Inject lateinit var automationRestorer: AutomationRestorer
    @Inject lateinit var clock: Clock

    private val updateViewModel: AppUpdateViewModel by viewModels()
    private val initialRouteState = mutableStateOf<String?>(null)
    private val navigationEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* no-op */ }

    private val requestPromotedPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* no-op */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (shouldHandleShortcutOnCreate(hasSavedInstanceState = savedInstanceState != null)) {
            handleShortcutIntent(intent, isNewIntent = false)
        }
        requestNotificationPermissionIfNeeded()
        requestPromotedNotificationPermissionIfNeeded()
        window.decorView.isForceDarkAllowed = false
        enableEdgeToEdge()
        setContent {
            val themeMode by themePreferences.themeModeFlow.collectAsState()
            val gaugeColorScheme by themePreferences.gaugeColorSchemeFlow.collectAsState()
            val onboardingCompleted by onboardingPreferences.completedFlow.collectAsState()
            val updateState by updateViewModel.uiState.collectAsState()
            val navController = rememberNavController()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
                ThemeMode.SYSTEM -> systemDark
            }
            val isAmoled = themeMode == ThemeMode.AMOLED
            val dynamicColor = !isAmoled

            LaunchedEffect(navController) {
                navigationEvents.collect { route ->
                    if (shouldNavigateShortcutEvent(onboardingPreferences.completedFlow.value)) {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }

            LaunchedEffect(updateState.errorMessage) {
                updateState.errorMessage?.let { message ->
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                    updateViewModel.clearError()
                }
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            FlexTheme(
                darkTheme = darkTheme,
                amoled = isAmoled,
                dynamicColor = dynamicColor
            ) {
                CompositionLocalProvider(
                    LocalGaugeColorScheme provides gaugeColorScheme
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        FlexNavGraph(
                            onboardingCompleted = onboardingCompleted,
                            onOnboardingFinished = { onboardingPreferences.setCompleted() },
                            onOnboardingReset = { onboardingPreferences.reset() },
                            initialRoute = initialRouteState.value,
                            onInitialRouteConsumed = { initialRouteState.value = null },
                            navController = navController
                        )
                    }
                }
                updateState.pendingUpdate?.let { update ->
                    UpdateDialog(
                        updateInfo = update,
                        isDownloading = updateState.isDownloading,
                        onDismiss = updateViewModel::dismissUpdate,
                        onUpdate = updateViewModel::startUpdate
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            runCatching { automationRestorer.healGeofenceIfStale() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent, isNewIntent = true)
    }

    private fun handleShortcutIntent(intent: Intent?, isNewIntent: Boolean) {
        handleShortcutAction(
            intent = intent,
            isNewIntent = isNewIntent,
            onboardingCompleted = onboardingPreferences.completedFlow.value,
            onClockIn = { location ->
                lifecycleScope.launch {
                    performShortcutClockIn(
                        location = location,
                        today = LocalDate.now(clock),
                        workSessionCoordinator = workSessionCoordinator,
                        onHolidayBlocked = {
                            Toast.makeText(
                                this@MainActivity,
                                HOLIDAY_CLOCK_IN_BLOCKED_MSG,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            },
            onNavigateMonthNewIntent = { monthRoute -> navigationEvents.tryEmit(monthRoute) },
            onSetInitialRoute = { monthRoute -> initialRouteState.value = monthRoute }
        )
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun requestPromotedNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 36 &&
            ContextCompat.checkSelfPermission(this, "android.permission.POST_PROMOTED_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED
        ) {
            requestPromotedPermission.launch("android.permission.POST_PROMOTED_NOTIFICATIONS")
        }
    }
}
