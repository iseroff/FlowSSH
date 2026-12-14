package org.iseroff.flowssh.data.ssh

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.iseroff.flowssh.data.diagnostics.AppLogger
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.InteractiveSshSession
import org.iseroff.flowssh.domain.model.SshConnectionException
import org.iseroff.flowssh.domain.model.TerminalConnectionState
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

class JschSshClient : SshClient {

    override suspend fun executeCommand(
        host: HostProfile,
        credentials: HostCredentials,
        command: String,
        timeoutMs: Long
    ): RawCommandOutput = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        var session: Session? = null
        var channel: ChannelExec? = null

        try {
            AppLogger.d(TAG, "Exec start on ${host.username}@${host.host}:${host.port} cmd=${command.take(120)}")
            session = createAndConnectSession(host, credentials)
            channel = (session.openChannel("exec") as ChannelExec).apply {
                setCommand(command)
                inputStream = null
            }

            val stdoutStream = channel.inputStream
            val stderrStream = channel.errStream
            channel.connect(CONNECT_TIMEOUT_MS)

            val (stdout, stderr) = coroutineScope {
                val outDeferred = async { readStreamFully(stdoutStream) }
                val errDeferred = async { readStreamFully(stderrStream) }

                val deadline = System.currentTimeMillis() + timeoutMs
                while (!channel.isClosed) {
                    if (System.currentTimeMillis() > deadline) {
                        throw IOException("Превышено время ожидания выполнения команды (${timeoutMs / 1000} с)")
                    }
                    delay(40L)
                }

                outDeferred.await() to errDeferred.await()
            }

            val duration = System.currentTimeMillis() - startTime
            AppLogger.i(
                TAG,
                "Exec completed on ${host.host}:${host.port} exit=${channel.exitStatus} durationMs=$duration"
            )
            RawCommandOutput(
                stdout = stdout,
                stderr = stderr,
                exitCode = channel.exitStatus,
                durationMs = duration
            )
        } catch (e: Exception) {
            AppLogger.e(TAG, "Exec failed on ${host.username}@${host.host}:${host.port}", e)
            throw mapSshException(e, host)
        } finally {
            runCatching { channel?.disconnect() }
            runCatching { session?.disconnect() }
        }
    }

    override suspend fun openShell(
        host: HostProfile,
        credentials: HostCredentials,
        cols: Int,
        rows: Int,
        widthPx: Int,
        heightPx: Int
    ): InteractiveSshSession = withContext(Dispatchers.IO) {
        var session: Session? = null
        var channel: ChannelShell? = null
        try {
            val effectiveCols = cols.coerceAtLeast(20)
            val effectiveRows = rows.coerceAtLeast(10)
            val effectiveWidthPx = widthPx.coerceAtLeast(effectiveCols * 8)
            val effectiveHeightPx = heightPx.coerceAtLeast(effectiveRows * 16)

            AppLogger.i(
                TAG,
                "Opening PTY shell for ${host.username}@${host.host}:${host.port} (${effectiveCols}x$effectiveRows)"
            )
            session = createAndConnectSession(host, credentials)
            channel = (session.openChannel("shell") as ChannelShell).apply {
                setPty(true)
                setPtyType(
                    "xterm-256color",
                    effectiveCols,
                    effectiveRows,
                    effectiveWidthPx,
                    effectiveHeightPx
                )
                setPtySize(effectiveCols, effectiveRows, effectiveWidthPx, effectiveHeightPx)
            }
            // Attach streams BEFORE channel.connect() so no initial prompt bytes are missed
            val inputStream = channel.inputStream
            val outputStream = channel.outputStream
            channel.connect(CONNECT_TIMEOUT_MS)
            runCatching {
                channel.setPtySize(
                    effectiveCols,
                    effectiveRows,
                    effectiveWidthPx,
                    effectiveHeightPx
                )
            }
            AppLogger.i(TAG, "PTY shell connected on ${host.host}:${host.port}")
            JschInteractiveSession(
                session = session,
                channel = channel,
                inputStream = inputStream,
                outputStream = outputStream
            )
        } catch (e: Exception) {
            AppLogger.e(TAG, "PTY open failed for ${host.username}@${host.host}:${host.port}", e)
            runCatching { channel?.disconnect() }
            runCatching { session?.disconnect() }
            throw mapSshException(e, host)
        }
    }

    private fun createAndConnectSession(
        host: HostProfile,
        credentials: HostCredentials
    ): Session {
        val jsch = JSch()

        when (host.authType) {
            AuthType.PRIVATE_KEY -> {
                val rawKey = credentials.privateKey?.trim()
                if (rawKey.isNullOrEmpty()) {
                    throw IllegalStateException("Приватный SSH-ключ не задан для этого сервера")
                }
                val normalizedKey = rawKey.replace("\r\n", "\n").let {
                    if (it.endsWith("\n")) it else "$it\n"
                }
                val keyBytes = normalizedKey.toByteArray(StandardCharsets.UTF_8)
                val passphraseBytes = credentials.passphrase
                    ?.takeIf { it.isNotEmpty() }
                    ?.toByteArray(StandardCharsets.UTF_8)
                jsch.addIdentity("flowssh_${host.id}", keyBytes, null, passphraseBytes)
            }

            AuthType.PASSWORD -> {
                if (credentials.password.isNullOrEmpty()) {
                    throw IllegalStateException("Пароль не задан для этого сервера")
                }
            }
        }

        val session = jsch.getSession(host.username.trim(), host.host.trim(), host.port)
        if (host.authType == AuthType.PASSWORD) {
            session.setPassword(credentials.password)
        }

        session.setConfig("StrictHostKeyChecking", "no")
        session.setConfig(
            "PreferredAuthentications",
            when (host.authType) {
                AuthType.PRIVATE_KEY -> "publickey,keyboard-interactive,password"
                AuthType.PASSWORD -> "password,keyboard-interactive,publickey"
            }
        )
        session.serverAliveInterval = 15_000
        session.serverAliveCountMax = 3
        AppLogger.d(
            TAG,
            "SSH connecting to ${host.username}@${host.host}:${host.port} auth=${host.authType}"
        )
        session.connect(CONNECT_TIMEOUT_MS)
        AppLogger.i(TAG, "SSH connected to ${host.username}@${host.host}:${host.port}")
        return session
    }

    private fun readStreamFully(stream: InputStream): String {
        val buffer = ByteArray(4096)
        val out = ByteArrayOutputStream()
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            out.write(buffer, 0, read)
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    private fun mapSshException(error: Throwable, host: HostProfile): IOException {
        if (error is SshConnectionException) return error
        return SshConnectionException(SshErrorClassifier.classify(error, host), error)
    }

    private class JschInteractiveSession(
        private val session: Session,
        private val channel: ChannelShell,
        private val inputStream: InputStream,
        private val outputStream: OutputStream
    ) : InteractiveSshSession {

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val _outputFlow = MutableSharedFlow<String>(
            replay = 64,
            extraBufferCapacity = 256
        )
        override val outputFlow: Flow<String> = _outputFlow.asSharedFlow()

        private val _connectionState = MutableStateFlow(TerminalConnectionState.CONNECTED)
        override val connectionState: StateFlow<TerminalConnectionState> = _connectionState.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        override val lastError: StateFlow<String?> = _lastError.asStateFlow()

        init {
            scope.launch {
                val buffer = ByteArray(4096)
                try {
                    while (isActive && !channel.isClosed) {
                        val read = inputStream.read(buffer, 0, buffer.size)
                        if (read == -1) break
                        if (read > 0) {
                            _outputFlow.emit(String(buffer, 0, read, StandardCharsets.UTF_8))
                        }
                    }
                    if (_connectionState.value == TerminalConnectionState.CONNECTED) {
                        AppLogger.i(TAG, "PTY stream closed normally")
                        _connectionState.value = TerminalConnectionState.DISCONNECTED
                    }
                } catch (e: Exception) {
                    if (_connectionState.value == TerminalConnectionState.CONNECTED) {
                        AppLogger.e(TAG, "PTY stream error", e)
                        _lastError.value = e.message ?: "Соединение разорвано"
                        _connectionState.value = TerminalConnectionState.ERROR
                    }
                }
            }
        }

        override suspend fun sendBytes(bytes: ByteArray) {
            withContext(Dispatchers.IO) {
                try {
                    outputStream.write(bytes)
                    outputStream.flush()
                } catch (e: Exception) {
                    _lastError.value = e.message ?: "Ошибка отправки данных"
                    _connectionState.value = TerminalConnectionState.ERROR
                }
            }
        }

        override suspend fun sendText(text: String) {
            sendBytes(text.toByteArray(StandardCharsets.UTF_8))
        }

        override fun resize(cols: Int, rows: Int, widthPx: Int, heightPx: Int) {
            val effectiveCols = cols.coerceAtLeast(20)
            val effectiveRows = rows.coerceAtLeast(10)
            val effectiveWidthPx = widthPx.coerceAtLeast(effectiveCols * 8)
            val effectiveHeightPx = heightPx.coerceAtLeast(effectiveRows * 16)
            scope.launch {
                if (channel.isConnected) {
                    runCatching {
                        channel.setPtySize(
                            effectiveCols,
                            effectiveRows,
                            effectiveWidthPx,
                            effectiveHeightPx
                        )
                    }
                }
            }
        }

        override fun close() {
            AppLogger.d(TAG, "Closing PTY interactive session")
            _connectionState.value = TerminalConnectionState.DISCONNECTED
            scope.cancel()
            runCatching { inputStream.close() }
            runCatching { outputStream.close() }
            runCatching { channel.disconnect() }
            runCatching { session.disconnect() }
        }
    }

    companion object {
        private const val TAG = "SSH"
        private const val CONNECT_TIMEOUT_MS = 10_000
    }
}
