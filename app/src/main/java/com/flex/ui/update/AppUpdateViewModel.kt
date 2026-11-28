package com.flex.ui.update

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flex.BuildConfig
import com.flex.data.local.BetaPreferences
import com.flex.data.update.UpdateChecker
import com.flex.data.update.UpdateDownloader
import com.flex.data.update.UpdateInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppUpdateUiState(
    val pendingUpdate: UpdateInfo? = null,
    val isDownloading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val betaPreferences: BetaPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = _uiState.asStateFlow()

    init {
        checkForUpdate()
    }

    private fun checkForUpdate() {
        viewModelScope.launch {
            val update = UpdateChecker.checkForUpdate(
                currentVersionCode = BuildConfig.VERSION_CODE,
                includeBeta = betaPreferences.betaUpdatesEnabledFlow.first()
            )
            _uiState.update { it.copy(pendingUpdate = update) }
        }
    }

    fun dismissUpdate() {
        _uiState.update { it.copy(pendingUpdate = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun startUpdate() {
        val current = _uiState.value
        val update = current.pendingUpdate
        if (!current.isDownloading && update != null) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                UpdateDownloader.openInstallPermissionSettings(context)
            } else {
                _uiState.update { it.copy(isDownloading = true, errorMessage = null) }
                viewModelScope.launch {
                    val result = runCatching {
                        UpdateDownloader.downloadAndInstall(
                            context = context,
                            downloadUrl = update.downloadUrl
                        )
                    }
                    result.exceptionOrNull()?.let { error ->
                        if (error is CancellationException) throw error
                    }
                    _uiState.update {
                        it.copy(
                            isDownloading = false,
                            pendingUpdate = if (result.isSuccess) null else it.pendingUpdate,
                            errorMessage = result.exceptionOrNull()?.let { error ->
                                "Download fehlgeschlagen: ${error.localizedMessage ?: "Unbekannter Fehler"}"
                            }
                        )
                    }
                }
            }
        }
    }
}
