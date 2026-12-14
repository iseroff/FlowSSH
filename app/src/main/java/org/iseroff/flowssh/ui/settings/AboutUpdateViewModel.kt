package org.iseroff.flowssh.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.iseroff.flowssh.data.updater.AppUpdateManager
import org.iseroff.flowssh.data.updater.ReleaseInfo
import org.iseroff.flowssh.data.updater.UpdateCheckResult
import org.iseroff.flowssh.data.updater.UpdateDownloadState
import java.io.File

data class AboutUpdateUiState(
    val isChecking: Boolean = false,
    val checkResult: UpdateCheckResult? = null,
    val downloadState: UpdateDownloadState = UpdateDownloadState.Idle
)

class AboutUpdateViewModel(
    private val appUpdateManager: AppUpdateManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(AboutUpdateUiState())
    val uiState: StateFlow<AboutUpdateUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var downloadJob: Job? = null

    fun checkForUpdates() {
        if (_uiState.value.isChecking) return
        viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true) }
            val result = appUpdateManager.checkForUpdates()
            _uiState.update {
                it.copy(
                    isChecking = false,
                    checkResult = result
                )
            }
        }
    }

    fun startDownloadAndInstall(release: ReleaseInfo) {
        if (_uiState.value.downloadState is UpdateDownloadState.Downloading) return
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            appUpdateManager.downloadApk(release).collect { state ->
                _uiState.update { it.copy(downloadState = state) }
                if (state is UpdateDownloadState.ReadyToInstall) {
                    launchInstaller(state.apkFile)
                }
            }
        }
    }

    fun launchInstaller(apkFile: File) {
        appUpdateManager.launchApkInstaller(apkFile).onFailure { err ->
            _messages.tryEmit(
                "Не удалось открыть установщик: ${err.localizedMessage ?: "неизвестный сбой"}"
            )
        }
    }

    class Factory(
        private val appUpdateManager: AppUpdateManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AboutUpdateViewModel(appUpdateManager = appUpdateManager) as T
        }
    }
}
