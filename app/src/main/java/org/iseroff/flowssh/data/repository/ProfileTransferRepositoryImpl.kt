package org.iseroff.flowssh.data.repository

import org.iseroff.flowssh.data.backup.ProfileBackupSerializer
import org.iseroff.flowssh.data.diagnostics.AppLogger
import org.iseroff.flowssh.domain.model.BackupInspectResult
import org.iseroff.flowssh.domain.model.DuplicatePolicy
import org.iseroff.flowssh.domain.model.ExportOptions
import org.iseroff.flowssh.domain.model.ExportedProfile
import org.iseroff.flowssh.domain.model.ExportedQuickCommand
import org.iseroff.flowssh.domain.model.HostCredentials
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.ProfileBackupPayload
import org.iseroff.flowssh.domain.model.ProfileImportResult
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.repository.HostRepository
import org.iseroff.flowssh.domain.repository.ProfileTransferRepository
import org.iseroff.flowssh.domain.repository.QuickCommandRepository
import java.time.Instant

class ProfileTransferRepositoryImpl(
    private val hostRepository: HostRepository,
    private val quickCommandRepository: QuickCommandRepository,
    private val serializer: ProfileBackupSerializer = ProfileBackupSerializer()
) : ProfileTransferRepository {

    override suspend fun buildExportJson(options: ExportOptions): Result<Pair<String, Int>> =
        runCatching {
            val hosts = hostRepository.getAllHosts()
            if (hosts.isEmpty()) {
                throw IllegalStateException("Нет сохранённых серверов для экспорта")
            }

            val exportedProfiles = hosts.map { profile ->
                val credentials = if (options.includeSecrets) {
                    hostRepository.getCredentials(profile.id)
                } else {
                    null
                }
                val commands = quickCommandRepository.getCommandsForHost(profile.id).map { cmd ->
                    ExportedQuickCommand(
                        title = cmd.title,
                        command = cmd.command,
                        sortOrder = cmd.sortOrder
                    )
                }
                ExportedProfile(
                    name = profile.name,
                    host = profile.host,
                    port = profile.port,
                    username = profile.username,
                    tag = profile.tag,
                    authType = profile.authType,
                    credentials = credentials,
                    quickCommands = commands
                )
            }

            val payload = ProfileBackupPayload(
                version = ProfileBackupPayload.CURRENT_VERSION,
                exportedAt = Instant.now().toString(),
                includesSecrets = options.includeSecrets,
                profiles = exportedProfiles
            )

            val masterPassword = if (options.includeSecrets) {
                options.masterPassword?.takeIf { it.isNotEmpty() }
            } else {
                null
            }

            val json = serializer.encode(payload, masterPassword = masterPassword)
            AppLogger.i(
                "Backup",
                "Exported ${exportedProfiles.size} profiles (includeSecrets=${options.includeSecrets}, encrypted=${masterPassword != null})"
            )
            json to exportedProfiles.size
        }.onFailure { err ->
            AppLogger.e("Backup", "Profile export failed", err)
        }

    override fun inspectBackup(rawJson: String): Result<BackupInspectResult> =
        runCatching { serializer.inspect(rawJson) }

    override suspend fun importFromJson(
        rawJson: String,
        masterPassword: String?,
        duplicatePolicy: DuplicatePolicy
    ): Result<ProfileImportResult> = runCatching {
        val payload = serializer.decode(rawJson, masterPassword)

        val existingByKey = hostRepository.getAllHosts()
            .associateBy { dedupKey(it.host, it.port, it.username) }
            .toMutableMap()

        var importedCount = 0
        var updatedCount = 0
        var skippedDuplicates = 0

        for (item in payload.profiles) {
            val key = dedupKey(item.host, item.port, item.username)
            val existing = existingByKey[key]

            if (existing != null) {
                when (duplicatePolicy) {
                    DuplicatePolicy.SKIP -> {
                        skippedDuplicates++
                    }

                    DuplicatePolicy.UPDATE -> {
                        val updatedProfile = existing.copy(
                            name = item.name,
                            tag = item.tag,
                            authType = item.authType
                        )
                        hostRepository.saveHost(
                            profile = updatedProfile,
                            credentials = item.credentials ?: HostCredentials()
                        )
                        saveNonDuplicateQuickCommands(existing.id, item.quickCommands)
                        existingByKey[key] = updatedProfile
                        updatedCount++
                    }
                }
            } else {
                val newProfile = HostProfile(
                    id = 0L,
                    name = item.name,
                    host = item.host,
                    port = item.port,
                    username = item.username,
                    tag = item.tag,
                    authType = item.authType,
                    createdAt = System.currentTimeMillis()
                )
                val newHostId = hostRepository.saveHost(
                    profile = newProfile,
                    credentials = item.credentials ?: HostCredentials()
                )
                saveNonDuplicateQuickCommands(newHostId, item.quickCommands)
                existingByKey[key] = newProfile.copy(id = newHostId)
                importedCount++
            }
        }

        AppLogger.i(
            "Backup",
            "Import finished: imported=$importedCount updated=$updatedCount skipped=$skippedDuplicates"
        )
        ProfileImportResult(
            importedCount = importedCount,
            updatedCount = updatedCount,
            skippedDuplicates = skippedDuplicates
        )
    }.onFailure { err ->
        AppLogger.e("Backup", "Profile import failed", err)
    }

    private suspend fun saveNonDuplicateQuickCommands(
        hostId: Long,
        commands: List<ExportedQuickCommand>
    ) {
        if (commands.isEmpty()) return
        val existingCommands = quickCommandRepository.getCommandsForHost(hostId)
            .map { it.title to it.command }
            .toHashSet()
        for (cmd in commands) {
            if (existingCommands.add(cmd.title to cmd.command)) {
                quickCommandRepository.addCommand(
                    QuickCommand(
                        hostId = hostId,
                        title = cmd.title,
                        command = cmd.command,
                        isPreset = false,
                        sortOrder = cmd.sortOrder
                    )
                )
            }
        }
    }

    private fun dedupKey(host: String, port: Int, username: String): Triple<String, Int, String> =
        Triple(host.trim().lowercase(), port, username.trim())
}
