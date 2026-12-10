package org.iseroff.flowssh.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.iseroff.flowssh.domain.model.CommandExecutionResult
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.model.ServerMetrics
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.QuickCommandRepository
import org.iseroff.flowssh.domain.repository.ServerMetricsRepository

sealed interface CommandSheetState {
    data object Hidden : CommandSheetState
    data class Running(val command: QuickCommand) : CommandSheetState
    data class Result(val result: CommandExecutionResult) : CommandSheetState
    data class Error(val command: QuickCommand, val message: String) : CommandSheetState
}

data class AddCommandDialogState(
    val isVisible: Boolean = false,
    val title: String = "",
    val command: String = "",
    val applyToAllHosts: Boolean = false,
    val error: String? = null
)

data class ServerDashboardUiState(
    val host: HostProfile? = null,
    val metrics: ServerMetrics? = null,
    val isLoadingMetrics: Boolean = false,
    val metricsError: String? = null,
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
    private val metricsError = MutableStateFlow<String?>(null)
    private val commandSheetState = MutableStateFlow<CommandSheetState>(CommandSheetState.Hidden)
    private val addCommandDialog = MutableStateFlow(AddCommandDialogState())

    private val metricsCombined = combine(
        metricsState,
        isLoadingMetrics,
        metricsError
    ) { metrics, loading, error ->
        Triple(metrics, loading, error)
    }

    val uiState: StateFlow<ServerDashboardUiState> = combine(
        hostRepository.observeHost(hostId),
        metricsCombined,
        quickCommandRepository.observeCommandsForHost(hostId),
        commandSheetState,
        addCommandDialog
    ) { host, metricsTriple, commands, sheet, dialog ->
        ServerDashboardUiState(
            host = host,
            metrics = metricsTriple.first,
            isLoadingMetrics = metricsTriple.second,
            metricsError = metricsTriple.third,
            quickCommands = commands,
            commandSheetState = sheet,
            addCommandDialog = dialog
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
                metricsError.value = "Профиль сервера не найден"
                isLoadingMetrics.value = false
                return@launch
            }

            val credentials = hostRepository.getCredentials(hostId)
            val result = serverMetricsRepository.fetchMetrics(host, credentials)
            result.onSuccess { metrics ->
                metricsState.value = metrics
            }.onFailure { error ->
                metricsError.value = error.message ?: "Не удалось получить метрики сервера"
            }

            isLoadingMetrics.value = false
        }
    }

    fun executeQuickCommand(command: QuickCommand) {
        viewModelScope.launch {
            commandSheetState.value = CommandSheetState.Running(command)
            val host = hostRepository.getHost(hostId)
            if (host == null) {
                commandSheetState.value = CommandSheetState.Error(command, "Профиль сервера не найден")
                return@launch
            }
            val credentials = hostRepository.getCredentials(hostId)
            val result = serverMetricsRepository.executeQuickCommand(host, credentials, command)
            result.onSuccess { executionResult ->
                commandSheetState.value = CommandSheetState.Result(executionResult)
            }.onFailure { error ->
                commandSheetState.value = CommandSheetState.Error(
                    command = command,
                    message = error.message ?: "Не удалось выполнить команду"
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
}
