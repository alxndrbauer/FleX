package com.flex.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import com.flex.MainActivity
import com.flex.R
import com.flex.domain.model.ProjectedEndTime
import com.flex.domain.model.WorkLocation
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkTimerNotificationBuilder @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val clock: Clock
) {
    fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Laufende Arbeitszeit",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Zeigt die aktive Arbeitszeit in der Statusleiste"
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun buildInitialForegroundNotification(isPaused: Boolean, pauseStartTime: Long): Notification {
        val title = if (isPaused) "Pause läuft" else "Arbeitszeit läuft"
        return if (Build.VERSION.SDK_INT >= 36) {
            val text = if (isPaused) "Pause" else "0m"
            val startTime = if (isPaused) pauseStartTime else clock.millis()
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setColor(context.getColor(android.R.color.system_accent1_500))
                .setShortCriticalText(text)
                .setWhen(startTime)
                .setUsesChronometer(true)
                .setShowWhen(true)
                .setOngoing(true)
                .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        } else {
            buildLegacyNotification(
                title = title,
                content = if (isPaused) "In Pause" else "Starte...",
                subText = null,
                progress = 0,
                progressMax = 0,
                location = null,
                startEpoch = null
            )
        }
    }

    fun buildRunningNotification(
        title: String,
        content: String,
        subText: String,
        netMinutes: Long,
        targetMinutes: Long,
        isOvertime: Boolean,
        runningBlockStart: LocalTime,
        breakMinutes: Long,
        location: WorkLocation,
        progress: Int,
        progressMax: Int
    ): Notification {
        // Offset setWhen by the deducted break so the chronometer shows net time, not gross time.
        val startEpoch = computeStartEpochMillis(runningBlockStart, breakMinutes)

        return if (Build.VERSION.SDK_INT >= 36) {
            val targetLocation = if (location == WorkLocation.OFFICE) WorkLocation.HOME_OFFICE else WorkLocation.OFFICE
            val switchLabel = if (targetLocation == WorkLocation.HOME_OFFICE) "Zu Home-Office" else "Zu Büro"
            buildProgressStyleNotification(
                title = title,
                content = content,
                subText = subText,
                shortCriticalText = formatShortDuration(netMinutes),
                whenEpoch = startEpoch,
                netMinutes = netMinutes,
                targetMinutes = targetMinutes,
                isOvertime = isOvertime,
                actions = listOf(
                    Notification.Action.Builder(null, switchLabel, switchLocationIntent(targetLocation)).build(),
                    Notification.Action.Builder(null, "Pause", pauseIntent()).build(),
                    Notification.Action.Builder(null, "Ausstempeln", clockOutIntent()).build()
                )
            )
        } else {
            buildLegacyNotification(
                title = title,
                content = content,
                subText = subText,
                progress = progress,
                progressMax = progressMax,
                location = location,
                startEpoch = startEpoch
            )
        }
    }

    internal fun computeStartEpochMillis(
        runningBlockStart: LocalTime,
        breakMinutes: Long
    ): Long = LocalDate.now(clock)
        .atTime(runningBlockStart)
        .atZone(clock.zone)
        .toInstant()
        .toEpochMilli() + breakMinutes * MILLIS_PER_MINUTE

    fun buildPauseNotification(
        pauseStartTime: Long,
        netMinutes: Long,
        targetMinutes: Long,
        location: WorkLocation,
        isBusinessTrip: Boolean = false
    ): Notification {
        val locationLabel = resolveNotificationLocationLabel(location, isBusinessTrip)
        val flexDelta = netMinutes - targetMinutes
        val content = "${formatDuration(netMinutes)} / ${formatDuration(targetMinutes)} · $locationLabel"
        val subText = "Flexzeit: ${formatFlexDelta(flexDelta)}"

        return if (Build.VERSION.SDK_INT >= 36) {
            buildProgressStyleNotification(
                title = "Pause läuft",
                content = content,
                subText = subText,
                shortCriticalText = "Pause",
                whenEpoch = pauseStartTime,
                netMinutes = netMinutes,
                targetMinutes = targetMinutes,
                isOvertime = netMinutes > targetMinutes,
                actions = listOf(
                    Notification.Action.Builder(null, "Weiterarbeiten", resumeWorkIntent()).build(),
                    Notification.Action.Builder(null, "Ausstempeln", clockOutIntent()).build()
                )
            )
        } else {
            buildLegacyPauseNotification(pauseStartTime, netMinutes, targetMinutes, content, subText)
        }
    }

    // ── API 36+: ProgressStyle mit Etappen ──────────────────────────────────

    @RequiresApi(36)
    private fun buildProgressStyleNotification(
        title: String,
        content: String,
        subText: String,
        shortCriticalText: String,
        whenEpoch: Long,
        netMinutes: Long,
        targetMinutes: Long,
        isOvertime: Boolean,
        actions: List<Notification.Action>
    ): Notification {
        val primaryColor = context.getColor(android.R.color.system_accent1_500)
        val progressStyle = createProgressStyle(
            netMinutes = netMinutes,
            targetMinutes = targetMinutes,
            isOvertime = isOvertime,
            primaryColor = primaryColor
        )

        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(primaryColor)
            .setShortCriticalText(shortCriticalText)
            .setContentTitle(title)
            .setContentText(content)
            .setSubText(subText)
            .setWhen(whenEpoch)
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setContentIntent(mainActivityIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .apply { actions.forEach(::addAction) }
            .setStyle(progressStyle)
            .build()
    }

    @RequiresApi(36)
    private fun createProgressStyle(
        netMinutes: Long,
        targetMinutes: Long,
        isOvertime: Boolean,
        primaryColor: Int
    ): Notification.ProgressStyle {
        val trackerIcon = Icon.createWithResource(context, R.drawable.ic_notification)
            .setTint(primaryColor)

        val spec = createProgressStyleSpec(
            netMinutes = netMinutes,
            targetMinutes = targetMinutes,
            isOvertime = isOvertime
        )

        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(spec.progress)
            .setProgressTrackerIcon(trackerIcon)

        spec.segmentLengths.forEach { length ->
            progressStyle.addProgressSegment(Notification.ProgressStyle.Segment(length))
        }
        spec.pointPositions.forEach { position ->
            progressStyle.addProgressPoint(Notification.ProgressStyle.Point(position))
        }

        return progressStyle
    }

    // ── API < 36: Standard NotificationCompat ───────────────────────────────

    private fun buildLegacyNotification(
        title: String,
        content: String,
        subText: String?,
        progress: Int,
        progressMax: Int,
        location: WorkLocation?,
        startEpoch: Long? = null
    ) = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(content)
        .apply { if (subText != null) setSubText(subText) }
        .setContentIntent(mainActivityIntent())
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .apply {
            if (startEpoch != null) {
                setWhen(startEpoch)
                setUsesChronometer(true)
                setShowWhen(true)
            }
            if (progressMax > 0) setProgress(progressMax, progress.coerceAtMost(progressMax), false)
            if (location != null) {
                val targetLocation = if (location == WorkLocation.OFFICE) WorkLocation.HOME_OFFICE else WorkLocation.OFFICE
                val switchLabel = if (targetLocation == WorkLocation.HOME_OFFICE) "Zu Home-Office" else "Zu Büro"
                addAction(0, switchLabel, switchLocationIntent(targetLocation))
                addAction(0, "Pause", pauseIntent())
            }
        }
        .addAction(0, "Ausstempeln", clockOutIntent())
        .build()

    private fun buildLegacyPauseNotification(
        pauseStartTime: Long,
        netMinutes: Long,
        targetMinutes: Long,
        content: String,
        subText: String
    ): Notification {
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Pause läuft")
            .setContentText(content)
            .setSubText(subText)
            .setContentIntent(mainActivityIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setWhen(pauseStartTime)
            .setUsesChronometer(true)
            .setShowWhen(true)
            .apply {
                if (targetMinutes > 0) {
                    setProgress(targetMinutes.toInt(), netMinutes.coerceAtMost(targetMinutes).toInt(), false)
                }
            }
            .addAction(0, "Weiterarbeiten", resumeWorkIntent())
            .addAction(0, "Ausstempeln", clockOutIntent())
            .build()
    }

    // ── Intents ─────────────────────────────────────────────────────────────

    private fun switchLocationIntent(targetLocation: WorkLocation): PendingIntent {
        val intent = Intent(context, SwitchLocationReceiver::class.java).apply {
            action = SwitchLocationReceiver.ACTION_SWITCH_LOCATION
            putExtra(SwitchLocationReceiver.EXTRA_TARGET_LOCATION, targetLocation.name)
        }
        return PendingIntent.getBroadcast(
            context,
            100 + targetLocation.ordinal,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pauseIntent(): PendingIntent {
        val intent = Intent(context, PauseReceiver::class.java).apply {
            action = PauseReceiver.ACTION_PAUSE
        }
        return PendingIntent.getBroadcast(
            context, 102, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun resumeWorkIntent(): PendingIntent {
        val intent = Intent(context, ResumeWorkReceiver::class.java).apply {
            action = ResumeWorkReceiver.ACTION_RESUME_WORK
        }
        return PendingIntent.getBroadcast(
            context, 103, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun mainActivityIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun clockOutIntent(): PendingIntent {
        val intent = Intent(context, NotificationActionActivity::class.java).apply {
            action = NotificationActionActivity.ACTION_CLOCK_OUT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        return PendingIntent.getActivity(
            context, 104, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val CHANNEL_ID = "work_timer_channel"
        private const val MILLIS_PER_MINUTE = 60_000L

        fun formatDuration(minutes: Long): String {
            val h = minutes / 60
            val m = minutes % 60
            return if (h == 0L) "${m}min" else "${h}h ${m}min"
        }

        fun formatShortDuration(minutes: Long): String {
            val h = minutes / 60
            val m = minutes % 60
            return if (h == 0L) "${m}m" else "${h}h ${m}m"
        }

        fun formatFlexDelta(deltaMinutes: Long): String {
            val sign = if (deltaMinutes >= 0) "+" else "-"
            val abs = kotlin.math.abs(deltaMinutes)
            val h = abs / 60
            val m = abs % 60
            return if (h == 0L) "$sign${m}min" else "$sign${h}h ${m}min"
        }

        fun buildNotificationContent(
            netMinutes: Long,
            targetMinutes: Long,
            locationLabel: String,
            isOvertime: Boolean,
            projectedEndTime: ProjectedEndTime? = null
        ): String {
            return if (isOvertime) {
                "${formatDuration(netMinutes)} · $locationLabel"
            } else {
                val endPart = if (projectedEndTime != null && targetMinutes > 0 && netMinutes < targetMinutes) {
                    " · Ende ${projectedEndTime.formatCompact()}"
                } else {
                    ""
                }
                "${formatDuration(netMinutes)} / ${formatDuration(targetMinutes)} · $locationLabel$endPart"
            }
        }
    }
}
