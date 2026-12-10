package org.iseroff.flowssh.data.ssh

import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.InteractiveSshSession

data class RawCommandOutput(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val durationMs: Long
)

interface SshClient {
    suspend fun executeCommand(
        host: HostProfile,
        credentials: HostCredentials,
        command: String,
        timeoutMs: Long = 15_000L
    ): RawCommandOutput

    suspend fun openShell(
        host: HostProfile,
        credentials: HostCredentials,
        cols: Int = 100,
        rows: Int = 30,
        widthPx: Int = cols * 8,
        heightPx: Int = rows * 16
    ): InteractiveSshSession
}
