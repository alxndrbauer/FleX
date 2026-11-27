package com.flex.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.flex.automation.WorkSessionCoordinator
import com.flex.automation.goAsyncSafe
import com.flex.data.local.GeofencePreferences
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofenceStatusCodes
import com.google.android.gms.location.GeofencingEvent
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@AndroidEntryPoint
class GeofenceReceiver : BroadcastReceiver() {

    @Inject lateinit var workSessionCoordinator: WorkSessionCoordinator
    @Inject lateinit var notificationHelper: GeofenceNotificationHelper
    @Inject lateinit var geofencePreferences: GeofencePreferences
    @Inject lateinit var keepAliveScheduler: GeofenceKeepAliveScheduler
    @Inject lateinit var clock: Clock

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent)
        if (event == null) {
            Log.e(TAG, "GeofencingEvent.fromIntent returned null")
            geofencePreferences.recordEvent(
                transition = null,
                errorCode = -1,
                atEpochMs = clock.millis(),
                detail = "Leeres Event"
            )
            return
        }
        if (event.hasError()) {
            Log.e(TAG, "Geofence event error: ${event.errorCode}")
            geofencePreferences.recordEvent(
                transition = null,
                errorCode = event.errorCode,
                atEpochMs = clock.millis()
            )
            if (event.errorCode == GeofenceStatusCodes.GEOFENCE_NOT_AVAILABLE) {
                keepAliveScheduler.scheduleImmediateRetry()
            }
            return
        }

        val eventMillis = clock.millis()
        goAsyncSafe {
            when (event.geofenceTransition) {
                Geofence.GEOFENCE_TRANSITION_ENTER,
                Geofence.GEOFENCE_TRANSITION_DWELL -> {
                    Log.d(TAG, "Geofence transition=${event.geofenceTransition} → clock in")
                    // ENTER: sofort wenn Geofence betreten oder GPS-Signal zurückkehrt
                    // DWELL: nach 60s kontinuierlichem Aufenthalt (Backup)
                    runCatching {
                        WorkManager.getInstance(context).cancelUniqueWork(CLOCK_OUT_WORK)
                    }.onFailure {
                        Log.e(TAG, "Failed to cancel pending clock-out: ${it.message}", it)
                    }
                    val blockId = workSessionCoordinator.autoClockIn()
                    val detail = if (blockId != null) "Eingestempelt" else "Bereits eingestempelt"
                    geofencePreferences.recordEvent(
                        transition = event.geofenceTransition,
                        errorCode = null,
                        atEpochMs = eventMillis,
                        detail = detail
                    )
                    if (blockId != null) {
                        notificationHelper.showClockInNotification()
                        Log.d(TAG, "Auto clock-in created block $blockId")
                    } else {
                        Log.d(TAG, "Auto clock-in skipped (already clocked in)")
                    }
                }
                Geofence.GEOFENCE_TRANSITION_EXIT -> {
                    Log.d(TAG, "Geofence transition=EXIT → schedule clock out")
                    geofencePreferences.recordEvent(
                        transition = event.geofenceTransition,
                        errorCode = null,
                        atEpochMs = eventMillis,
                        detail = "Ausstempeln geplant (30s)"
                    )
                    // Schedule delayed clock-out via WorkManager (30s)
                    // BroadcastReceiver goAsync() budget (~10s) is too short for delays
                    val request = OneTimeWorkRequestBuilder<ClockOutWorker>()
                        .setInitialDelay(30, TimeUnit.SECONDS)
                        .build()
                    WorkManager.getInstance(context)
                        .enqueueUniqueWork(CLOCK_OUT_WORK, ExistingWorkPolicy.REPLACE, request)
                }
            }
        }
    }

    private companion object {
        const val TAG = "GeofenceReceiver"
        const val CLOCK_OUT_WORK = "geofence_clock_out"
    }
}
