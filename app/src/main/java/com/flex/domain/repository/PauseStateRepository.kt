package com.flex.domain.repository

import kotlinx.coroutines.flow.StateFlow

interface PauseStateRepository {
    val isPausedFlow: StateFlow<Boolean>
    var pauseStartTime: Long
    val isPaused: Boolean
    fun clearPause()
    fun clearIfStale(): Boolean
}
