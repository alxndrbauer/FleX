package com.flex.ui.update

import android.content.Context
import android.content.pm.PackageManager
import com.flex.BaseUnitTest
import com.flex.MainDispatcherExtension
import com.flex.data.local.BetaPreferences
import com.flex.data.update.UpdateChecker
import com.flex.data.update.UpdateDownloader
import com.flex.data.update.UpdateInfo
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.io.IOException

@ExtendWith(MainDispatcherExtension::class)
@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateViewModelTest : BaseUnitTest() {

    private lateinit var context: Context
    private lateinit var packageManager: PackageManager
    private lateinit var betaPreferences: BetaPreferences

    private val updateInfo = UpdateInfo(
        versionCode = 99,
        versionName = "2.2.0",
        downloadUrl = "https://github.com/alxndrbauer/FleX/releases/download/v2.2.0/flex-v2.2.0.apk"
    )

    @BeforeEach
    override fun setUp() {
        super.setUp()
        mockkObject(UpdateChecker, UpdateDownloader)
        context = mockk(relaxed = true)
        packageManager = mockk(relaxed = true)
        betaPreferences = mockk(relaxed = true)

        every { context.packageManager } returns packageManager
        every { packageManager.canRequestPackageInstalls() } returns true
        every { betaPreferences.betaUpdatesEnabledFlow } returns MutableStateFlow(false)
        coEvery { UpdateChecker.checkForUpdate(any(), any()) } returns updateInfo
    }

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `startUpdate ignores duplicate calls while download is in progress`() = runTest {
        val gate = CompletableDeferred<Unit>()
        coEvery { UpdateDownloader.downloadAndInstall(any(), any()) } coAnswers { gate.await() }

        val viewModel = AppUpdateViewModel(context, betaPreferences)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.pendingUpdate).isEqualTo(updateInfo)

        viewModel.startUpdate()
        assertThat(viewModel.uiState.value.isDownloading).isTrue()

        // Duplicate click while downloading
        viewModel.startUpdate()

        gate.complete(Unit)
        advanceUntilIdle()

        coVerify(exactly = 1) { UpdateDownloader.downloadAndInstall(any(), updateInfo.downloadUrl) }
        assertThat(viewModel.uiState.value.isDownloading).isFalse()
        assertThat(viewModel.uiState.value.pendingUpdate).isNull()
        assertThat(viewModel.uiState.value.errorMessage).isNull()
    }

    @Test
    fun `startUpdate retains pendingUpdate on failure and clears it on success`() = runTest {
        coEvery { UpdateDownloader.downloadAndInstall(any(), any()) } throws IOException("network error")

        val viewModel = AppUpdateViewModel(context, betaPreferences)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.pendingUpdate).isEqualTo(updateInfo)

        viewModel.startUpdate()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isDownloading).isFalse()
        assertThat(viewModel.uiState.value.pendingUpdate).isEqualTo(updateInfo)
        assertThat(viewModel.uiState.value.errorMessage).contains("network error")

        coEvery { UpdateDownloader.downloadAndInstall(any(), any()) } returns Unit
        viewModel.clearError()
        viewModel.startUpdate()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isDownloading).isFalse()
        assertThat(viewModel.uiState.value.pendingUpdate).isNull()
        assertThat(viewModel.uiState.value.errorMessage).isNull()
    }
}
