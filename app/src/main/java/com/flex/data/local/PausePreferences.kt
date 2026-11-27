package com.flex.data.local

import android.content.Context
import android.content.SharedPreferences
import com.flex.domain.repository.PauseStateRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PausePreferences @Inject constructor(
    @ApplicationContext context: Context,
    private val clock: Clock = Clock.systemDefaultZone()
) : PauseStateRepository {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pause_prefs", Context.MODE_PRIVATE)

    private val _isPausedFlow by lazy { MutableStateFlow(isPaused) }
    override val isPausedFlow: StateFlow<Boolean>
        get() = _isPausedFlow.asStateFlow()

    override var pauseStartTime: Long
        get() = prefs.getLong(KEY_PAUSE_START_TIME, 0L)
        set(value) {
            prefs.edit().putLong(KEY_PAUSE_START_TIME, value).apply()
            _isPausedFlow.value = isPaused
        }

    override fun clearPause() {
        prefs.edit().remove(KEY_PAUSE_START_TIME).apply()
        _isPausedFlow.value = false
    }

    override val isPaused: Boolean
        get() {
            val start = pauseStartTime
            if (start <= 0L) return false
            val startDate = Instant.ofEpochMilli(start)
                .atZone(clock.zone)
                .toLocalDate()
            return startDate == LocalDate.now(clock)
        }

    override fun clearIfStale(): Boolean {
        val start = pauseStartTime
        if (start <= 0L) return false
        val startDate = Instant.ofEpochMilli(start)
            .atZone(clock.zone)
            .toLocalDate()
        if (startDate != LocalDate.now(clock)) {
            clearPause()
            return true
        }
        return false
    }

    companion object {
        private const val KEY_PAUSE_START_TIME = "pause_start_time"
    }
}
