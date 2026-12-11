package org.iseroff.flowssh.ui.hosts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.BackupInspectResult
import org.iseroff.flowssh.domain.model.DuplicatePolicy
import org.iseroff.flowssh.domain.model.ExportOptions
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.HostReachability
import org.iseroff.flowssh.domain.model.ProfileBackupException
import org.iseroff.flowssh.domain.model.ProfileImportResult
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.ProfileTransferRepository
import java.time.LocalDate

data class HostListItem(
    val profile: HostProfile,
    val reachability: HostReachability
)

data class HostEditorState(
    val isVisible: Boolean = false,
    val editingHostId: Long? = null,
    val initialCreatedAt: Long = System.currentTimeMillis(),
    val name: String = "",
    val host: String = "",
    val port: String = "22",
    val username: String = "",
    val tag: String = "",
    val authType: AuthType = AuthType.PASSWORD,
    val password: String = "",
    val privateKey: String = "",
    val passphrase: String = "",
    val initialPassword: String = "",
    val initialPassphrase: String = "",
    val hasExistingSecret: Boolean = false,
    val validationError: String? = null,
    val isSaving: Boolean = false
)

data class TransferDialogState(
    val showExportDialog: Boolean = false,
    val pendingEncryptedImportJson: String? = null,
    val importPasswordError: String? = null,
    val isBusy: Boolean = false
)

data class HostsUiState(
    val items: List<HostListItem> = emptyList(),
    val isRefreshingReachability: Boolean = false,
    val editorState: HostEditorState = HostEditorState(),
    val hostPendingDelete: HostProfile? = null,
    val transferState: TransferDialogState = TransferDialogState()
)

