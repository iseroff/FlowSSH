package org.iseroff.flowssh.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import org.iseroff.flowssh.domain.model.CommandHistoryItem

@Entity(
    tableName = "command_history",
    foreignKeys = [
        ForeignKey(
            entity = HostEntity::class,
            parentColumns = ["id"],
            childColumns = ["serverId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(
            value = ["serverId", "command"],
            unique = true,
            name = "index_command_history_serverId_command"
        ),
        Index(
            value = ["serverId"],
            name = "index_command_history_serverId"
        ),
        Index(
            value = ["lastUsedAt"],
            name = "index_command_history_lastUsedAt"
        )
    ]
)
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val serverId: Long?,
    val command: String,
    val usageCount: Int = 1,
    val lastUsedAt: Long = System.currentTimeMillis()
)

fun CommandHistoryEntity.toDomain(): CommandHistoryItem = CommandHistoryItem(
    id = id,
    serverId = serverId,
    command = command,
    usageCount = usageCount,
    lastUsedAt = lastUsedAt
)
