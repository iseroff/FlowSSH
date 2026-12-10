package org.iseroff.flowssh.data.repository

import org.iseroff.flowssh.data.ssh.SshClient
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.InteractiveSshSession
import org.iseroff.flowssh.domain.repository.TerminalRepository

class TerminalRepositoryImpl(
    private val sshClient: SshClient
) : TerminalRepository {

    override suspend fun openSession(
        host: HostProfile,
        credentials: HostCredentials,
        cols: Int,
        rows: Int,
        widthPx: Int,
        heightPx: Int
    ): Result<InteractiveSshSession> = runCatching {
        sshClient.openShell(
            host = host,
            credentials = credentials,
            cols = cols,
            rows = rows,
            widthPx = widthPx,
            heightPx = heightPx
        )
    }
}
