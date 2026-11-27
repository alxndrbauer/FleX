package com.flex.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.appwidget.action.ActionCallback
import com.flex.domain.model.WorkLocation
import dagger.hilt.android.EntryPointAccessors

class ClockInAction : ActionCallback {
    companion object {
        const val KEY_LOCATION = "action_clock_in_location"
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: androidx.glance.action.ActionParameters
    ) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            FlexWidgetEntryPoint::class.java
        )
        val locationStr = parameters[androidx.glance.action.ActionParameters.Key<String>(KEY_LOCATION)]
        val location = locationStr?.let { runCatching { WorkLocation.valueOf(it) }.getOrNull() }
            ?: WorkLocation.OFFICE

        Log.d("FlexWidget", "ClockInAction triggered for location: $location")
        if (!entryPoint.workSessionCoordinator().clockIn(location)) {
            FlexWidgetUpdater.updateAll(context)
        }
    }
}

class ClockOutAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: androidx.glance.action.ActionParameters
    ) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            FlexWidgetEntryPoint::class.java
        )
        val dataProvider = entryPoint.flexWidgetDataProvider()
        val state = dataProvider.getWidgetState()
        if (!state.isClockRunning && !state.isPaused) {
            return
        }

        Log.d("FlexWidget", "ClockOutAction triggered")
        entryPoint.workSessionCoordinator().clockOut()
    }
}

class PauseAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: androidx.glance.action.ActionParameters
    ) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            FlexWidgetEntryPoint::class.java
        )
        val isPaused = entryPoint.pausePreferences().isPaused
        Log.d("FlexWidget", "PauseAction triggered (currently paused: $isPaused)")
        if (isPaused) {
            entryPoint.workSessionCoordinator().resume()
        } else {
            entryPoint.workSessionCoordinator().pause()
        }
    }
}

class SwitchLocationAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: androidx.glance.action.ActionParameters
    ) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            FlexWidgetEntryPoint::class.java
        )
        Log.d("FlexWidget", "SwitchLocationAction triggered")
        entryPoint.workSessionCoordinator().switchLocation()
    }
}

class QuickLocationAction : ActionCallback {
    companion object {
        const val KEY_LOCATION = "action_quick_location"
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: androidx.glance.action.ActionParameters
    ) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            FlexWidgetEntryPoint::class.java
        )
        val locationStr = parameters[androidx.glance.action.ActionParameters.Key<String>(KEY_LOCATION)]
        val targetLocation = locationStr?.let { runCatching { WorkLocation.valueOf(it) }.getOrNull() }
            ?: WorkLocation.OFFICE

        Log.d("FlexWidget", "QuickLocationAction triggered for location: $targetLocation")
        val dataProvider = entryPoint.flexWidgetDataProvider()
        val state = dataProvider.getWidgetState()

        if (state.isClockRunning) {
            if (state.currentLocation == targetLocation) {
                return
            }
            entryPoint.workSessionCoordinator().switchLocation(targetLocation)
        } else {
            entryPoint.workSessionCoordinator().clockIn(targetLocation)
        }
    }
}
