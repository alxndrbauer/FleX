package com.flex.tile

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.flex.R
import com.flex.automation.WorkSessionCoordinator
import com.flex.data.local.PausePreferences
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
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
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

        // Continuous Flow collection emits initial state immediately and tracks updates while listening
        serviceScope.launch {
            observeTileWorkDay(workDayRepository, today) { workDay ->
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
                handleTileClick(
                    today = today,
                    workDayRepository = workDayRepository,
                    workSessionCoordinator = workSessionCoordinator,
                    onHolidayBlocked = {
                        Toast.makeText(
                            this@QuickSettingsTileService,
                            "Feiertag – Einstempeln nicht möglich",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onUpdatedWorkDay = { updatedWorkDay ->
                        updateTileWithWorkDay(updatedWorkDay)
                    }
                )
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
        val presentation = resolveTilePresentation(
            workDay = workDay,
            isPaused = pausePreferences.isPaused,
            today = LocalDate.now(clock),
            now = LocalTime.now(clock),
            calculateDayWorkTime = calculateDayWorkTime
        )

        tile.label = getString(R.string.app_name)
        tile.state = if (presentation.isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.icon = Icon.createWithResource(this, R.drawable.ic_notification)
        tile.subtitle = presentation.subtitle
        tile.updateTile()
    }
}
