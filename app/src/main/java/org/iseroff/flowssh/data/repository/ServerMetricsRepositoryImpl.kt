package org.iseroff.flowssh.data.repository

import org.iseroff.flowssh.data.ssh.SshClient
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
import org.iseroff.flowssh.domain.parser.MetricsParser
import org.iseroff.flowssh.domain.parser.ServicesAndContainersParser
import org.iseroff.flowssh.domain.repository.ServerMetricsRepository

class ServerMetricsRepositoryImpl(
    private val sshClient: SshClient
) : ServerMetricsRepository {

    override suspend fun fetchMetrics(
        host: HostProfile,
        credentials: HostCredentials
    ): Result<ServerMetrics> = runCatching {
        val output = sshClient.executeCommand(
            host = host,
            credentials = credentials,
            command = MetricsParser.METRICS_COMMAND,
            timeoutMs = 15_000L
        )
        if (output.stdout.isBlank() && output.stderr.isNotBlank()) {
            throw IllegalStateException(output.stderr.trim())
        }
        MetricsParser.parse(output.stdout)
    }

    override suspend fun fetchDashboardSnapshot(
        host: HostProfile,
        credentials: HostCredentials
    ): Result<DashboardSnapshot> = runCatching {
        val output = sshClient.executeCommand(
            host = host,
            credentials = credentials,
            command = ServicesAndContainersParser.DASHBOARD_SNAPSHOT_COMMAND,
            timeoutMs = 20_000L
        )
        if (output.stdout.isBlank() && output.stderr.isNotBlank()) {
            throw IllegalStateException(output.stderr.trim())
        }
        val metrics = MetricsParser.parse(output.stdout)
        val (containers, services) = ServicesAndContainersParser.parseDashboardSections(output.stdout)
        DashboardSnapshot(
            metrics = metrics,
            containers = containers,
            services = services
        )
    }

    override suspend fun executeQuickCommand(
        host: HostProfile,
        credentials: HostCredentials,
        command: QuickCommand
    ): Result<CommandExecutionResult> = runExecCommand(
        host = host,
        credentials = credentials,
        title = command.title,
        commandText = command.command
    )

    override suspend fun executeContainerAction(
        host: HostProfile,
        credentials: HostCredentials,
        engine: ContainerEngine,
        container: ContainerInfo,
        action: ContainerAction
    ): Result<CommandExecutionResult> {
        val quotedId = ServicesAndContainersParser.shellSingleQuote(container.id)
        val cmd = "${engine.binary} ${action.subcommand} $quotedId"
        return runExecCommand(
            host = host,
            credentials = credentials,
            title = "${engine.displayName}: ${action.label} ${container.name}",
            commandText = cmd
        )
    }

    override suspend fun restartSystemdService(
        host: HostProfile,
        credentials: HostCredentials,
        service: SystemdServiceInfo
    ): Result<CommandExecutionResult> {
        val quotedUnit = ServicesAndContainersParser.shellSingleQuote(service.fullUnitName)
        val cmd = "systemctl restart $quotedUnit"
        return runExecCommand(
            host = host,
            credentials = credentials,
            title = "Перезапуск ${service.unitName}",
            commandText = cmd
        )
    }

    override suspend fun fetchServiceLogs(
        host: HostProfile,
        credentials: HostCredentials,
        service: SystemdServiceInfo,
        lines: Int
    ): Result<CommandExecutionResult> {
        val quotedUnit = ServicesAndContainersParser.shellSingleQuote(service.fullUnitName)
        val cmd = "journalctl -u $quotedUnit -n $lines --no-pager"
        return runExecCommand(
            host = host,
            credentials = credentials,
            title = "Логи: ${service.unitName}",
            commandText = cmd
        )
    }

    override suspend fun fetchContainerLogs(
        host: HostProfile,
        credentials: HostCredentials,
        engine: ContainerEngine,
        container: ContainerInfo,
        tailLines: Int
    ): Result<CommandExecutionResult> {
        val quotedId = ServicesAndContainersParser.shellSingleQuote(container.id)
        val cmd = "${engine.binary} logs --tail $tailLines $quotedId"
        return runExecCommand(
            host = host,
            credentials = credentials,
            title = "Логи: ${container.name}",
            commandText = cmd
        )
    }

    private suspend fun runExecCommand(
        host: HostProfile,
        credentials: HostCredentials,
        title: String,
        commandText: String
    ): Result<CommandExecutionResult> = runCatching {
        val output = sshClient.executeCommand(
            host = host,
            credentials = credentials,
            command = commandText,
            timeoutMs = 20_000L
        )
        CommandExecutionResult(
            commandTitle = title,
            commandText = commandText,
            stdout = output.stdout,
            stderr = output.stderr,
            exitCode = output.exitCode,
            durationMs = output.durationMs
        )
    }
}
