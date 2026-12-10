package org.iseroff.flowssh.domain.repository

import org.iseroff.flowssh.domain.model.CommandExecutionResult
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.model.ServerMetrics

interface ServerMetricsRepository {
    suspend fun fetchMetrics(host: HostProfile, credentials: HostCredentials): Result<ServerMetrics>
    suspend fun executeQuickCommand(
        host: HostProfile,
        credentials: HostCredentials,
        command: QuickCommand
    ): Result<CommandExecutionResult>
}