class HostsViewModel(
    private val hostRepository: HostRepository,
    private val profileTransferRepository: ProfileTransferRepository
) : ViewModel() {

    private val reachabilityMap = MutableStateFlow<Map<Long, HostReachability>>(emptyMap())
    private val isRefreshing = MutableStateFlow(false)
    private val editorState = MutableStateFlow(HostEditorState())
    private val hostPendingDelete = MutableStateFlow<HostProfile?>(null)
    private val transferState = MutableStateFlow(TransferDialogState())

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var lastCheckedIds: Set<Long> = emptySet()
    private var pendingExportJson: String? = null
    private var pendingExportCount: Int = 0

    val uiState: StateFlow<HostsUiState> = combine(
        hostRepository.observeHosts(),
        reachabilityMap,
        isRefreshing,
        editorState,
        hostPendingDelete
    ) { hosts, reachability, refreshing, editor, pendingDelete ->
        val items = hosts.map { profile ->
            HostListItem(
                profile = profile,
                reachability = reachability[profile.id] ?: HostReachability.CHECKING
            )
        }
        HostsUiState(
            items = items,
            isRefreshingReachability = refreshing,
            editorState = editor,
            hostPendingDelete = pendingDelete
        )
    }.combine(transferState) { base, transfer ->
        base.copy(transferState = transfer)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HostsUiState()
    )

    init {
        viewModelScope.launch {
            hostRepository.observeHosts().collect { hosts ->
                val currentIds = hosts.map { it.id }.toSet()
                val newHosts = hosts.filter { it.id !in lastCheckedIds }
                lastCheckedIds = currentIds
                if (newHosts.isNotEmpty()) {
                    checkHostsReachability(newHosts)
                }
            }
        }
    }

    fun refreshAllReachability() {
        val hosts = uiState.value.items.map { it.profile }
        if (hosts.isEmpty()) return
        viewModelScope.launch {
            isRefreshing.value = true
            checkHostsReachability(hosts)
            isRefreshing.value = false
        }
    }

    fun checkSingleHost(profile: HostProfile) {
        viewModelScope.launch {
            reachabilityMap.update { it + (profile.id to HostReachability.CHECKING) }
            val result = hostRepository.checkReachability(profile.host, profile.port)
            reachabilityMap.update { it + (profile.id to result) }
        }
    }

    private suspend fun checkHostsReachability(hosts: List<HostProfile>) = coroutineScope {
        reachabilityMap.update { current ->
            val updated = current.toMutableMap()
            hosts.forEach { updated[it.id] = HostReachability.CHECKING }
            updated
        }
        hosts.map { profile ->
            async {
                val status = hostRepository.checkReachability(profile.host, profile.port)
                reachabilityMap.update { it + (profile.id to status) }
            }
        }.awaitAll()
    }

    fun openAddEditor() {
        editorState.value = HostEditorState(
            isVisible = true,
            username = "root",
            initialCreatedAt = System.currentTimeMillis()
        )
    }

    fun openEditEditor(profile: HostProfile) {
        viewModelScope.launch {
            val credentials = hostRepository.getCredentials(profile.id)
            val savedPassword = credentials.password.orEmpty()
            val savedPassphrase = credentials.passphrase.orEmpty()
            val hasSecret = when (profile.authType) {
                AuthType.PASSWORD -> savedPassword.isNotEmpty()
                AuthType.PRIVATE_KEY -> !credentials.privateKey.isNullOrBlank()
            }
            editorState.value = HostEditorState(
                isVisible = true,
                editingHostId = profile.id,
                initialCreatedAt = profile.createdAt,
                name = profile.name,
                host = profile.host,
                port = profile.port.toString(),
                username = profile.username,
                tag = profile.tag,
                authType = profile.authType,
                password = savedPassword,
                passphrase = savedPassphrase,
                initialPassword = savedPassword,
                initialPassphrase = savedPassphrase,
                hasExistingSecret = hasSecret
            )
        }
    }

    fun dismissEditor() {
        editorState.value = HostEditorState()
    }

    fun updateEditor(transform: (HostEditorState) -> HostEditorState) {
        editorState.update { current ->
            transform(current).copy(validationError = null)
        }
    }

    fun saveEditor() {
        val state = editorState.value
        val name = state.name.trim()
        val host = state.host.trim()
        val port = state.port.trim().toIntOrNull()
        val username = state.username.trim()
        val tag = state.tag.trim()
        val isEditing = state.editingHostId != null

        val error = when {
            host.isEmpty() -> "Укажите хост или IP-адрес"
            port == null || port !in 1..65535 -> "Порт должен быть от 1 до 65535"
            username.isEmpty() -> "Укажите имя пользователя (логин)"
            state.authType == AuthType.PASSWORD && state.password.isEmpty() && !isEditing ->
                "Введите пароль для подключения"
            state.authType == AuthType.PRIVATE_KEY && state.privateKey.isBlank() && !isEditing ->
                "Вставьте приватный ключ или выберите файл"
            else -> null
        }

        if (error != null) {
            editorState.update { it.copy(validationError = error) }
            return
        }

        val resolvedName = name.ifEmpty { host }
        val checkedPort = port!!
        viewModelScope.launch {
            editorState.update { it.copy(isSaving = true, validationError = null) }

            val profile = HostProfile(
                id = state.editingHostId ?: 0L,
                name = resolvedName,
                host = host,
                port = checkedPort,
                username = username,
                tag = tag,
                authType = state.authType,
                createdAt = state.initialCreatedAt
            )

            val credentials = when (state.authType) {
                AuthType.PASSWORD -> HostCredentials(
                    password = state.password.takeIf {
                        it.isNotEmpty() && (!isEditing || it != state.initialPassword)
                    }
                )
                AuthType.PRIVATE_KEY -> HostCredentials(
                    privateKey = state.privateKey.takeIf { it.isNotBlank() || !isEditing }?.trim(),
                    passphrase = when {
                        !isEditing -> state.passphrase.takeIf { it.isNotEmpty() }
                        state.passphrase != state.initialPassphrase -> state.passphrase
                        else -> null
                    }
                )
            }

            val savedId = hostRepository.saveHost(profile, credentials)
            editorState.value = HostEditorState()
            checkSingleHost(profile.copy(id = savedId))
        }
    }

    fun requestDelete(profile: HostProfile) {
        hostPendingDelete.value = profile
    }

    fun dismissDeleteDialog() {
        hostPendingDelete.value = null
    }

    fun confirmDelete() {
        val target = hostPendingDelete.value ?: return
        hostPendingDelete.value = null
        viewModelScope.launch {
            hostRepository.deleteHost(target.id)
            reachabilityMap.update { it - target.id }
        }
    }

    fun openExportDialog() {
        if (uiState.value.items.isEmpty()) {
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
        private val profileTransferRepository: ProfileTransferRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HostsViewModel(
                hostRepository = hostRepository,
                profileTransferRepository = profileTransferRepository
            ) as T
        }
    }
}
