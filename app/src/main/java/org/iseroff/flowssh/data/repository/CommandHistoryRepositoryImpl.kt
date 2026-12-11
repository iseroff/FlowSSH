package org.iseroff.flowssh.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.iseroff.flowssh.data.local.dao.CommandHistoryDao
import org.iseroff.flowssh.data.local.entity.toDomain
import org.iseroff.flowssh.domain.model.CommandHistoryItem
import org.iseroff.flowssh.domain.repository.CommandHistoryRepository

class CommandHistoryRepositoryImpl(
    private val commandHistoryDao: CommandHistoryDao
) : CommandHistoryRepository {

    override suspend fun recordCommand(serverId: Long?, command: String) {
        val normalized = command.trim()
        if (normalized.length < 2) return
        commandHistoryDao.recordCommand(
            serverId = serverId,
            rawCommand = normalized
        )
    }

    override fun observeForServer(
        serverId: Long,
        query: String
    ): Flow<List<CommandHistoryItem>> =
        commandHistoryDao.observeForServer(
            serverId = serverId,
            query = query.trim()
        ).map { list -> list.map { it.toDomain() } }

    override fun observePopularAll(query: String): Flow<List<CommandHistoryItem>> =
        commandHistoryDao.observePopularAll(
            query = query.trim()
        ).map { list -> list.map { it.toDomain() } }

    override suspend fun deleteById(id: Long) {
        commandHistoryDao.deleteById(id)
    }

    override suspend fun deleteByCommand(command: String) {
        commandHistoryDao.deleteByCommand(command)
    }

    override suspend fun clearForServer(serverId: Long) {
        commandHistoryDao.clearForServer(serverId)
    }

    override suspend fun clearAll() {
        commandHistoryDao.clearAll()
    }
}
