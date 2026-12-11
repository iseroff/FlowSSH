package org.iseroff.flowssh.domain.repository

import org.iseroff.flowssh.domain.model.BackupInspectResult
import org.iseroff.flowssh.domain.model.DuplicatePolicy
import org.iseroff.flowssh.domain.model.ExportOptions
import org.iseroff.flowssh.domain.model.ProfileImportResult

interface ProfileTransferRepository {
    suspend fun buildExportJson(options: ExportOptions): Result<Pair<String, Int>>
    fun inspectBackup(rawJson: String): Result<BackupInspectResult>
    suspend fun importFromJson(
        rawJson: String,
        masterPassword: String? = null,
        duplicatePolicy: DuplicatePolicy = DuplicatePolicy.SKIP
    ): Result<ProfileImportResult>
}
