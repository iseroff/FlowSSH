package org.iseroff.flowssh.domain.repository

import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.InteractiveSshSession

interface TerminalRepository {
    suspend fun openSession(
        host: HostProfile,
        credentials: HostCredentials,
        cols: Int = 100,
        rows: Int = 30,
        widthPx: Int = cols * 8,
        heightPx: Int = rows * 16
    ): Result<InteractiveSshSession>
}
