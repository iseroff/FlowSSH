package org.iseroff.flowssh.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.iseroff.flowssh.domain.model.CommandExecutionResult
import org.iseroff.flowssh.domain.model.ContainerAction
import org.iseroff.flowssh.domain.model.ContainerEngine
import org.iseroff.flowssh.domain.model.ContainerInfo
import org.iseroff.flowssh.domain.model.ContainersStatus
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.model.ServerMetrics
import org.iseroff.flowssh.domain.model.ServicesStatus
import org.iseroff.flowssh.domain.model.SshConnectionError
import org.iseroff.flowssh.domain.model.SystemdServiceInfo
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.QuickCommandRepository
import org.iseroff.flowssh.domain.repository.ServerMetricsRepository

sealed interface CommandSheetState {
    data object Hidden : CommandSheetState
    data class Running(val command: QuickCommand) : CommandSheetState
    data class Result(val result: CommandExecutionResult) : CommandSheetState
    data class Error(val command: QuickCommand, val error: SshConnectionError) : CommandSheetState
}

sealed interface PendingActionConfirmation {
    data class ContainerActionConfirm(
        val engine: ContainerEngine,
        val container: ContainerInfo,
        val action: ContainerAction
    ) : PendingActionConfirmation

    data class ServiceRestartConfirm(
        val service: SystemdServiceInfo
    ) : PendingActionConfirmation
}

data class AddCommandDialogState(
    val isVisible: Boolean = false,
    val title: String = "",
    val command: String = "",
    val applyToAllHosts: Boolean = false,
    val error: String? = null
)

private data class MonitoringUiState(
    val containersStatus: ContainersStatus? = null,
    val servicesStatus: ServicesStatus? = null,
    val serviceSearchQuery: String = "",
    val busyTargetKey: String? = null,
    val pendingConfirmation: PendingActionConfirmation? = null
)

data class ServerDashboardUiState(
    val host: HostProfile? = null,
    val metrics: ServerMetrics? = null,
    val isLoadingMetrics: Boolean = false,
    val metricsError: SshConnectionError? = null,
    val containersStatus: ContainersStatus? = null,
    val servicesStatus: ServicesStatus? = null,
    val serviceSearchQuery: String = "",
    val busyTargetKey: String? = null,
    val pendingConfirmation: PendingActionConfirmation? = null,
    val quickCommands: List<QuickCommand> = emptyList(),
    val commandSheetState: CommandSheetState = CommandSheetState.Hidden,
    val addCommandDialog: AddCommandDialogState = AddCommandDialogState()
)

