package com.flex

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.flex.automation.AutomationRestorer
import com.flex.data.holidays.HolidaySyncService
import com.flex.data.local.AppIconPreferences
import com.flex.data.local.PausePreferences
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FlexApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var automationRestorer: AutomationRestorer

    @Inject
    lateinit var holidaySyncService: HolidaySyncService

    @Inject
    lateinit var autoBookPlannedDays: com.flex.domain.usecase.AutoBookPlannedDaysUseCase

    @Inject
    lateinit var dataChangeEventBus: com.flex.domain.events.DataChangeEventBus

    @Inject
    lateinit var pausePreferences: PausePreferences

    override fun onCreate() {
        // Fix PackageManager alias state before Hilt init — prevents stuck launcher icon
        AppIconPreferences.fixOnStartup(this)
        super.onCreate()
        clearStalePauseOnStartup()
        observeDataChanges()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Restore WiFi and re-register the office geofence, synthesizing ENTER only if
                // no clocked block exists yet today.
                automationRestorer.restoreSmart(source = "App-Start")
            } catch (e: Exception) {
                Log.e("FlexApplication", "Failed to restore automation: ${e.message}")
            }
            try {
                holidaySyncService.syncForCurrentAndNextYear()
            } catch (e: Exception) {
                Log.e("FlexApplication", "Failed to sync holidays: ${e.message}")
            }
            try {
                autoBookPlannedDays()
            } catch (e: Exception) {
                Log.e("FlexApplication", "Failed to auto-book planned days: ${e.message}")
            }
        }
    }

    internal fun clearStalePauseOnStartup() {
        pausePreferences.clearIfStale()
    }

    internal fun observeDataChanges(
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        onDataChange: suspend () -> Unit = {
            com.flex.widget.FlexWidgetUpdater.updateAll(this@FlexApplication)
        }
    ): Job {
        return scope.launch {
            dataChangeEventBus.events.collect {
                try {
                    onDataChange()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("FlexApplication", "Failed to update widgets on data change", e)
                }
            }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
