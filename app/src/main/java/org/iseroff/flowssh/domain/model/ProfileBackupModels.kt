package org.iseroff.flowssh.domain.model

data class ExportOptions(
    val includeSecrets: Boolean = false,
    val masterPassword: String? = null
)

enum class DuplicatePolicy {
    SKIP,
    UPDATE
}

data class ProfileImportResult(
    val importedCount: Int,
    val updatedCount: Int,
    val skippedDuplicates: Int
)

data class ExportedQuickCommand(
    val title: String,
    val command: String,
    val sortOrder: Int = 0
)

data class ExportedProfile(
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val tag: String = "",
    val authType: AuthType = AuthType.PASSWORD,
    val credentials: HostCredentials? = null,
    val quickCommands: List<ExportedQuickCommand> = emptyList()
)

data class ProfileBackupPayload(
    val version: Int = CURRENT_VERSION,
    val exportedAt: String,
    val includesSecrets: Boolean,
    val profiles: List<ExportedProfile>
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

sealed interface BackupInspectResult {
    data class Plain(val payload: ProfileBackupPayload) : BackupInspectResult
    data class Encrypted(val rawJson: String) : BackupInspectResult
}

sealed class ProfileBackupException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause) {
    class InvalidFormat(message: String, cause: Throwable? = null) :
        ProfileBackupException(message, cause)

    class UnsupportedVersion(version: Int) :
        ProfileBackupException("Неподдерживаемая версия файла резервной копии: $version")

    class WrongPassword(
        message: String = "Неверный мастер-пароль или файл повреждён",
        cause: Throwable? = null
    ) : ProfileBackupException(message, cause)
}
