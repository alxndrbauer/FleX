package com.flex.notification

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BreakWarningScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val clock: Clock
) {
    companion object {
        private const val WORK_TAG = "break_warning"
        private const val SIX_HOURS_MINUTES = 360L
    }

    /**
     * Schedules a notification for 6 hours after [clockInTime].
     * If the 6h mark has already passed, schedules immediately.
     * Replaces any previously scheduled warning.
     */
    fun scheduleWarning(clockInTime: LocalTime) {
        val now = LocalDateTime.now(clock)
        val deadline = LocalDate.now(clock).atTime(clockInTime).plusHours(6)
        val delayMinutes = Duration.between(now, deadline).toMinutes().coerceAtLeast(0L)

        val request = OneTimeWorkRequestBuilder<BreakWarningWorker>()
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .addTag(WORK_TAG)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_TAG, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelWarning() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_TAG)
    }
}
