package com.flex.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.flex.automation.WorkSessionCoordinator
import com.flex.automation.goAsyncSafe
import com.flex.domain.model.WorkLocation
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SwitchLocationReceiver : BroadcastReceiver() {

    @Inject lateinit var workSessionCoordinator: WorkSessionCoordinator

    companion object {
        const val ACTION_SWITCH_LOCATION = "com.flex.ACTION_SWITCH_LOCATION"
        const val EXTRA_TARGET_LOCATION = "extra_target_location"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SWITCH_LOCATION) return
        val targetLocationName = intent.getStringExtra(EXTRA_TARGET_LOCATION)
        val targetLocation = targetLocationName?.let { runCatching { WorkLocation.valueOf(it) }.getOrNull() }

        goAsyncSafe {
            workSessionCoordinator.switchLocation(targetLocation)
        }
    }
}
