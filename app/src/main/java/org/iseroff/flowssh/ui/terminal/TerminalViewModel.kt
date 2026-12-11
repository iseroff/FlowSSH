package org.iseroff.flowssh.ui.terminal

import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.iseroff.flowssh.data.ssh.AnsiTextParser
import org.iseroff.flowssh.domain.model.CommandHistoryItem
import org.iseroff.flowssh.domain.model.InteractiveSshSession
import org.iseroff.flowssh.domain.model.SshConnectionError
import org.iseroff.flowssh.domain.model.TerminalConnectionState
import org.iseroff.flowssh.domain.repository.CommandHistoryRepository
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.TerminalRepository

enum class HistoryFilter {
    CURRENT_SERVER,
    ALL_SERVERS
}

data class TerminalUiState(
    val connectionState: TerminalConnectionState = TerminalConnectionState.DISCONNECTED,
    val error: SshConnectionError? = null,
    val renderedOutput: AnnotatedString = AnnotatedString(""),
    val commandInput: String = "",
    val fontSizeSp: Float = DEFAULT_FONT_SIZE_SP,
    val isHistorySheetVisible: Boolean = false,
    val historyQuery: String = "",
    val historyFilter: HistoryFilter = HistoryFilter.CURRENT_SERVER,
    val historyItems: List<CommandHistoryItem> = emptyList()
) {
    val errorMessage: String?
        get() = error?.userMessage

    companion object {
        const val DEFAULT_FONT_SIZE_SP = 11.5f
        const val MIN_FONT_SIZE_SP = 8f
        const val MAX_FONT_SIZE_SP = 18f
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TerminalViewModel(
    private val hostId: Long,
    private val hostRepository: HostRepository,
    private val terminalRepository: TerminalRepository,
    private val commandHistoryRepository: CommandHistoryRepository,
    initialFontSizeSp: Float = TerminalUiState.DEFAULT_FONT_SIZE_SP
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TerminalUiState(
            fontSizeSp = initialFontSizeSp.coerceIn(
                TerminalUiState.MIN_FONT_SIZE_SP,
                TerminalUiState.MAX_FONT_SIZE_SP
            )
        )
    )
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private val historyQueryFlow = MutableStateFlow("")
    private val historyFilterFlow = MutableStateFlow(HistoryFilter.CURRENT_SERVER)

    private val rawBuffer = StringBuilder()
    private var activeSession: InteractiveSshSession? = null
    private var connectJob: Job? = null
    private var outputJob: Job? = null
    private var stateJob: Job? = null
    private var errorJob: Job? = null
    private var disconnectBannerAppended: Boolean = false

    private var ptyCols: Int = DEFAULT_PTY_COLS
    private var ptyRows: Int = DEFAULT_PTY_ROWS
    private var ptyWidthPx: Int = DEFAULT_PTY_COLS * 8
    private var ptyHeightPx: Int = DEFAULT_PTY_ROWS * 16

    init {
        observeCommandHistory()
        connect()
    }

    private fun observeCommandHistory() {
        viewModelScope.launch {
            combine(historyQueryFlow, historyFilterFlow) { query, filter ->
                query to filter
            }.flatMapLatest { (query, filter) ->
                when (filter) {
                    HistoryFilter.CURRENT_SERVER ->
                        commandHistoryRepository.observeForServer(hostId, query)
                    HistoryFilter.ALL_SERVERS ->
                        commandHistoryRepository.observePopularAll(query)
                }
            }.collect { items ->
                _uiState.update { it.copy(historyItems = items) }
            }
        }
    }

    fun connect() {
        val current = _uiState.value.connectionState
        if (current == TerminalConnectionState.CONNECTING ||
            current == TerminalConnectionState.CONNECTED
        ) {
            return
        }

        disconnectInternal(keepBuffer = false, appendDisconnectBanner = false)

        connectJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    connectionState = TerminalConnectionState.CONNECTING,
                    error = null
                )
            }

            val host = hostRepository.getHost(hostId)
            if (host == null) {
                _uiState.update {
                    it.copy(
                        connectionState = TerminalConnectionState.ERROR,
                        error = SshConnectionError(
                            userMessage = "Профиль сервера не найден",
                            technicalCode = "HOST_NOT_FOUND"
                        )
                    )
                }
                return@launch
            }

            val credentials = hostRepository.getCredentials(hostId)
            val result = terminalRepository.openSession(
                host = host,
                credentials = credentials,
                cols = ptyCols,
                rows = ptyRows,
                widthPx = ptyWidthPx,
                heightPx = ptyHeightPx
            )

            result.onSuccess { session ->
                if (!isActive) {
                    session.close()
                    return@launch
                }
                disconnectBannerAppended = false
                activeSession = session
                observeSession(session)
                session.resize(ptyCols, ptyRows, ptyWidthPx, ptyHeightPx)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        connectionState = TerminalConnectionState.ERROR,
                        error = SshConnectionError.fromThrowable(
                            throwable = error,
                            fallbackMessage = "Не удалось открыть SSH-терминал"
                        )
                    )
                }
            }
        }
    }

    fun reconnect() {
        disconnectInternal(keepBuffer = false, appendDisconnectBanner = false)
        connect()
    }

    private fun observeSession(session: InteractiveSshSession) {
        outputJob?.cancel()
        stateJob?.cancel()
        errorJob?.cancel()

        outputJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            session.outputFlow.collect { chunk ->
                appendChunk(chunk)
            }
        }

        stateJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            session.connectionState.collect { state ->
                if (state == TerminalConnectionState.DISCONNECTED ||
                    state == TerminalConnectionState.ERROR
                ) {
                    appendDisconnectSeparator()
                    activeSession = null
                    val parsed = AnsiTextParser.parse(rawBuffer.toString())
                    _uiState.update {
                        val fallbackErr = session.lastError.value?.let { msg ->
                            SshConnectionError(
                                userMessage = msg,
                                technicalCode = "SSH_SESSION_ERROR",
                                rawDetails = msg
                            )
                        }
                        it.copy(
                            connectionState = state,
                            renderedOutput = parsed,
                            commandInput = "",
                            error = it.error ?: fallbackErr
                        )
                    }
                } else {
                    _uiState.update { it.copy(connectionState = state) }
                }
            }
        }

        errorJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            session.lastError.collect { err ->
                if (err != null) {
                    _uiState.update {
                        it.copy(
                            error = SshConnectionError(
                                userMessage = err,
                                technicalCode = "SSH_SESSION_ERROR",
                                rawDetails = err
                            )
                        )
                    }
                }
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

    private fun appendDisconnectSeparator() {
        if (disconnectBannerAppended) return
        disconnectBannerAppended = true
        if (rawBuffer.isNotEmpty() && rawBuffer.last() != '\n') {
            rawBuffer.append('\n')
        }
        rawBuffer.append(DISCONNECT_SEPARATOR)
    }

    fun updateCommandInput(value: String) {
        if (_uiState.value.connectionState != TerminalConnectionState.CONNECTED) return
        _uiState.update { it.copy(commandInput = value) }
    }

    fun appendSymbolToInput(symbol: String) {
        if (_uiState.value.connectionState != TerminalConnectionState.CONNECTED) return
        _uiState.update { it.copy(commandInput = it.commandInput + symbol) }
    }

    fun decreaseFontSize() {
        _uiState.update { state ->
            val next = (state.fontSizeSp - 1f).coerceAtLeast(TerminalUiState.MIN_FONT_SIZE_SP)
            state.copy(fontSizeSp = next)
        }
    }

    fun increaseFontSize() {
        _uiState.update { state ->
            val next = (state.fontSizeSp + 1f).coerceAtMost(TerminalUiState.MAX_FONT_SIZE_SP)
            state.copy(fontSizeSp = next)
        }
    }

    fun onViewportResized(
        widthPx: Int,
        heightPx: Int,
        charWidthPx: Float,
        lineHeightPx: Float
    ) {
        if (widthPx <= 0 || heightPx <= 0 || charWidthPx <= 0f || lineHeightPx <= 0f) return
        val newCols = maxOf(DEFAULT_PTY_COLS, (widthPx / charWidthPx).toInt())
        val newRows = maxOf(24, (heightPx / lineHeightPx).toInt())
        ptyWidthPx = widthPx
        ptyHeightPx = heightPx
        if (newCols != ptyCols || newRows != ptyRows) {
            ptyCols = newCols
            ptyRows = newRows
            activeSession?.resize(newCols, newRows, widthPx, heightPx)
        }
    }

    fun submitCommand() {
        if (_uiState.value.connectionState != TerminalConnectionState.CONNECTED) return
        val session = activeSession ?: return
        val text = _uiState.value.commandInput
        _uiState.update { it.copy(commandInput = "") }
        viewModelScope.launch {
            session.sendText("$text\r")
            if (text.trim().length >= 2) {
                runCatching { commandHistoryRepository.recordCommand(hostId, text) }
            }
        }
    }

    fun openHistorySheet() {
        _uiState.update { it.copy(isHistorySheetVisible = true) }
    }

    fun dismissHistorySheet() {
        _uiState.update { it.copy(isHistorySheetVisible = false) }
    }

    fun updateHistoryQuery(query: String) {
        historyQueryFlow.value = query
        _uiState.update { it.copy(historyQuery = query) }
    }

    fun selectHistoryFilter(filter: HistoryFilter) {
        historyFilterFlow.value = filter
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun selectHistoryCommand(command: String) {
        _uiState.update { state ->
            val updatedInput = if (state.connectionState == TerminalConnectionState.CONNECTED) {
                command
            } else {
                state.commandInput
            }
            state.copy(
                commandInput = updatedInput,
                isHistorySheetVisible = false
            )
        }
    }

    fun deleteHistoryItem(item: CommandHistoryItem) {
        val currentFilter = _uiState.value.historyFilter
        viewModelScope.launch {
            if (currentFilter == HistoryFilter.ALL_SERVERS) {
                commandHistoryRepository.deleteByCommand(item.command)
            } else {
                commandHistoryRepository.deleteById(item.id)
            }
        }
    }

    fun clearHistory() {
        val currentFilter = _uiState.value.historyFilter
        viewModelScope.launch {
            if (currentFilter == HistoryFilter.ALL_SERVERS) {
                commandHistoryRepository.clearAll()
            } else {
                commandHistoryRepository.clearForServer(hostId)
            }
        }
    }

    fun sendTab() {
        if (_uiState.value.connectionState != TerminalConnectionState.CONNECTED) return
        val session = activeSession ?: return
        val current = _uiState.value.commandInput
        _uiState.update { it.copy(commandInput = "") }
        viewModelScope.launch {
            session.sendText("$current\t")
        }
    }

    fun sendControlSequence(sequence: String) {
        if (_uiState.value.connectionState != TerminalConnectionState.CONNECTED) return
        val session = activeSession ?: return
        viewModelScope.launch {
            session.sendText(sequence)
        }
    }

    fun clearTerminal() {
        rawBuffer.clear()
        disconnectBannerAppended = false
        _uiState.update { it.copy(renderedOutput = AnnotatedString("")) }
    }

    fun disconnect() {
        disconnectInternal(keepBuffer = true, appendDisconnectBanner = true)
    }

    private fun disconnectInternal(
        keepBuffer: Boolean,
        appendDisconnectBanner: Boolean
    ) {
        connectJob?.cancel()
        connectJob = null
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
            disconnectBannerAppended = false
        } else if (appendDisconnectBanner) {
            appendDisconnectSeparator()
        }

        val updatedOutput = if (keepBuffer) {
            AnsiTextParser.parse(rawBuffer.toString())
        } else {
            AnnotatedString("")
        }

        _uiState.update {
            it.copy(
                connectionState = TerminalConnectionState.DISCONNECTED,
                renderedOutput = updatedOutput,
                commandInput = "",
                error = if (keepBuffer) it.error else null
            )
        }
    }

    override fun onCleared() {
        disconnectInternal(keepBuffer = false, appendDisconnectBanner = false)
        super.onCleared()
    }

    class Factory(
        private val hostId: Long,
        private val hostRepository: HostRepository,
        private val terminalRepository: TerminalRepository,
        private val commandHistoryRepository: CommandHistoryRepository,
        private val initialFontSizeSp: Float = TerminalUiState.DEFAULT_FONT_SIZE_SP
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TerminalViewModel(
                hostId = hostId,
                hostRepository = hostRepository,
                terminalRepository = terminalRepository,
                commandHistoryRepository = commandHistoryRepository,
                initialFontSizeSp = initialFontSizeSp
            ) as T
        }
    }

    companion object {
        private const val MAX_BUFFER_CHARS = 64_000
        private const val DEFAULT_PTY_COLS = 100
        private const val DEFAULT_PTY_ROWS = 30
        private const val DISCONNECT_SEPARATOR = "\u001B[90m\n--- Сессия отключена ---\n\u001B[0m"
    }
}
