package org.iseroff.flowssh.domain.repository

import org.iseroff.flowssh.domain.model.CommandExecutionResult
import org.iseroff.flowssh.domain.model.ContainerAction
import org.iseroff.flowssh.domain.model.ContainerEngine
import org.iseroff.flowssh.domain.model.ContainerInfo
import org.iseroff.flowssh.domain.model.DashboardSnapshot
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.model.ServerMetrics
import org.iseroff.flowssh.domain.model.SystemdServiceInfo

interface ServerMetricsRepository {
    suspend fun fetchMetrics(host: HostProfile, credentials: HostCredentials): Result<ServerMetrics>
    suspend fun fetchDashboardSnapshot(
        host: HostProfile,
        credentials: HostCredentials
    ): Result<DashboardSnapshot>

    suspend fun executeQuickCommand(
        host: HostProfile,
        credentials: HostCredentials,
        command: QuickCommand
    ): Result<CommandExecutionResult>

    suspend fun executeContainerAction(
        host: HostProfile,
        credentials: HostCredentials,
        engine: ContainerEngine,
        container: ContainerInfo,
        action: ContainerAction
    ): Result<CommandExecutionResult>

    suspend fun restartSystemdService(
        host: HostProfile,
        credentials: HostCredentials,
        service: SystemdServiceInfo
    ): Result<CommandExecutionResult>

    suspend fun fetchServiceLogs(
        host: HostProfile,
        credentials: HostCredentials,
        service: SystemdServiceInfo,
        lines: Int = 30
    ): Result<CommandExecutionResult>

    suspend fun fetchContainerLogs(
        host: HostProfile,
        credentials: HostCredentials,
        engine: ContainerEngine,
        container: ContainerInfo,
        tailLines: Int = 50
    ): Result<CommandExecutionResult>
}
