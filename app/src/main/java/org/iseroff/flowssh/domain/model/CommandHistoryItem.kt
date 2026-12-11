package org.iseroff.flowssh.domain.model

data class CommandHistoryItem(
    val id: Long = 0L,
    val serverId: Long?,
    val command: String,
    val usageCount: Int,
    val lastUsedAt: Long
)
