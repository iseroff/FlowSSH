package org.iseroff.flowssh.domain.repository

import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.InteractiveSshSession

interface TerminalRepository {
    suspend fun openSession(
        host: HostProfile,
        credentials: HostCredentials,
        cols: Int = 80,
        rows: Int = 24
    ): Result<InteractiveSshSession>
}
