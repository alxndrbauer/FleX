package com.flex.automation

import android.content.BroadcastReceiver
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

internal const val GO_ASYNC_TIMEOUT_MS = 9_000L

fun BroadcastReceiver.goAsyncSafe(
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    timeoutMs: Long = GO_ASYNC_TIMEOUT_MS,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher),
    block: suspend CoroutineScope.() -> Unit
): Job {
    val pendingResult: BroadcastReceiver.PendingResult? = goAsync()
    return scope.launch {
        try {
            withTimeout(timeoutMs) {
                block()
            }
        } catch (e: TimeoutCancellationException) {
            Log.w(
                this@goAsyncSafe::class.java.simpleName,
                "BroadcastReceiver timed out after ${timeoutMs}ms",
                e
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(this@goAsyncSafe::class.java.simpleName, "Error in BroadcastReceiver", e)
        } finally {
            try {
                pendingResult?.finish()
            } finally {
                scope.cancel()
            }
        }
    }
}
