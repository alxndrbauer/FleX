package com.flex.tile

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.flex.R
import com.flex.automation.WorkSessionCoordinator
import com.flex.data.local.PausePreferences
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class QuickSettingsTileService : TileService() {

    @Inject lateinit var workDayRepository: WorkDayRepository
    @Inject lateinit var workSessionCoordinator: WorkSessionCoordinator
    @Inject lateinit var calculateDayWorkTime: CalculateDayWorkTimeUseCase
    @Inject lateinit var pausePreferences: PausePreferences
    @Inject lateinit var clock: Clock

    private var serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val actionScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onDestroy() {
        actionScope.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onStartListening() {
        super.onStartListening()
        serviceScope.cancel()
        serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

        val today = LocalDate.now(clock)
        serviceScope.launch {
            val initialWorkDay = runCatching {
                withContext(Dispatchers.IO) {
                    workDayRepository.getWorkDay(today).first()
                }
            }.getOrNull()
            updateTileWithWorkDay(initialWorkDay)
        }

        // Continuous Flow collection for dynamic updates while listening
        serviceScope.launch {
            workDayRepository.getWorkDay(today).collect { workDay ->
                updateTileWithWorkDay(workDay)
            }
        }

        // Periodic ticker for active work block or pause
        serviceScope.launch {
            while (isActive) {
                delay(30_000)
                val currentWorkDay = runCatching {
                    workDayRepository.getWorkDay(LocalDate.now(clock)).first()
                }.getOrNull()
                if (currentWorkDay?.timeBlocks?.any { it.endTime == null } == true || pausePreferences.isPaused) {
                    updateTileWithWorkDay(currentWorkDay)
                }
            }
        }
    }

    override fun onStopListening() {
        serviceScope.cancel()
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val action = {
            actionScope.launch {
                val today = LocalDate.now(clock)
                val workDay = runCatching {
                    workDayRepository.getWorkDay(today).first()
                }.getOrNull()
                val isClockRunning = workDay?.timeBlocks?.any { it.endTime == null } == true

                if (isClockRunning) {
                    workSessionCoordinator.clockOut()
                } else {
                    workSessionCoordinator.clockIn()
                }

                // Immediately update tile with the new state directly
                val updatedWorkDay = runCatching {
                    workDayRepository.getWorkDay(today).first()
                }.getOrNull()
                updateTileWithWorkDay(updatedWorkDay)
            }
        }

        if (isLocked) {
            unlockAndRun { action() }
        } else {
            action()
        }
    }

    private fun updateTileWithWorkDay(workDay: com.flex.domain.model.WorkDay?) {
        val tile = qsTile ?: return
        val runningBlock = workDay?.timeBlocks?.find { it.endTime == null }

        tile.label = getString(R.string.app_name)

        if (runningBlock != null) {
            tile.state = Tile.STATE_ACTIVE
            tile.icon = Icon.createWithResource(this, R.drawable.ic_notification)
            val blocks = workDay.timeBlocks.map { if (it.endTime == null) it.copy(endTime = LocalTime.now(clock)) else it }
            val netMinutes = calculateDayWorkTime(blocks).netMinutes
            val loc = if (runningBlock.location == WorkLocation.HOME_OFFICE) "Home-Office" else "Büro"
            val h = netMinutes / 60
            val m = netMinutes % 60
            val dur = String.format(Locale.getDefault(), "%d:%02d h", h, m)
            tile.subtitle = "$dur · $loc"
        } else if (pausePreferences.isPaused) {
            tile.state = Tile.STATE_INACTIVE
            tile.icon = Icon.createWithResource(this, R.drawable.ic_notification)
            tile.subtitle = "In Pause"
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.icon = Icon.createWithResource(this, R.drawable.ic_notification)
            tile.subtitle = "Ausgestempelt"
        }
        tile.updateTile()
    }
}
