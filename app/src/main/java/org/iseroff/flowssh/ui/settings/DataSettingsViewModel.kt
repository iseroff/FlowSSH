package org.iseroff.flowssh.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.iseroff.flowssh.domain.model.BackupInspectResult
import org.iseroff.flowssh.domain.model.DuplicatePolicy
import org.iseroff.flowssh.domain.model.ExportOptions
import org.iseroff.flowssh.domain.model.ProfileBackupException
import org.iseroff.flowssh.domain.model.ProfileImportResult
import org.iseroff.flowssh.domain.repository.CommandHistoryRepository
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.ProfileTransferRepository
import org.iseroff.flowssh.ui.hosts.TransferDialogState
import java.time.LocalDate

data class DataSettingsUiState(
    val hostCount: Int = 0,
    val transferState: TransferDialogState = TransferDialogState(),
    val showClearHistoryDialog: Boolean = false,
    val isClearingHistory: Boolean = false
)

class DataSettingsViewModel(
    private val hostRepository: HostRepository,
    private val profileTransferRepository: ProfileTransferRepository,
    private val commandHistoryRepository: CommandHistoryRepository
) : ViewModel() {

    private val transferState = MutableStateFlow(TransferDialogState())
    private val showClearHistoryDialog = MutableStateFlow(false)
    private val isClearingHistory = MutableStateFlow(false)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var pendingExportJson: String? = null
    private var pendingExportCount: Int = 0

    val uiState: StateFlow<DataSettingsUiState> = combine(
        hostRepository.observeHosts(),
        transferState,
        showClearHistoryDialog,
        isClearingHistory
    ) { hosts, transfer, clearDialog, clearing ->
        DataSettingsUiState(
            hostCount = hosts.size,
            transferState = transfer,
            showClearHistoryDialog = clearDialog,
            isClearingHistory = clearing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DataSettingsUiState()
    )

    fun openExportDialog() {
        if (uiState.value.hostCount == 0) {
            _snackbarMessages.tryEmit("Нет сохранённых серверов для экспорта")
            return
        }
        transferState.update { it.copy(showExportDialog = true) }
    }

    fun dismissExportDialog() {
        transferState.update { it.copy(showExportDialog = false) }
    }

    fun prepareExport(
        options: ExportOptions,
        onReadyToCreateFile: (suggestedFileName: String) -> Unit
    ) {
        viewModelScope.launch {
            transferState.update { it.copy(isBusy = true) }
            val result = withContext(Dispatchers.IO) {
                profileTransferRepository.buildExportJson(options)
            }
            transferState.update { it.copy(isBusy = false, showExportDialog = false) }
            result.onSuccess { (json, count) ->
                pendingExportJson = json
                pendingExportCount = count
                val fileName = "flowssh-profiles-${LocalDate.now()}.json"
                onReadyToCreateFile(fileName)
            }.onFailure { error ->
                _snackbarMessages.tryEmit(error.message ?: "Не удалось подготовить экспорт")
            }
        }
    }

    fun writePendingExportTo(writer: (String) -> Unit) {
        val json = pendingExportJson ?: return
        val count = pendingExportCount
        pendingExportJson = null
        pendingExportCount = 0

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { writer(json) }
            }
            result.onSuccess {
                _snackbarMessages.tryEmit("Экспортировано профилей: $count")
            }.onFailure { error ->
                _snackbarMessages.tryEmit(
                    "Ошибка записи файла: ${error.localizedMessage ?: "неизвестный сбой"}"
                )
            }
        }
    }

    fun clearPendingExport() {
        pendingExportJson = null
        pendingExportCount = 0
    }

    fun handleImportedJson(rawJson: String) {
        viewModelScope.launch {
            transferState.update { it.copy(isBusy = true) }
            val inspected = profileTransferRepository.inspectBackup(rawJson)
            inspected.onSuccess { result ->
                when (result) {
                    is BackupInspectResult.Plain -> {
                        val importResult = withContext(Dispatchers.IO) {
                            profileTransferRepository.importFromJson(
                                rawJson = rawJson,
                                duplicatePolicy = DuplicatePolicy.SKIP
                            )
                        }
                        transferState.update { it.copy(isBusy = false) }
                        importResult.onSuccess { summary ->
                            _snackbarMessages.tryEmit(formatImportSummary(summary))
                        }.onFailure { err ->
                            _snackbarMessages.tryEmit(err.message ?: "Не удалось импортировать файл")
                        }
                    }

                    is BackupInspectResult.Encrypted -> {
                        transferState.update {
                            it.copy(
                                isBusy = false,
                                pendingEncryptedImportJson = result.rawJson,
                                importPasswordError = null
                            )
                        }
                    }
                }
            }.onFailure { err ->
                transferState.update { it.copy(isBusy = false) }
                _snackbarMessages.tryEmit(err.message ?: "Некорректный файл резервной копии")
            }
        }
    }

    fun confirmEncryptedImport(masterPassword: String) {
        val rawJson = transferState.value.pendingEncryptedImportJson ?: return
        if (masterPassword.isEmpty()) {
            transferState.update { it.copy(importPasswordError = "Введите мастер-пароль") }
            return
        }

        viewModelScope.launch {
            transferState.update { it.copy(isBusy = true, importPasswordError = null) }
            val result = withContext(Dispatchers.IO) {
                profileTransferRepository.importFromJson(
                    rawJson = rawJson,
                    masterPassword = masterPassword,
                    duplicatePolicy = DuplicatePolicy.SKIP
                )
            }
            result.onSuccess { summary ->
                transferState.update {
                    it.copy(
                        isBusy = false,
                        pendingEncryptedImportJson = null,
                        importPasswordError = null
                    )
                }
                _snackbarMessages.tryEmit(formatImportSummary(summary))
            }.onFailure { err ->
                if (err is ProfileBackupException.WrongPassword) {
                    transferState.update {
                        it.copy(
                            isBusy = false,
                            importPasswordError = err.message ?: "Неверный мастер-пароль"
                        )
                    }
                } else {
                    transferState.update {
                        it.copy(
                            isBusy = false,
                            pendingEncryptedImportJson = null,
                            importPasswordError = null
                        )
                    }
                    _snackbarMessages.tryEmit(err.message ?: "Не удалось импортировать файл")
                }
            }
        }
    }

    fun dismissEncryptedImportDialog() {
        transferState.update {
            it.copy(
                pendingEncryptedImportJson = null,
                importPasswordError = null
            )
        }
    }

    fun reportTransferError(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun requestClearHistory() {
        showClearHistoryDialog.value = true
    }

    fun dismissClearHistoryDialog() {
        if (!isClearingHistory.value) {
            showClearHistoryDialog.value = false
        }
    }

    fun confirmClearHistory() {
        if (isClearingHistory.value) return
        viewModelScope.launch {
            isClearingHistory.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching { commandHistoryRepository.clearAll() }
            }
            isClearingHistory.value = false
            showClearHistoryDialog.value = false
            result.onSuccess {
                _snackbarMessages.tryEmit("История команд очищена")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(
                    err.localizedMessage ?: "Не удалось очистить историю команд"
                )
            }
        }
    }

    private fun formatImportSummary(summary: ProfileImportResult): String = when {
        summary.importedCount > 0 && summary.skippedDuplicates > 0 ->
            "Импортировано: ${summary.importedCount}, пропущено дубликатов: ${summary.skippedDuplicates}"
        summary.importedCount > 0 ->
            "Импортировано профилей: ${summary.importedCount}"
        summary.skippedDuplicates > 0 ->
            "Новых профилей нет (пропущено дубликатов: ${summary.skippedDuplicates})"
        else ->
            "В файле не найдено профилей для импорта"
    }

    class Factory(
        private val hostRepository: HostRepository,
        private val profileTransferRepository: ProfileTransferRepository,
        private val commandHistoryRepository: CommandHistoryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DataSettingsViewModel(
                hostRepository = hostRepository,
                profileTransferRepository = profileTransferRepository,
                commandHistoryRepository = commandHistoryRepository
            ) as T
        }
    }
}
