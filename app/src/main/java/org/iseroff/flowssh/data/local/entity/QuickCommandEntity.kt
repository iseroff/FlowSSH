package org.iseroff.flowssh.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import org.iseroff.flowssh.domain.model.QuickCommand

@Entity(
    tableName = "quick_commands",
    foreignKeys = [
        ForeignKey(
            entity = HostEntity::class,
            parentColumns = ["id"],
            childColumns = ["hostId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["hostId"])]
)
data class QuickCommandEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val hostId: Long?,
    val title: String,
    val command: String,
    val isPreset: Boolean,
    val sortOrder: Int
)

fun QuickCommandEntity.toDomain(): QuickCommand = QuickCommand(
    id = id,
    hostId = hostId,
    title = title,
    command = command,
    isPreset = isPreset,
    sortOrder = sortOrder
)

fun QuickCommand.toEntity(): QuickCommandEntity = QuickCommandEntity(
    id = id,
    hostId = hostId,
    title = title,
    command = command,
    isPreset = isPreset,
    sortOrder = sortOrder
)
