package org.iseroff.flowssh.data.repository

import org.iseroff.flowssh.data.ssh.SshClient
import org.iseroff.flowssh.domain.model.CommandExecutionResult
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.model.ServerMetrics
import org.iseroff.flowssh.domain.parser.MetricsParser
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

    override suspend fun executeQuickCommand(
        host: HostProfile,
        credentials: HostCredentials,
        command: QuickCommand
    ): Result<CommandExecutionResult> = runCatching {
        val output = sshClient.executeCommand(
            host = host,
            credentials = credentials,
            command = command.command,
            timeoutMs = 20_000L
        )
        CommandExecutionResult(
            commandTitle = command.title,
            commandText = command.command,
            stdout = output.stdout,
            stderr = output.stderr,
            exitCode = output.exitCode,
            durationMs = output.durationMs
        )
    }
}
