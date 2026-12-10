package org.iseroff.flowssh.ui.terminal

import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.iseroff.flowssh.data.ssh.AnsiTextParser
import org.iseroff.flowssh.domain.model.InteractiveSshSession
import org.iseroff.flowssh.domain.model.TerminalConnectionState
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.TerminalRepository

data class TerminalUiState(
    val connectionState: TerminalConnectionState = TerminalConnectionState.DISCONNECTED,
    val errorMessage: String? = null,
    val renderedOutput: AnnotatedString = AnnotatedString(""),
    val commandInput: String = ""
)

class TerminalViewModel(
    private val hostId: Long,
    private val hostRepository: HostRepository,
    private val terminalRepository: TerminalRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private val rawBuffer = StringBuilder()
    private var activeSession: InteractiveSshSession? = null
    private var outputJob: Job? = null
    private var stateJob: Job? = null
    private var errorJob: Job? = null

    init {
        connect()
    }

    fun connect() {
        val current = _uiState.value.connectionState
        if (current == TerminalConnectionState.CONNECTING ||
            current == TerminalConnectionState.CONNECTED
        ) {
            return
        }

        disconnectInternal(keepBuffer = true)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    connectionState = TerminalConnectionState.CONNECTING,
                    errorMessage = null
                )
            }

            val host = hostRepository.getHost(hostId)
            if (host == null) {
                _uiState.update {
                    it.copy(
                        connectionState = TerminalConnectionState.ERROR,
                        errorMessage = "Профиль сервера не найден"
                    )
                }
                return@launch
            }

            val credentials = hostRepository.getCredentials(hostId)
            val result = terminalRepository.openSession(
                host = host,
                credentials = credentials,
                cols = 90,
                rows = 28
            )

            result.onSuccess { session ->
                activeSession = session
                observeSession(session)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        connectionState = TerminalConnectionState.ERROR,
                        errorMessage = error.message ?: "Не удалось открыть SSH-терминал"
                    )
                }
            }
        }
    }

    private fun observeSession(session: InteractiveSshSession) {
        stateJob = viewModelScope.launch {
            session.connectionState.collect { state ->
                _uiState.update { it.copy(connectionState = state) }
            }
        }

        errorJob = viewModelScope.launch {
            session.lastError.collect { err ->
                if (err != null) {
                    _uiState.update { it.copy(errorMessage = err) }
                }
            }
        }

        outputJob = viewModelScope.launch {
            session.outputFlow.collect { chunk ->
                appendChunk(chunk)
            }
        }
    }

    private fun appendChunk(chunk: String) {
        // Handle clear screen sequence by resetting local buffer cleanly
        if (chunk.contains("\u001B[2J") || chunk.contains("\u001B[H\u001B[2J")) {
            rawBuffer.clear()
        }
        rawBuffer.append(chunk)
        if (rawBuffer.length > MAX_BUFFER_CHARS) {
            val trimAt = rawBuffer.length - MAX_BUFFER_CHARS
            val newlineIdx = rawBuffer.indexOf('\n', trimAt)
            val deleteEnd = if (newlineIdx != -1) newlineIdx + 1 else trimAt
            rawBuffer.delete(0, deleteEnd)
        }
        val parsed = AnsiTextParser.parse(rawBuffer.toString())
        _uiState.update { it.copy(renderedOutput = parsed) }
    }

    fun updateCommandInput(value: String) {
        _uiState.update { it.copy(commandInput = value) }
    }

    fun appendSymbolToInput(symbol: String) {
        _uiState.update { it.copy(commandInput = it.commandInput + symbol) }
    }

    fun submitCommand() {
        val text = _uiState.value.commandInput
        val session = activeSession ?: return
        _uiState.update { it.copy(commandInput = "") }
        viewModelScope.launch {
            session.sendText("$text\r")
        }
    }

    fun sendTab() {
        val session = activeSession ?: return
        val current = _uiState.value.commandInput
        _uiState.update { it.copy(commandInput = "") }
        viewModelScope.launch {
            session.sendText("$current\t")
        }
    }

    fun sendControlSequence(sequence: String) {
        val session = activeSession ?: return
        viewModelScope.launch {
            session.sendText(sequence)
        }
    }

    fun clearTerminal() {
        rawBuffer.clear()
        _uiState.update { it.copy(renderedOutput = AnnotatedString("")) }
    }

    fun disconnect() {
        disconnectInternal(keepBuffer = true)
    }

    private fun disconnectInternal(keepBuffer: Boolean) {
        outputJob?.cancel()
        stateJob?.cancel()
        errorJob?.cancel()
        outputJob = null
        stateJob = null
        errorJob = null
        activeSession?.close()
        activeSession = null
        if (!keepBuffer) {
            rawBuffer.clear()
        }
        _uiState.update {
            it.copy(
                connectionState = TerminalConnectionState.DISCONNECTED,
                renderedOutput = if (keepBuffer) it.renderedOutput else AnnotatedString("")
            )
        }
    }

    override fun onCleared() {
        disconnectInternal(keepBuffer = false)
        super.onCleared()
    }

    class Factory(
        private val hostId: Long,
        private val hostRepository: HostRepository,
        private val terminalRepository: TerminalRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TerminalViewModel(
                hostId = hostId,
                hostRepository = hostRepository,
                terminalRepository = terminalRepository
            ) as T
        }
    }

    companion object {
        private const val MAX_BUFFER_CHARS = 64_000
    }
}
