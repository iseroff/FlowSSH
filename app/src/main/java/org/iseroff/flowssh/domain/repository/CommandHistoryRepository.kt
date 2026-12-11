package org.iseroff.flowssh.domain.repository

import kotlinx.coroutines.flow.Flow
import org.iseroff.flowssh.domain.model.CommandHistoryItem

interface CommandHistoryRepository {
    suspend fun recordCommand(serverId: Long?, command: String)
    fun observeForServer(serverId: Long, query: String = ""): Flow<List<CommandHistoryItem>>
    fun observePopularAll(query: String = ""): Flow<List<CommandHistoryItem>>
    suspend fun deleteById(id: Long)
    suspend fun deleteByCommand(command: String)
    suspend fun clearForServer(serverId: Long)
    suspend fun clearAll()
}
