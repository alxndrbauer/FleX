package com.flex.geofence

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.flex.automation.WorkSessionCoordinator
import com.flex.automation.goAsyncSafe
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class GeofenceUndoReceiver : BroadcastReceiver() {

    @Inject lateinit var workSessionCoordinator: WorkSessionCoordinator

    override fun onReceive(context: Context, intent: Intent) {
        goAsyncSafe {
            workSessionCoordinator.undoAutoClock()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(GeofenceNotificationHelper.NOTIF_ID)
        }
    }
}
