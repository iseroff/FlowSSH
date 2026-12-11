package org.iseroff.flowssh.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import org.iseroff.flowssh.data.local.entity.CommandHistoryEntity

@Dao
interface CommandHistoryDao {

    @Query(
        "SELECT * FROM command_history " +
            "WHERE ((:serverId IS NULL AND serverId IS NULL) OR serverId = :serverId) " +
            "AND command = :command LIMIT 1"
    )
    suspend fun findExact(serverId: Long?, command: String): CommandHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInternal(entity: CommandHistoryEntity): Long

    @Query(
        "UPDATE command_history " +
            "SET usageCount = usageCount + 1, lastUsedAt = :timestamp " +
            "WHERE id = :id"
    )
    suspend fun incrementUsage(id: Long, timestamp: Long)

    @Transaction
    suspend fun recordCommand(
        serverId: Long?,
        rawCommand: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val normalized = rawCommand.trim()
        if (normalized.length < 2) return

        val existing = findExact(serverId, normalized)
        if (existing != null) {
            incrementUsage(existing.id, timestamp)
        } else {
            insertInternal(
                CommandHistoryEntity(
                    serverId = serverId,
                    command = normalized,
                    usageCount = 1,
                    lastUsedAt = timestamp
                )
            )
        }
    }

    @Query(
        "SELECT * FROM command_history " +
            "WHERE serverId = :serverId " +
            "AND (:query = '' OR command LIKE '%' || :query || '%' COLLATE NOCASE) " +
            "ORDER BY lastUsedAt DESC, usageCount DESC " +
            "LIMIT :limit"
    )
    fun observeForServer(
        serverId: Long,
        query: String = "",
        limit: Int = 100
    ): Flow<List<CommandHistoryEntity>>

    @Query(
        "SELECT MIN(id) AS id, NULL AS serverId, command, " +
            "SUM(usageCount) AS usageCount, MAX(lastUsedAt) AS lastUsedAt " +
            "FROM command_history " +
            "WHERE (:query = '' OR command LIKE '%' || :query || '%' COLLATE NOCASE) " +
            "GROUP BY command " +
            "ORDER BY SUM(usageCount) DESC, MAX(lastUsedAt) DESC " +
            "LIMIT :limit"
    )
    fun observePopularAll(
        query: String = "",
        limit: Int = 100
    ): Flow<List<CommandHistoryEntity>>

    @Query("DELETE FROM command_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM command_history WHERE command = :command")
    suspend fun deleteByCommand(command: String)

    @Query("DELETE FROM command_history WHERE serverId = :serverId")
    suspend fun clearForServer(serverId: Long)

    @Query("DELETE FROM command_history")
    suspend fun clearAll()
}
