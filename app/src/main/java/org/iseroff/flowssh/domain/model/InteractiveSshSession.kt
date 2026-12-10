package org.iseroff.flowssh.domain.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class TerminalConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

interface InteractiveSshSession {
    val outputFlow: Flow<String>
    val connectionState: StateFlow<TerminalConnectionState>
    val lastError: StateFlow<String?>

    suspend fun sendBytes(bytes: ByteArray)
    suspend fun sendText(text: String)
    fun resize(cols: Int, rows: Int, widthPx: Int = cols * 8, heightPx: Int = rows * 16)
    fun close()
}
