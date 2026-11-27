package com.flex.geofence

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.flex.automation.WorkSessionCoordinator
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class ClockOutWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val workSessionCoordinator: WorkSessionCoordinator,
    private val notificationHelper: GeofenceNotificationHelper
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val clocked = workSessionCoordinator.clockOut()
        if (clocked) {
            notificationHelper.showClockOutNotification()
        }
        return Result.success()
    }
}
