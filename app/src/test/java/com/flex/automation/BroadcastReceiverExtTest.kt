package com.flex.automation

import android.content.BroadcastReceiver
import android.util.Log
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BroadcastReceiverExtTest {

    private val receiver = mockk<BroadcastReceiver>()
    private val pendingResult = mockk<BroadcastReceiver.PendingResult>(relaxed = true)

    @BeforeEach
    fun setUp() {
        every { receiver.goAsync() } returns pendingResult
        mockkStatic(Log::class)
        every { Log.w(any(), any<String>(), any()) } returns 0
        every { Log.e(any(), any<String>(), any()) } returns 0
    }

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun goAsyncSafe_finishesPendingResultAndCancelsScopeOnNormalCompletion() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        var executed = false

        val job = receiver.goAsyncSafe(dispatcher = dispatcher, scope = scope) {
            executed = true
        }
        job.join()

        assertThat(executed).isTrue()
        verify(exactly = 1) { pendingResult.finish() }
        assertThat(scope.isActive).isFalse()
    }

    @Test
    fun goAsyncSafe_logsErrorFinishesPendingResultAndCancelsScopeWhenBlockThrows() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)

        val job = receiver.goAsyncSafe(dispatcher = dispatcher, scope = scope) {
            error("boom")
        }
        job.join()

        verify(exactly = 1) { Log.e(any(), "Error in BroadcastReceiver", any()) }
        verify(exactly = 1) { pendingResult.finish() }
        assertThat(scope.isActive).isFalse()
    }

    @Test
    fun goAsyncSafe_timesOutAfter9000msLogsWarningFinishesPendingResultAndCancelsScope() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        var completedAfterDelay = false

        val job = receiver.goAsyncSafe(dispatcher = dispatcher, scope = scope) {
            delay(20_000L)
            completedAfterDelay = true
        }

        advanceTimeBy(8_999L)
        runCurrent()
        verify(exactly = 0) { pendingResult.finish() }
        assertThat(scope.isActive).isTrue()

        advanceTimeBy(1L)
        runCurrent()
        job.join()

        assertThat(completedAfterDelay).isFalse()
        verify(exactly = 1) { Log.w(any(), match<String> { it.contains("timed out") }, any()) }
        verify(exactly = 1) { pendingResult.finish() }
        assertThat(scope.isActive).isFalse()
    }

    @Test
    fun goAsyncSafe_rethrowsNonTimeoutCancellationWhileFinishingAndCancellingScope() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)

        val job = receiver.goAsyncSafe(dispatcher = dispatcher, scope = scope) {
            throw CancellationException("external cancel")
        }
        job.join()

        assertThat(job.isCancelled).isTrue()
        verify(exactly = 0) { Log.w(any(), any<String>(), any()) }
        verify(exactly = 0) { Log.e(any(), any<String>(), any()) }
        verify(exactly = 1) { pendingResult.finish() }
        assertThat(scope.isActive).isFalse()
    }
}
