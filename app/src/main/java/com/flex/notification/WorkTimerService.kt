package com.flex.notification

import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.os.IBinder
import android.service.quicksettings.TileService
import android.util.Log
import com.flex.data.local.PausePreferences
import com.flex.domain.model.DayType
import com.flex.domain.model.ProjectedEndTime
import com.flex.domain.model.WorkLocation
import com.flex.domain.model.getDailyWorkTargetMinutes
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateProjectedEndTimeUseCase
import com.flex.tile.QuickSettingsTileService
import com.flex.widget.FlexWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

@AndroidEntryPoint
class WorkTimerService : Service() {

    @Inject lateinit var workDayRepository: WorkDayRepository
    @Inject lateinit var calculateDayWorkTime: CalculateDayWorkTimeUseCase
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var pausePreferences: PausePreferences
    @Inject lateinit var calculateProjectedEndTime: CalculateProjectedEndTimeUseCase
    @Inject lateinit var notificationBuilder: WorkTimerNotificationBuilder
    @Inject lateinit var clock: Clock

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    companion object {
        const val NOTIF_ID = 2002
        const val ACTION_UPDATE = "com.flex.ACTION_UPDATE_WORK_TIMER"

        fun formatDuration(minutes: Long): String =
            WorkTimerNotificationBuilder.formatDuration(minutes)

        fun formatShortDuration(minutes: Long): String =
            WorkTimerNotificationBuilder.formatShortDuration(minutes)

        fun formatFlexDelta(deltaMinutes: Long): String =
            WorkTimerNotificationBuilder.formatFlexDelta(deltaMinutes)

        fun buildNotificationContent(
            netMinutes: Long,
            targetMinutes: Long,
            locationLabel: String,
            isOvertime: Boolean,
            projectedEndTime: ProjectedEndTime? = null
        ): String = WorkTimerNotificationBuilder.buildNotificationContent(
            netMinutes = netMinutes,
            targetMinutes = targetMinutes,
            locationLabel = locationLabel,
            isOvertime = isOvertime,
            projectedEndTime = projectedEndTime
        )
    }