class ServerDashboardViewModel(
    private val hostId: Long,
    private val hostRepository: HostRepository,
    private val quickCommandRepository: QuickCommandRepository,
    private val serverMetricsRepository: ServerMetricsRepository
) : ViewModel() {

    private val metricsState = MutableStateFlow<ServerMetrics?>(null)
    private val isLoadingMetrics = MutableStateFlow(false)
    private val metricsError = MutableStateFlow<SshConnectionError?>(null)
    private val monitoringState = MutableStateFlow(MonitoringUiState())
    private val commandSheetState = MutableStateFlow<CommandSheetState>(CommandSheetState.Hidden)
    private val addCommandDialog = MutableStateFlow(AddCommandDialogState())

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val metricsCombined = combine(
        metricsState,
        isLoadingMetrics,
        metricsError
    ) { metrics, loading, error ->
        Triple(metrics, loading, error)
    }

    private val overlayCombined = combine(
        commandSheetState,
        addCommandDialog
    ) { sheet, dialog ->
        sheet to dialog
    }

    val uiState: StateFlow<ServerDashboardUiState> = combine(
        hostRepository.observeHost(hostId),
        metricsCombined,
        monitoringState,
        quickCommandRepository.observeCommandsForHost(hostId),
        overlayCombined
    ) { host, metricsTriple, monitoring, commands, overlays ->
        ServerDashboardUiState(
            host = host,
            metrics = metricsTriple.first,
            isLoadingMetrics = metricsTriple.second,
            metricsError = metricsTriple.third,
            containersStatus = monitoring.containersStatus,
            servicesStatus = monitoring.servicesStatus,
            serviceSearchQuery = monitoring.serviceSearchQuery,
            busyTargetKey = monitoring.busyTargetKey,
            pendingConfirmation = monitoring.pendingConfirmation,
            quickCommands = commands,
            commandSheetState = overlays.first,
            addCommandDialog = overlays.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ServerDashboardUiState(isLoadingMetrics = true)
    )

    init {
        viewModelScope.launch {
            quickCommandRepository.seedPresetsIfNeeded()
        }
        refreshMetrics()
    }

    fun refreshMetrics() {
        if (isLoadingMetrics.value) return
        viewModelScope.launch {
            isLoadingMetrics.value = true
            metricsError.value = null

            val host = hostRepository.getHost(hostId)
                ?: hostRepository.observeHost(hostId).firstOrNull()
            if (host == null) {
                metricsError.value = SshConnectionError(
                    userMessage = "Профиль сервера не найден",
                    technicalCode = "HOST_NOT_FOUND"
                )
                isLoadingMetrics.value = false
                return@launch
            }

            val credentials = hostRepository.getCredentials(hostId)
            val result = serverMetricsRepository.fetchDashboardSnapshot(host, credentials)
            result.onSuccess { snapshot ->
                metricsState.value = snapshot.metrics
                monitoringState.update {
                    it.copy(
                        containersStatus = snapshot.containers,
                        servicesStatus = snapshot.services
                    )
                }
            }.onFailure { error ->
                metricsError.value = SshConnectionError.fromThrowable(
                    throwable = error,
                    fallbackMessage = "Не удалось получить метрики сервера"
                )
            }

            isLoadingMetrics.value = false
        }
    }

    fun updateServiceSearchQuery(query: String) {
        monitoringState.update { it.copy(serviceSearchQuery = query) }
    }

    fun requestContainerAction(
        engine: ContainerEngine,
        container: ContainerInfo,
        action: ContainerAction
    ) {
        if (action.requiresConfirmation) {
            monitoringState.update {
                it.copy(
                    pendingConfirmation = PendingActionConfirmation.ContainerActionConfirm(
                        engine = engine,
                        container = container,
                        action = action
                    )
                )
            }
        } else {
            performContainerAction(engine, container, action)
        }
    }

    fun requestServiceRestart(service: SystemdServiceInfo) {
        monitoringState.update {
            it.copy(pendingConfirmation = PendingActionConfirmation.ServiceRestartConfirm(service))
        }
    }

    fun dismissConfirmation() {
        monitoringState.update { it.copy(pendingConfirmation = null) }
    }

    fun confirmPendingAction() {
        val pending = monitoringState.value.pendingConfirmation ?: return
        monitoringState.update { it.copy(pendingConfirmation = null) }
        when (pending) {
            is PendingActionConfirmation.ContainerActionConfirm ->
                performContainerAction(pending.engine, pending.container, pending.action)

            is PendingActionConfirmation.ServiceRestartConfirm ->
                performServiceRestart(pending.service)
        }
    }

    private fun performContainerAction(
        engine: ContainerEngine,
        container: ContainerInfo,
        action: ContainerAction
    ) {
        val targetKey = containerBusyKey(container.id)
        viewModelScope.launch {
            monitoringState.update { it.copy(busyTargetKey = targetKey) }
            val host = hostRepository.getHost(hostId)
            if (host == null) {
                monitoringState.update { it.copy(busyTargetKey = null) }
                _snackbarMessages.tryEmit("Профиль сервера не найден")
                return@launch
            }
            val credentials = hostRepository.getCredentials(hostId)
            val result = serverMetricsRepository.executeContainerAction(
                host = host,
                credentials = credentials,
                engine = engine,
                container = container,
                action = action
            )
            monitoringState.update { it.copy(busyTargetKey = null) }

            result.onSuccess { execResult ->
                if (execResult.exitCode == 0) {
                    _snackbarMessages.tryEmit("${container.name}: выполнено (${action.label.lowercase()})")
                    refreshMetrics()
                } else {
                    _snackbarMessages.tryEmit(formatExecError(execResult))
                }
            }.onFailure { error ->
                _snackbarMessages.tryEmit(error.message ?: "Не удалось выполнить действие с контейнером")
            }
        }
    }

    private fun performServiceRestart(service: SystemdServiceInfo) {
        val targetKey = serviceBusyKey(service.unitName)
        viewModelScope.launch {
            monitoringState.update { it.copy(busyTargetKey = targetKey) }
            val host = hostRepository.getHost(hostId)
            if (host == null) {
                monitoringState.update { it.copy(busyTargetKey = null) }
                _snackbarMessages.tryEmit("Профиль сервера не найден")
                return@launch
            }
            val credentials = hostRepository.getCredentials(hostId)
            val result = serverMetricsRepository.restartSystemdService(host, credentials, service)
            monitoringState.update { it.copy(busyTargetKey = null) }

            result.onSuccess { execResult ->
                if (execResult.exitCode == 0) {
                    _snackbarMessages.tryEmit("Сервис ${service.unitName} перезапущен")
                    refreshMetrics()
                } else {
                    _snackbarMessages.tryEmit(formatExecError(execResult))
                }
            }.onFailure { error ->
                _snackbarMessages.tryEmit(error.message ?: "Не удалось перезапустить сервис")
            }
        }
    }

    fun openServiceLogs(service: SystemdServiceInfo) {
        val displayCommand = QuickCommand(
            title = "Логи: ${service.unitName}",
            command = "journalctl -u ${service.fullUnitName} -n 30 --no-pager"
        )
        viewModelScope.launch {
            commandSheetState.value = CommandSheetState.Running(displayCommand)
            val host = hostRepository.getHost(hostId)
            if (host == null) {
                commandSheetState.value = CommandSheetState.Error(
                    command = displayCommand,
                    error = SshConnectionError(
                        userMessage = "Профиль сервера не найден",
                        technicalCode = "HOST_NOT_FOUND"
                    )
                )
                return@launch
            }
            val credentials = hostRepository.getCredentials(hostId)
            val result = serverMetricsRepository.fetchServiceLogs(host, credentials, service)
            result.onSuccess { executionResult ->
                commandSheetState.value = CommandSheetState.Result(executionResult)
            }.onFailure { error ->
                commandSheetState.value = CommandSheetState.Error(
                    command = displayCommand,
                    error = SshConnectionError.fromThrowable(
                        throwable = error,
                        fallbackMessage = "Не удалось загрузить логи сервиса"
                    )
                )
            }
        }
    }

    fun openContainerLogs(engine: ContainerEngine, container: ContainerInfo) {
        val displayCommand = QuickCommand(
            title = "Логи: ${container.name}",
            command = "${engine.binary} logs --tail 50 ${container.id}"
        )
        viewModelScope.launch {
            commandSheetState.value = CommandSheetState.Running(displayCommand)
            val host = hostRepository.getHost(hostId)
            if (host == null) {
                commandSheetState.value = CommandSheetState.Error(
                    command = displayCommand,
                    error = SshConnectionError(
                        userMessage = "Профиль сервера не найден",
                        technicalCode = "HOST_NOT_FOUND"
                    )
                )
                return@launch
            }
            val credentials = hostRepository.getCredentials(hostId)
            val result = serverMetricsRepository.fetchContainerLogs(
                host = host,
                credentials = credentials,
                engine = engine,
                container = container
            )
            result.onSuccess { executionResult ->
                commandSheetState.value = CommandSheetState.Result(executionResult)
            }.onFailure { error ->
                commandSheetState.value = CommandSheetState.Error(
                    command = displayCommand,
                    error = SshConnectionError.fromThrowable(
                        throwable = error,
                        fallbackMessage = "Не удалось загрузить логи контейнера"
                    )
                )
            }
        }
    }

    private fun formatExecError(result: CommandExecutionResult): String {
        val detail = result.stderr.trim().ifEmpty { result.stdout.trim() }
        val lower = detail.lowercase()
        return when {
            lower.contains("permission denied") ||
                lower.contains("authentication is required") ||
                lower.contains("interactive authentication required") ||
                lower.contains("access denied") ||
                lower.contains("must be root") ||
                lower.contains("operation not permitted") ->
                "Недостаточно прав (требуется root или sudo): ${detail.lineSequence().firstOrNull().orEmpty()}"

            detail.isNotEmpty() ->
                "Ошибка (код ${result.exitCode}): ${detail.lineSequence().firstOrNull().orEmpty()}"

            else ->
                "Команда завершилась с кодом ${result.exitCode}"
        }
    }

    fun executeQuickCommand(command: QuickCommand) {
        viewModelScope.launch {
            commandSheetState.value = CommandSheetState.Running(command)
            val host = hostRepository.getHost(hostId)
            if (host == null) {
                commandSheetState.value = CommandSheetState.Error(
                    command = command,
                    error = SshConnectionError(
                        userMessage = "Профиль сервера не найден",
                        technicalCode = "HOST_NOT_FOUND"
                    )
                )
                return@launch
            }
            val credentials = hostRepository.getCredentials(hostId)
            val result = serverMetricsRepository.executeQuickCommand(host, credentials, command)
            result.onSuccess { executionResult ->
                commandSheetState.value = CommandSheetState.Result(executionResult)
            }.onFailure { error ->
                commandSheetState.value = CommandSheetState.Error(
                    command = command,
                    error = SshConnectionError.fromThrowable(
                        throwable = error,
                        fallbackMessage = "Не удалось выполнить команду"
                    )
                )
            }
        }
    }

    fun dismissCommandSheet() {
        commandSheetState.value = CommandSheetState.Hidden
    }

    fun openAddCommandDialog() {
        addCommandDialog.value = AddCommandDialogState(isVisible = true)
    }

    fun dismissAddCommandDialog() {
        addCommandDialog.value = AddCommandDialogState()
    }

    fun updateAddCommandDialog(transform: (AddCommandDialogState) -> AddCommandDialogState) {
        addCommandDialog.update { current ->
            transform(current).copy(error = null)
        }
    }

    fun saveQuickCommand() {
        val state = addCommandDialog.value
        val title = state.title.trim()
        val command = state.command.trim()

        val error = when {
            title.isEmpty() -> "Введите название команды"
            command.isEmpty() -> "Введите bash-команду"
            else -> null
        }

        if (error != null) {
            addCommandDialog.update { it.copy(error = error) }
            return
        }

        viewModelScope.launch {
            val nextOrder = (uiState.value.quickCommands.maxOfOrNull { it.sortOrder } ?: 0) + 1
            quickCommandRepository.addCommand(
                QuickCommand(
                    hostId = if (state.applyToAllHosts) null else hostId,
                    title = title,
                    command = command,
                    isPreset = false,
                    sortOrder = nextOrder
                )
            )
            addCommandDialog.value = AddCommandDialogState()
        }
    }

    fun deleteQuickCommand(command: QuickCommand) {
        viewModelScope.launch {
            quickCommandRepository.deleteCommand(command.id)
        }
    }

    class Factory(
        private val hostId: Long,
        private val hostRepository: HostRepository,
        private val quickCommandRepository: QuickCommandRepository,
        private val serverMetricsRepository: ServerMetricsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ServerDashboardViewModel(
                hostId = hostId,
                hostRepository = hostRepository,
                quickCommandRepository = quickCommandRepository,
                serverMetricsRepository = serverMetricsRepository
            ) as T
        }
    }

    companion object {
        fun containerBusyKey(id: String): String = "container:$id"
        fun serviceBusyKey(unitName: String): String = "service:$unitName"
    }
}
