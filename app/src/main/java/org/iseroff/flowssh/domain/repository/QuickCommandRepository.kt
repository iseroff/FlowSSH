package org.iseroff.flowssh.domain.repository

import kotlinx.coroutines.flow.Flow
import org.iseroff.flowssh.domain.model.QuickCommand

interface QuickCommandRepository {
    fun observeCommandsForHost(hostId: Long): Flow<List<QuickCommand>>
    suspend fun getCommandsForHost(hostId: Long): List<QuickCommand>
    suspend fun addCommand(command: QuickCommand): Long
    suspend fun deleteCommand(id: Long)
    suspend fun seedPresetsIfNeeded()
}
