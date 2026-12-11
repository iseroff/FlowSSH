package org.iseroff.flowssh.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import org.iseroff.flowssh.data.local.entity.QuickCommandEntity

@Dao
interface QuickCommandDao {
    @Query(
        "SELECT * FROM quick_commands " +
            "WHERE hostId IS NULL OR hostId = :hostId " +
            "ORDER BY sortOrder ASC, id ASC"
    )
    fun observeForHost(hostId: Long): Flow<List<QuickCommandEntity>>

    @Query(
        "SELECT * FROM quick_commands " +
            "WHERE hostId = :hostId " +
            "ORDER BY sortOrder ASC, id ASC"
    )
    suspend fun getByHostId(hostId: Long): List<QuickCommandEntity>

    @Query("SELECT COUNT(*) FROM quick_commands")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: QuickCommandEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<QuickCommandEntity>)

    @Query("DELETE FROM quick_commands WHERE id = :id")
    suspend fun deleteById(id: Long)
}
