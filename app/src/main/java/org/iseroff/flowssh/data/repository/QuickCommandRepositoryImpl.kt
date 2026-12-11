package org.iseroff.flowssh.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.iseroff.flowssh.data.local.dao.QuickCommandDao
import org.iseroff.flowssh.data.local.entity.QuickCommandEntity
import org.iseroff.flowssh.data.local.entity.toDomain
import org.iseroff.flowssh.data.local.entity.toEntity
import org.iseroff.flowssh.domain.model.QuickCommand
import org.iseroff.flowssh.domain.repository.QuickCommandRepository

class QuickCommandRepositoryImpl(
    private val quickCommandDao: QuickCommandDao
) : QuickCommandRepository {

    private val seedMutex = Mutex()

    override fun observeCommandsForHost(hostId: Long): Flow<List<QuickCommand>> =
        quickCommandDao.observeForHost(hostId).map { list -> list.map { it.toDomain() } }

    override suspend fun getCommandsForHost(hostId: Long): List<QuickCommand> =
        quickCommandDao.getByHostId(hostId).map { it.toDomain() }

    override suspend fun addCommand(command: QuickCommand): Long =
        quickCommandDao.insert(command.toEntity())

    override suspend fun deleteCommand(id: Long) {
        quickCommandDao.deleteById(id)
    }

    override suspend fun seedPresetsIfNeeded() {
        seedMutex.withLock {
            if (quickCommandDao.countAll() > 0) return
            val presets = listOf(
                QuickCommandEntity(
                    hostId = null,
                    title = "Docker контейнеры",
                    command = "docker ps --format \"table {{.Names}}\\t{{.Status}}\\t{{.Ports}}\"",
                    isPreset = true,
                    sortOrder = 0
                ),
                QuickCommandEntity(
                    hostId = null,
                    title = "Топ процессов (CPU)",
                    command = "ps aux --sort=-%cpu | head -n 15",
                    isPreset = true,
                    sortOrder = 1
                ),
                QuickCommandEntity(
                    hostId = null,
                    title = "Ошибки в логах",
                    command = "journalctl -p err -n 25 --no-pager 2>/dev/null || dmesg | tail -n 25",
                    isPreset = true,
                    sortOrder = 2
                )
            )
            quickCommandDao.insertAll(presets)
        }
    }
}