    private var timerJob: Job? = null
    private val updateTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onCreate() {
        super.onCreate()
        notificationBuilder.createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pauseState = prepareStartCommandPauseState(pausePreferences)
        val isPaused = pauseState.isPaused
        Log.d(
            "WorkTimerService",
            "onStartCommand: action=${intent?.action}, isPaused=$isPaused, pauseStartTime=${pauseState.pauseStartTime}"
        )
        startForeground(
            NOTIF_ID,
            notificationBuilder.buildInitialForegroundNotification(isPaused, pauseState.pauseStartTime)
        )

        if (intent?.action == ACTION_UPDATE && timerJob?.isActive == true) {
            Log.d("WorkTimerService", "Handling ACTION_UPDATE: emitting updateTrigger")
            updateTrigger.tryEmit(Unit)
            updateQuickSettingsTile()
            return START_STICKY
        }

        timerJob?.cancel()
        timerJob = serviceScope.launch {
            val currentDate = MutableStateFlow(LocalDate.now(clock))
            val tickerFlow = flow {
                while (true) {
                    refreshDateAndPauseState(clock, currentDate, pausePreferences)
                    emit(Unit)
                    delay(60_000L)
                }
            }
            @OptIn(ExperimentalCoroutinesApi::class)
            val workDayFlow = currentDate.flatMapLatest { date ->
                workDayRepository.getWorkDay(date)
            }
            combine(
                workDayFlow,
                updateTrigger.onStart { emit(Unit) },
                tickerFlow
            ) { workDay, _, _ -> workDay }
                .collect { workDay ->
                    val now = LocalTime.now(clock)
                    val allBlocks = workDay?.timeBlocks ?: emptyList()
                    val runningBlock = allBlocks.find { it.endTime == null }
                    val collectAction = resolveTimerCollectAction(workDay, pausePreferences, calculateDayWorkTime)
                    val currentPaused = collectAction is TimerCollectAction.Paused
                    Log.d("WorkTimerService", "collect: runningBlock=$runningBlock, isPaused=$currentPaused, allBlocksCount=${allBlocks.size}")

                    if (collectAction is TimerCollectAction.StopService) {
                        Log.d("WorkTimerService", "STOPPING foreground service! runningBlock=null, isPaused=false")
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        try {
                            getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
                        } catch (_: Exception) {}
                        stopSelf()
                        updateQuickSettingsTile()
                        FlexWidgetUpdater.updateAll(this@WorkTimerService)
                        timerJob?.cancel()
                        return@collect
                    }

                    val settings = settingsRepository.getSettings().first()
                    val workTimeRules = settingsRepository.getWorkTimeRules().first()
                    val today = LocalDate.now(clock)
                    val rule = settingsRepository.getWorkTimeRuleForDate(today, workTimeRules)
                    val targetMinutes = getDailyWorkTargetMinutes(
                        today,
                        workDay?.dayType,
                        settings.dailyWorkMinutes,
                        rule
                    ).toLong()

                    val notification = if (runningBlock != null) {
                        if (pausePreferences.isPaused) {
                            pausePreferences.clearPause()
                        }

                        // Net work time across ALL blocks for today (completed + running)
                        val blocksForCalc = allBlocks.map { if (it.endTime == null) it.copy(endTime = now) else it }
                        val isBusinessTrip = workDay?.dayType == DayType.BUSINESS_TRIP
                        val workTimeResult = calculateDayWorkTime(blocksForCalc, isBusinessTrip = isBusinessTrip)
                        val netMinutes = workTimeResult.netMinutes
                        val flexDelta = netMinutes - targetMinutes

                        val locationLabel = if (isBusinessTrip) {
                            "Dienstreise"
                        } else {
                            when (runningBlock.location) {
                                WorkLocation.OFFICE -> "Büro"
                                WorkLocation.HOME_OFFICE -> "Home-Office"
                            }
                        }

                        val breakMinutes = workTimeResult.breakMinutes
                        val hasRealBreak = allBlocks.count { it.endTime != null } >= 1
                        val breakPart = if (breakMinutes > 0 && hasRealBreak)
                            "Pause: ${formatDuration(breakMinutes)}"
                        else null

                        val isOvertime = flexDelta > 0
                        val projectedEndTime = if (!isOvertime && targetMinutes > 0) {
                            calculateProjectedEndTime(
                                workDay?.timeBlocks ?: emptyList(),
                                targetMinutes.toInt(),
                                LocalTime.now(clock),
                                isBusinessTrip
                            )
                        } else {
                            null
                        }

                        val title: String
                        val content: String
                        val subText: String
                        val progress: Int
                        val progressMax: Int

                        if (isOvertime) {
                            title = "Ziel erreicht"
                            content = buildNotificationContent(
                                netMinutes = netMinutes,
                                targetMinutes = targetMinutes,
                                locationLabel = locationLabel,
                                isOvertime = true,
                                projectedEndTime = null
                            )
                            val overtimePart = "Überstunden: ${formatFlexDelta(flexDelta)}"
                            subText = listOfNotNull(overtimePart, breakPart).joinToString("  ·  ")
                            progress = netMinutes.toInt()
                            progressMax = netMinutes.toInt() // full bar effectively
                        } else {
                            title = "Arbeitszeit läuft"
                            content = buildNotificationContent(
                                netMinutes = netMinutes,
                                targetMinutes = targetMinutes,
                                locationLabel = locationLabel,
                                isOvertime = false,
                                projectedEndTime = projectedEndTime
                            )
                            val flexPart = "Flexzeit: ${formatFlexDelta(flexDelta)}"
                            subText = listOfNotNull(breakPart, flexPart).joinToString("  ·  ")
                            progress = netMinutes.toInt()
                            progressMax = targetMinutes.toInt()
                        }

                        notificationBuilder.buildRunningNotification(
                            title = title,
                            content = content,
                            subText = subText,
                            netMinutes = netMinutes,
                            targetMinutes = targetMinutes,
                            isOvertime = isOvertime,
                            runningBlockStart = runningBlock.startTime,
                            breakMinutes = workTimeResult.breakMinutes,
                            location = runningBlock.location,
                            progress = progress,
                            progressMax = progressMax
                        )
                    } else {
                        val pausedAction = collectAction as TimerCollectAction.Paused
                        notificationBuilder.buildPauseNotification(
                            pauseStartTime = pausePreferences.pauseStartTime,
                            netMinutes = pausedAction.netMinutes,
                            targetMinutes = targetMinutes,
                            location = pausedAction.location,
                            isBusinessTrip = pausedAction.isBusinessTrip
                        )
                    }

                    getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notification)
                    FlexWidgetUpdater.updateAll(this@WorkTimerService)
                }
        }
        updateQuickSettingsTile()
        return START_STICKY
    }

    override fun onDestroy() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        try {
            getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        } catch (_: Exception) {}
        serviceScope.cancel()
        updateQuickSettingsTile()
        val appContext = applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            FlexWidgetUpdater.updateAll(appContext)
        }
        super.onDestroy()
    }

    private fun updateQuickSettingsTile() {
        TileService.requestListeningState(
            this,
            ComponentName(this, QuickSettingsTileService::class.java)
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
