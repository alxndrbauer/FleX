package com.flex.data.local

import android.content.Context
import android.content.SharedPreferences
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import java.time.ZoneId

class PausePreferencesTest {

    @Test
    fun `pauseStartTime uses apply instead of commit and updates isPausedFlow`() {
        val values = mutableMapOf<String, Any>()
        val editor = createEditor(values)
        val prefs = createPreferences(values, editor)
        val clock = fixedClock(date = TestDates.FRIDAY)
        val pausePrefs = PausePreferences(createContext(prefs), clock)

        val nowMillis = clock.millis()
        pausePrefs.pauseStartTime = nowMillis

        verify(exactly = 1) { editor.apply() }
        verify(exactly = 0) { editor.commit() }
        assertThat(pausePrefs.isPaused).isTrue()
        assertThat(pausePrefs.isPausedFlow.value).isTrue()
    }

    @Test
    fun `isPaused getter does not mutate prefs when pause is from a previous day`() {
        val yesterdayMillis = TestDates.THURSDAY
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val values = mutableMapOf<String, Any>("pause_start_time" to yesterdayMillis)
        val editor = createEditor(values)
        val prefs = createPreferences(values, editor)
        val clock = fixedClock(date = TestDates.FRIDAY)
        val pausePrefs = PausePreferences(createContext(prefs), clock)

        assertThat(pausePrefs.isPaused).isFalse()
        assertThat(pausePrefs.pauseStartTime).isEqualTo(yesterdayMillis)
        verify(exactly = 0) { editor.remove(any()) }
    }

    @Test
    fun `clearIfStale removes stale pause from previous day and returns true`() {
        val yesterdayMillis = TestDates.THURSDAY
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val values = mutableMapOf<String, Any>("pause_start_time" to yesterdayMillis)
        val editor = createEditor(values)
        val prefs = createPreferences(values, editor)
        val clock = fixedClock(date = TestDates.FRIDAY)
        val pausePrefs = PausePreferences(createContext(prefs), clock)

        val cleared = pausePrefs.clearIfStale()

        assertThat(cleared).isTrue()
        assertThat(pausePrefs.pauseStartTime).isEqualTo(0L)
        assertThat(pausePrefs.isPausedFlow.value).isFalse()
        verify(exactly = 1) { editor.apply() }
        verify(exactly = 0) { editor.commit() }
    }

    @Test
    fun `clearIfStale returns false when pause is from today`() {
        val clock = fixedClock(date = TestDates.FRIDAY)
        val values = mutableMapOf<String, Any>("pause_start_time" to clock.millis())
        val editor = createEditor(values)
        val prefs = createPreferences(values, editor)
        val pausePrefs = PausePreferences(createContext(prefs), clock)

        val cleared = pausePrefs.clearIfStale()

        assertThat(cleared).isFalse()
        assertThat(pausePrefs.isPaused).isTrue()
        verify(exactly = 0) { editor.remove(any()) }
    }

    private fun createContext(prefs: SharedPreferences): Context = mockk {
        every { getSharedPreferences("pause_prefs", Context.MODE_PRIVATE) } returns prefs
    }

    private fun createEditor(values: MutableMap<String, Any>): SharedPreferences.Editor {
        val editor = mockk<SharedPreferences.Editor>()
        every { editor.putLong(any(), any()) } answers {
            values[firstArg()] = secondArg<Long>()
            editor
        }
        every { editor.remove(any()) } answers {
            values.remove(firstArg())
            editor
        }
        every { editor.apply() } returns Unit
        every { editor.commit() } returns true
        return editor
    }

    private fun createPreferences(
        values: MutableMap<String, Any>,
        editor: SharedPreferences.Editor
    ): SharedPreferences {
        val prefs = mockk<SharedPreferences>()
        every { prefs.edit() } returns editor
        every { prefs.getLong(any(), any()) } answers {
            values[firstArg()] as? Long ?: secondArg()
        }
        return prefs
    }
}
