package org.iseroff.flowssh.di

import android.content.Context
import org.iseroff.flowssh.data.local.FlowSshDatabase
import org.iseroff.flowssh.data.repository.CommandHistoryRepositoryImpl
import org.iseroff.flowssh.data.repository.HostRepositoryImpl
import org.iseroff.flowssh.data.repository.ProfileTransferRepositoryImpl
import org.iseroff.flowssh.data.repository.QuickCommandRepositoryImpl
import org.iseroff.flowssh.data.repository.ServerMetricsRepositoryImpl
import org.iseroff.flowssh.data.repository.SettingsRepositoryImpl
import org.iseroff.flowssh.data.repository.TerminalRepositoryImpl
import org.iseroff.flowssh.data.security.CredentialStore
import org.iseroff.flowssh.data.security.EncryptedCredentialStore
import org.iseroff.flowssh.data.ssh.JschSshClient
import org.iseroff.flowssh.data.ssh.SshClient
import org.iseroff.flowssh.data.ssh.TcpReachabilityProbe
import org.iseroff.flowssh.data.updater.AppUpdateManager
import org.iseroff.flowssh.domain.repository.CommandHistoryRepository
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.ProfileTransferRepository
import org.iseroff.flowssh.domain.repository.QuickCommandRepository
import org.iseroff.flowssh.domain.repository.ServerMetricsRepository
import org.iseroff.flowssh.domain.repository.SettingsRepository
import org.iseroff.flowssh.domain.repository.TerminalRepository

class AppContainer(context: Context) {

    private val database: FlowSshDatabase by lazy {
        FlowSshDatabase.build(context)
    }

    private val credentialStore: CredentialStore by lazy {
        EncryptedCredentialStore(context)
    }

    private val sshClient: SshClient by lazy {
        JschSshClient()
    }

    private val reachabilityProbe: TcpReachabilityProbe by lazy {
        TcpReachabilityProbe()
    }

    val hostRepository: HostRepository by lazy {
        HostRepositoryImpl(
            hostDao = database.hostDao(),
            credentialStore = credentialStore,
            reachabilityProbe = reachabilityProbe
        )
    }

    val quickCommandRepository: QuickCommandRepository by lazy {
        QuickCommandRepositoryImpl(
            quickCommandDao = database.quickCommandDao()
        )
    }

    val serverMetricsRepository: ServerMetricsRepository by lazy {
        ServerMetricsRepositoryImpl(
            sshClient = sshClient
        )
    }

    val terminalRepository: TerminalRepository by lazy {
        TerminalRepositoryImpl(
            sshClient = sshClient
        )
    }

    val commandHistoryRepository: CommandHistoryRepository by lazy {
        CommandHistoryRepositoryImpl(
            commandHistoryDao = database.commandHistoryDao()
        )
    }

    val profileTransferRepository: ProfileTransferRepository by lazy {
        ProfileTransferRepositoryImpl(
            hostRepository = hostRepository,
            quickCommandRepository = quickCommandRepository
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(context)
    }

    val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManager(context.applicationContext)
    }
}
