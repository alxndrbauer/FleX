package com.flex.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.flex.automation.WorkSessionCoordinator
import com.flex.automation.goAsyncSafe
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ResumeWorkReceiver : BroadcastReceiver() {

    @Inject lateinit var workSessionCoordinator: WorkSessionCoordinator

    companion object {
        const val ACTION_RESUME_WORK = "com.flex.ACTION_RESUME_WORK"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RESUME_WORK) return
        goAsyncSafe {
            workSessionCoordinator.resume()
        }
    }
}
