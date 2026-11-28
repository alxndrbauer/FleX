package com.flex

import android.util.Log
import com.flex.data.local.PausePreferences
import com.flex.domain.events.DataChangeEvent
import com.flex.domain.events.DataChangeEventBus
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlexApplicationTest {

    private lateinit var pausePreferences: PausePreferences
    private lateinit var eventBus: DataChangeEventBus
    private lateinit var app: FlexApplication

    @BeforeEach
    fun setUp() {
        pausePreferences = mockk(relaxed = true)
        eventBus = DataChangeEventBus()
        mockkStatic(Log::class)
        every { Log.e(any(), any(), any()) } returns 0

        app = FlexApplication().apply {
            this.pausePreferences = this@FlexApplicationTest.pausePreferences
            this.dataChangeEventBus = this@FlexApplicationTest.eventBus
        }
    }

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `clearStalePauseOnStartup calls pausePreferences clearIfStale`() {
        every { pausePreferences.clearIfStale() } returns true

        app.clearStalePauseOnStartup()

        verify(exactly = 1) { pausePreferences.clearIfStale() }
    }

    @Test
    fun `observeDataChanges catches non-cancellation exceptions and keeps collecting`() =
        runTest(UnconfinedTestDispatcher()) {
            var calls = 0
            val job = app.observeDataChanges(scope = this) {
                calls++
                if (calls == 1) {
                    throw IllegalStateException("Widget update failed")
                }
            }

            eventBus.emit(DataChangeEvent.WorkDayChanged)
            eventBus.emit(DataChangeEvent.SettingsChanged)

            assertThat(calls).isEqualTo(2)
            assertThat(job.isActive).isTrue()
            job.cancel()
        }

    @Test
    fun `observeDataChanges rethrows CancellationException and terminates collector`() =
        runTest(UnconfinedTestDispatcher()) {
            var calls = 0
            val job = app.observeDataChanges(scope = this) {
                calls++
                throw CancellationException("cancelled")
            }

            eventBus.emit(DataChangeEvent.WorkDayChanged)

            assertThat(calls).isEqualTo(1)
            assertThat(job.isCancelled).isTrue()
        }
}
