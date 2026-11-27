package com.flex.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.flex.automation.WorkSessionCoordinator
import com.flex.automation.goAsyncSafe
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PauseReceiver : BroadcastReceiver() {

    @Inject lateinit var workSessionCoordinator: WorkSessionCoordinator

    companion object {
        const val ACTION_PAUSE = "com.flex.ACTION_PAUSE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d("PauseReceiver", "onReceive: action=${intent.action}")
        if (intent.action != ACTION_PAUSE) return
        goAsyncSafe {
            val paused = workSessionCoordinator.pause()
            Log.d("PauseReceiver", "pause result: $paused")
        }
    }
}
