package org.iseroff.flowssh

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.CommandHistoryItem
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.HostReachability
import org.iseroff.flowssh.domain.model.InteractiveSshSession
import org.iseroff.flowssh.domain.model.TerminalConnectionState
import org.iseroff.flowssh.domain.repository.CommandHistoryRepository
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.TerminalRepository
import org.iseroff.flowssh.ui.terminal.HistoryFilter
import org.iseroff.flowssh.ui.terminal.TerminalViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TerminalViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `explicit disconnect appends separator and blocks input and sending`() = runTest(testDispatcher) {
        val fakeRepo = FakeTerminalRepository()
        val viewModel = TerminalViewModel(
            1L,
            FakeHostRepository(),
            fakeRepo,
            FakeCommandHistoryRepository()
        )
        advanceUntilIdle()

        val session = fakeRepo.sessions.last()
        session.emitOutput("root@server:~# ls\n")
        advanceUntilIdle()

        viewModel.updateCommandInput("uname -a")
        assertEquals("uname -a", viewModel.uiState.value.commandInput)

        viewModel.disconnect()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(TerminalConnectionState.DISCONNECTED, state.connectionState)
        assertTrue(state.renderedOutput.text.contains("root@server:~# ls"))
        assertTrue(state.renderedOutput.text.contains("--- Сессия отключена ---"))
        assertEquals("", state.commandInput)

        // Input and send should be blocked while disconnected
        viewModel.updateCommandInput("whoami")
        viewModel.appendSymbolToInput("/")
        assertEquals("", viewModel.uiState.value.commandInput)
        val sentBefore = session.sentTexts.size
        viewModel.submitCommand()
        viewModel.sendTab()
        viewModel.sendControlSequence("\u0003")
        advanceUntilIdle()
        assertEquals(sentBefore, session.sentTexts.size)
    }

    @Test
    fun `server disconnect and error append separator once and block input`() = runTest(testDispatcher) {
        val fakeRepo = FakeTerminalRepository()
        val viewModel = TerminalViewModel(
            1L,
            FakeHostRepository(),
            fakeRepo,
            FakeCommandHistoryRepository()
        )
        advanceUntilIdle()

        val session = fakeRepo.sessions.last()
        session.emitOutput("root@server:~# ")
        advanceUntilIdle()

        // Simulate unexpected server-side disconnect
        session.setError("Соединение разорвано")
        session.setState(TerminalConnectionState.ERROR)
        advanceUntilIdle()

        val textAfterError = viewModel.uiState.value.renderedOutput.text
        assertEquals(TerminalConnectionState.ERROR, viewModel.uiState.value.connectionState)
        assertEquals(1, "--- Сессия отключена ---".toRegex().findAll(textAfterError).count())
        assertEquals("Соединение разорвано", viewModel.uiState.value.errorMessage)

        viewModel.updateCommandInput("ls")
        assertEquals("", viewModel.uiState.value.commandInput)
    }

    @Test
    fun `reconnect clears previous session buffer and disconnect banner`() = runTest(testDispatcher) {
        val fakeRepo = FakeTerminalRepository()
        val viewModel = TerminalViewModel(
            1L,
            FakeHostRepository(),
            fakeRepo,
            FakeCommandHistoryRepository()
        )
        advanceUntilIdle()

        val firstSession = fakeRepo.sessions.last()
        firstSession.emitOutput("old-session-output\nroot@server:~# ")
        advanceUntilIdle()

        viewModel.disconnect()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.renderedOutput.text.contains("old-session-output"))
        assertTrue(viewModel.uiState.value.renderedOutput.text.contains("--- Сессия отключена ---"))

        viewModel.connect()
        advanceUntilIdle()

        val secondSession = fakeRepo.sessions.last()
        assertEquals(2, fakeRepo.sessions.size)
        assertFalse(viewModel.uiState.value.renderedOutput.text.contains("old-session-output"))
        assertFalse(viewModel.uiState.value.renderedOutput.text.contains("--- Сессия отключена ---"))

        secondSession.emitOutput("root@server:~# ")
        advanceUntilIdle()
        assertEquals("root@server:~# ", viewModel.uiState.value.renderedOutput.text)
    }

    @Test
    fun `early prompt emitted inside openSession is received on initial connect and reconnect`() =
        runTest(testDispatcher) {
            val fakeRepo = FakeTerminalRepository(initialPrompt = "Welcome\r\nroot@server:~# ")
            val viewModel = TerminalViewModel(
                1L,
                FakeHostRepository(),
                fakeRepo,
                FakeCommandHistoryRepository()
            )
            advanceUntilIdle()

            assertEquals("Welcome\nroot@server:~# ", viewModel.uiState.value.renderedOutput.text)

            viewModel.disconnect()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.renderedOutput.text.contains("--- Сессия отключена ---"))

            viewModel.reconnect()
            advanceUntilIdle()

            assertEquals(2, fakeRepo.sessions.size)
            assertEquals(TerminalConnectionState.CONNECTED, viewModel.uiState.value.connectionState)
            assertEquals("Welcome\nroot@server:~# ", viewModel.uiState.value.renderedOutput.text)
        }

    @Test
    fun `command history records valid commands, ignores short ones, filters, inserts and deletes`() =
        runTest(testDispatcher) {
            val historyRepo = FakeCommandHistoryRepository()
            historyRepo.recordCommand(2L, "docker ps")
            historyRepo.recordCommand(2L, "docker ps")

            val viewModel = TerminalViewModel(
                1L,
                FakeHostRepository(),
                FakeTerminalRepository(),
                historyRepo
            )
            advanceUntilIdle()

            // Empty, whitespace, and 1-char commands must be ignored
            viewModel.updateCommandInput("")
            viewModel.submitCommand()
            viewModel.updateCommandInput("   ")
            viewModel.submitCommand()
            viewModel.updateCommandInput("y")
            viewModel.submitCommand()

            // Valid commands are recorded and upserted
            viewModel.updateCommandInput("systemctl status nginx")
            viewModel.submitCommand()
            viewModel.updateCommandInput("  htop  ")
            viewModel.submitCommand()
            viewModel.updateCommandInput("htop")
            viewModel.submitCommand()
            advanceUntilIdle()

            val serverItems = viewModel.uiState.value.historyItems
            assertEquals(2, serverItems.size)
            assertEquals("htop", serverItems.first().command)
            assertEquals(2, serverItems.first().usageCount)

            // Search query filters by substring
            viewModel.updateHistoryQuery("nginx")
            advanceUntilIdle()
            assertEquals(1, viewModel.uiState.value.historyItems.size)
            assertEquals("systemctl status nginx", viewModel.uiState.value.historyItems.first().command)

            // Switching to ALL_SERVERS reveals commands from server 2 as well
            viewModel.updateHistoryQuery("")
            viewModel.selectHistoryFilter(HistoryFilter.ALL_SERVERS)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.historyItems.any { it.command == "docker ps" })

            // Selecting history item inserts into commandInput and closes sheet
            viewModel.openHistorySheet()
            assertTrue(viewModel.uiState.value.isHistorySheetVisible)
            viewModel.selectHistoryCommand("docker ps")
            assertEquals("docker ps", viewModel.uiState.value.commandInput)
            assertFalse(viewModel.uiState.value.isHistorySheetVisible)

            // Deleting single item and clearing history work cleanly
            val dockerItem = viewModel.uiState.value.historyItems.first { it.command == "docker ps" }
            viewModel.deleteHistoryItem(dockerItem)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.historyItems.any { it.command == "docker ps" })

            viewModel.clearHistory()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.historyItems.isEmpty())
        }

    private class FakeHostRepository : HostRepository {
        private val host = HostProfile(
            id = 1L,
            name = "Test",
            host = "127.0.0.1",
            port = 22,
            username = "root",
            authType = AuthType.PASSWORD
        )

        override fun observeHosts(): Flow<List<HostProfile>> = flowOf(listOf(host))
        override suspend fun getAllHosts(): List<HostProfile> = listOf(host)
        override fun observeHost(id: Long): Flow<HostProfile?> = flowOf(host)
        override suspend fun getHost(id: Long): HostProfile = host
        override suspend fun saveHost(profile: HostProfile, credentials: HostCredentials): Long = 1L
        override suspend fun deleteHost(id: Long) = Unit
        override suspend fun getCredentials(hostId: Long): HostCredentials =
            HostCredentials(password = "secret")
        override suspend fun hasStoredCredentials(hostId: Long, authType: AuthType): Boolean = true
        override suspend fun checkReachability(host: String, port: Int): HostReachability =
            HostReachability.ONLINE
    }

    private class FakeTerminalRepository(
        private val initialPrompt: String? = null
    ) : TerminalRepository {
        val sessions = mutableListOf<FakeInteractiveSshSession>()

        override suspend fun openSession(
            host: HostProfile,
            credentials: HostCredentials,
            cols: Int,
            rows: Int,
            widthPx: Int,
            heightPx: Int
        ): Result<InteractiveSshSession> {
            val session = FakeInteractiveSshSession()
            if (initialPrompt != null) {
                session.emitOutput(initialPrompt)
            }
            sessions += session
            return Result.success(session)
        }
    }

    private class FakeCommandHistoryRepository : CommandHistoryRepository {
        private var nextId = 1L
        private var tick = 1000L
        private val itemsFlow = MutableStateFlow<List<CommandHistoryItem>>(emptyList())

        override suspend fun recordCommand(serverId: Long?, command: String) {
            val normalized = command.trim()
            if (normalized.length < 2) return
            tick += 10L
            val current = itemsFlow.value.toMutableList()
            val idx = current.indexOfFirst { it.serverId == serverId && it.command == normalized }
            if (idx >= 0) {
                val existing = current[idx]
                current[idx] = existing.copy(
                    usageCount = existing.usageCount + 1,
                    lastUsedAt = tick
                )
            } else {
                current += CommandHistoryItem(
                    id = nextId++,
                    serverId = serverId,
                    command = normalized,
                    usageCount = 1,
                    lastUsedAt = tick
                )
            }
            itemsFlow.value = current
        }

        override fun observeForServer(serverId: Long, query: String): Flow<List<CommandHistoryItem>> =
            itemsFlow.map { list ->
                val q = query.trim()
                list.filter {
                    it.serverId == serverId && (q.isEmpty() || it.command.contains(q, ignoreCase = true))
                }.sortedWith(
                    compareByDescending<CommandHistoryItem> { it.lastUsedAt }
                        .thenByDescending { it.usageCount }
                )
            }

        override fun observePopularAll(query: String): Flow<List<CommandHistoryItem>> =
            itemsFlow.map { list ->
                val q = query.trim()
                list.filter { q.isEmpty() || it.command.contains(q, ignoreCase = true) }
                    .groupBy { it.command }
                    .map { (cmd, group) ->
                        CommandHistoryItem(
                            id = group.minOf { it.id },
                            serverId = null,
                            command = cmd,
                            usageCount = group.sumOf { it.usageCount },
                            lastUsedAt = group.maxOf { it.lastUsedAt }
                        )
                    }
                    .sortedWith(
                        compareByDescending<CommandHistoryItem> { it.usageCount }
                            .thenByDescending { it.lastUsedAt }
                    )
            }

        override suspend fun deleteById(id: Long) {
            itemsFlow.value = itemsFlow.value.filterNot { it.id == id }
        }

        override suspend fun deleteByCommand(command: String) {
            itemsFlow.value = itemsFlow.value.filterNot { it.command == command }
        }

        override suspend fun clearForServer(serverId: Long) {
            itemsFlow.value = itemsFlow.value.filterNot { it.serverId == serverId }
        }

        override suspend fun clearAll() {
            itemsFlow.value = emptyList()
        }
    }

    private class FakeInteractiveSshSession : InteractiveSshSession {
        private val _outputFlow = MutableSharedFlow<String>(
            replay = 64,
            extraBufferCapacity = 64
        )
        override val outputFlow: Flow<String> = _outputFlow

        private val _connectionState = MutableStateFlow(TerminalConnectionState.CONNECTED)
        override val connectionState: StateFlow<TerminalConnectionState> = _connectionState

        private val _lastError = MutableStateFlow<String?>(null)
        override val lastError: StateFlow<String?> = _lastError

        val sentTexts = mutableListOf<String>()

        suspend fun emitOutput(text: String) {
            _outputFlow.emit(text)
        }

        fun setState(state: TerminalConnectionState) {
            _connectionState.value = state
        }

        fun setError(message: String?) {
            _lastError.value = message
        }

        override suspend fun sendBytes(bytes: ByteArray) {
            sentTexts += bytes.decodeToString()
        }

        override suspend fun sendText(text: String) {
            sentTexts += text
        }

        override fun resize(cols: Int, rows: Int, widthPx: Int, heightPx: Int) = Unit

        override fun close() {
            _connectionState.value = TerminalConnectionState.DISCONNECTED
        }
    }
}
